package jku.at.service;

import jku.at.dto.StudyDocumentResponse;
import jku.at.entity.StudyDocument;
import jku.at.entity.User;
import jku.at.repository.StudyDocumentRepository;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

// Dokumente des eingeloggten Users auflisten und für den Chat indexieren
@Service
@Transactional(readOnly = true)
public class StudyDocumentService {

    private final StudyDocumentRepository studyDocumentRepository;
    private final DocumentIndexingService indexingService;
    private final VectorStore vectorStore;

    public StudyDocumentService(StudyDocumentRepository studyDocumentRepository,
                                DocumentIndexingService indexingService,
                                VectorStore vectorStore) {
        this.studyDocumentRepository = studyDocumentRepository;
        this.indexingService = indexingService;
        this.vectorStore = vectorStore;
    }

    public List<StudyDocumentResponse> getDocuments(User user) {
        return studyDocumentRepository.findByCourseUserId(user.getId()).stream()
                .map(StudyDocumentResponse::from)
                .toList();
    }

    // Legt die Textabschnitte des Dokuments in der Vektor-Datenbank ab, damit der Chat sie findet
    @Transactional // schreibt in die Datenbank, deshalb hier nicht readOnly
    public void index(Long documentId, User user) {
        StudyDocument document = findOwnDocument(documentId, user);

        // alte Abschnitte zuerst löschen, sonst wären sie nach mehrmaligem Indexieren doppelt da
        vectorStore.delete("studyDocumentId == " + document.getId());
        indexingService.index(document);
    }

    // Dokumente von anderen Usern gibt es für einen selbst nicht, deshalb 404 statt 403
    private StudyDocument findOwnDocument(Long documentId, User user) {
        return studyDocumentRepository.findByIdAndCourseUserId(documentId, user.getId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND,
                        "Dokument mit ID " + documentId + " nicht gefunden"));
    }
}
