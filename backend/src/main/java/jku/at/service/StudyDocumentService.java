package jku.at.service;

import jku.at.dto.StudyDocumentResponse;
import jku.at.entity.Course;
import jku.at.entity.StudyDocument;
import jku.at.entity.User;
import jku.at.event.StudyDocumentUploadedEvent;
import jku.at.repository.CourseRepository;
import jku.at.repository.StudyDocumentRepository;
import org.apache.tika.exception.TikaException;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.context.ApplicationEventPublisher;

import java.io.IOException;
import java.util.List;

@Service
@Transactional
public class StudyDocumentService {

    private final StudyDocumentRepository documentRepository;
    private final CourseRepository courseRepository;
    private final FileStorageService fileStorageService;
    private final DocumentTextExtractorService textExtractorService;
    private final DocumentIndexingService indexingService;
    private final ApplicationEventPublisher eventPublisher;

    public StudyDocumentService(StudyDocumentRepository documentRepository, CourseRepository courseRepository,
                                FileStorageService fileStorageService,
                                DocumentTextExtractorService textExtractorService,
                                DocumentIndexingService indexingService, ApplicationEventPublisher eventPublisher) {
        this.documentRepository = documentRepository;
        this.courseRepository = courseRepository;
        this.fileStorageService = fileStorageService;
        this.textExtractorService = textExtractorService;
        this.indexingService = indexingService;
        this.eventPublisher = eventPublisher;
    }

    @Transactional(readOnly = true)
    public List<StudyDocumentResponse> getDocuments(Long courseId, User user) {
        Course course = findOwnCourse(courseId, user);
        return documentRepository.findByCourseId(course.getId()).stream()
                .map(StudyDocumentResponse::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public StudyDocumentResponse getDocument(Long courseId, Long documentId, User user) {
        return StudyDocumentResponse.from(findOwnDocument(courseId, documentId, user));
    }

    public StudyDocumentResponse uploadDocument(Long courseId, MultipartFile file, User user) {
        Course course = findOwnCourse(courseId, user);
        String storagePath = fileStorageService.store(file, user.getId(), course.getId());

        try {
            StudyDocument document = new StudyDocument();
            document.setFileName(cleanFileName(file.getOriginalFilename()));
            document.setStoragePath(storagePath);
            document.setCourse(course);
            // Text aus dem PDF holen, den brauchen Karteikarten, Zusammenfassung und Chat
            document.setContent(extractText(storagePath));

            // Dokument samt extrahiertem Text speichern und die Dokument-ID erhalten
            StudyDocument savedDocument = documentRepository.save(document);
            // Die Dokument-ID per Event an den Listener für die Indexierung übergeben
            eventPublisher.publishEvent(new StudyDocumentUploadedEvent(savedDocument.getId()));
            // Die Antwort für den erfolgreichen Upload aus dem gespeicherten Dokument erstellen
            return StudyDocumentResponse.from(savedDocument);
        } catch (RuntimeException e) {
            // die DB zurückgesetzt wird zurückgesetz PDF soll nicht im Ordner liegen bleiben
            fileStorageService.delete(storagePath);
            throw e;
        }
    }

    public void deleteDocument(Long courseId, Long documentId, User user) {
        StudyDocument document = findOwnDocument(courseId, documentId, user);
        indexingService.removeFromIndex(document.getId());
        documentRepository.delete(document);
        documentRepository.flush();
        fileStorageService.delete(document.getStoragePath());
    }

    // Liest den Text mit Tika aus. Scans haben keinen Text, kaputte oder passwortgeschützte PDFs kann Tika nicht lesen
    private String extractText(String storagePath) {
        String text;
        try {
            text = textExtractorService.extractTextFromStoredPdf(storagePath);
        } catch (IOException | TikaException e) {
            throw new ResponseStatusException(HttpStatusCode.valueOf(422),
                    "Das PDF konnte nicht gelesen werden (beschädigt oder passwortgeschützt)", e);
        }

        if (text == null || text.isBlank()) {
            throw new ResponseStatusException(HttpStatusCode.valueOf(422),
                    "Das PDF enthält keinen lesbaren Text, z. B. weil es ein Scan ist");
        }
        return text;
    }

    // Kurse von anderen Usern gibt es für einen selbst nicht, deshalb 404 statt 403 (wie im CourseService)
    private Course findOwnCourse(Long courseId, User user) {
        return courseRepository.findByIdAndUserId(courseId, user.getId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND,
                        "Kurs mit ID " + courseId + " nicht gefunden"));
    }

    // public, damit auch die Karteikarten dieselbe Prüfung verwenden (fremdes Dokument -> 404)
    public StudyDocument findOwnDocument(Long courseId, Long documentId, User user) {
        Course course = findOwnCourse(courseId, user);
        return documentRepository.findByIdAndCourseId(documentId, course.getId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND,
                        "Dokument mit ID " + documentId + " nicht gefunden"));
    }

    // Manche Browser schicken den ganzen Pfad mit (z. B. C:\Users\...\VO01.pdf), gespeichert wird nur der Name
    private String cleanFileName(String originalName) {
        String name = StringUtils.getFilename(StringUtils.cleanPath(originalName == null ? "" : originalName));
        return StringUtils.hasText(name) ? name : "dokument.pdf";
    }
}
