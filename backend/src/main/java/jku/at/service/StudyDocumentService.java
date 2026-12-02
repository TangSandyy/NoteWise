package jku.at.service;

import jku.at.dto.StudyDocumentResponse;
import jku.at.entity.Course;
import jku.at.entity.StudyDocument;
import jku.at.entity.User;
import jku.at.repository.CourseRepository;
import jku.at.repository.StudyDocumentRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

@Service
@Transactional
public class StudyDocumentService {

    private final StudyDocumentRepository documentRepository;
    private final CourseRepository courseRepository;
    private final FileStorageService fileStorageService;

    public StudyDocumentService(StudyDocumentRepository documentRepository, CourseRepository courseRepository,
                                FileStorageService fileStorageService) {
        this.documentRepository = documentRepository;
        this.courseRepository = courseRepository;
        this.fileStorageService = fileStorageService;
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

            // Text auslesen und für den Chat indexieren kommt dazu, sobald Selinas Services (#22) in main sind

            return StudyDocumentResponse.from(documentRepository.save(document));
        } catch (RuntimeException e) {
            // Wenn das Speichern in der DB schiefgeht, soll das PDF nicht ohne Eintrag im Ordner liegen bleiben
            fileStorageService.delete(storagePath);
            throw e;
        }
    }

    public void deleteDocument(Long courseId, Long documentId, User user) {
        StudyDocument document = findOwnDocument(courseId, documentId, user);
        documentRepository.delete(document);
        documentRepository.flush();
        fileStorageService.delete(document.getStoragePath());
    }

    // Kurse von anderen Usern gibt es für einen selbst nicht, deshalb 404 statt 403 (wie im CourseService)
    private Course findOwnCourse(Long courseId, User user) {
        return courseRepository.findByIdAndUserId(courseId, user.getId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND,
                        "Kurs mit ID " + courseId + " nicht gefunden"));
    }

    private StudyDocument findOwnDocument(Long courseId, Long documentId, User user) {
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
