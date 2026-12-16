package jku.at.event;


import jku.at.repository.StudyDocumentRepository;
import jku.at.service.DocumentIndexingService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

@Component
public class StudyDocumentIndexingListener {

    private static final Logger log =
            LoggerFactory.getLogger(StudyDocumentIndexingListener.class);

    private final StudyDocumentRepository documentRepository;
    private final DocumentIndexingService indexingService;

    public StudyDocumentIndexingListener(
            StudyDocumentRepository documentRepository,
            DocumentIndexingService indexingService) {
        this.documentRepository = documentRepository;
        this.indexingService = indexingService;
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void indexUploadedDocument(StudyDocumentUploadedEvent event) {
        try {
            documentRepository.findById(event.documentId())
                    .ifPresent(indexingService::index);
        } catch (RuntimeException e) {
            log.error("Indexierung für Dokument {} fehlgeschlagen", event.documentId(), e);
            throw e;
        }
    }
}
