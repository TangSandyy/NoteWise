package jku.at.service;

import jku.at.dto.FlashcardProgressResponse;
import jku.at.dto.FlashcardResponse;
import jku.at.entity.Flashcard;
import jku.at.entity.FlashcardStatus;
import jku.at.entity.StudyDocument;
import jku.at.entity.User;
import jku.at.repository.FlashcardRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

// Kümmert sich um die Karteikarten eines Dokuments für die Endpoints.
@Service
public class FlashcardDeckService {

    private static final Logger log = LoggerFactory.getLogger(FlashcardDeckService.class);

    private final FlashcardRepository flashcardRepository;
    private final FlashcardService flashcardService;
    private final StudyDocumentService documentService;

    // Dokumente, für die gerade Karten erzeugt werden, damit ein Doppelklick nicht zweimal startet
    private final Set<Long> generationsRunning = ConcurrentHashMap.newKeySet();

    public FlashcardDeckService(FlashcardRepository flashcardRepository, FlashcardService flashcardService,
                                StudyDocumentService documentService) {
        this.flashcardRepository = flashcardRepository;
        this.flashcardService = flashcardService;
        this.documentService = documentService;
    }

    @Transactional(readOnly = true)
    public List<FlashcardResponse> getFlashcards(Long courseId, Long documentId, User user) {
        StudyDocument document = documentService.findOwnDocument(courseId, documentId, user);
        return flashcardRepository.findByStudyDocumentIdOrderByIdAsc(document.getId()).stream()
                .map(FlashcardResponse::from)
                .toList();
    }

    // ohne @Transactional: Aufruf an OpenAI dauert Service speichert die Karten am Ende
    // in einem Schritt (saveAll), dadurch gibt es keine halben Stapel
    public List<FlashcardResponse> generateFlashcards(Long courseId, Long documentId, User user) {
        StudyDocument document = documentService.findOwnDocument(courseId, documentId, user);

        if (document.getContent() == null || document.getContent().isBlank()) {
            throw new ResponseStatusException(HttpStatusCode.valueOf(422),
                    "Das Dokument enthält keinen lesbaren Text, daraus können keine Karteikarten erstellt werden");
        }
        if (flashcardRepository.existsByStudyDocumentId(document.getId())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Für dieses Dokument gibt es schon Karteikarten");
        }
        if (!generationsRunning.add(document.getId())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Die Karteikarten für dieses Dokument werden gerade erstellt");
        }

        try {
            return flashcardService.generateFlashcard(document.getId()).stream()
                    .map(FlashcardResponse::from)
                    .toList();
        } catch (RuntimeException e) {
            // z. B. OpenAI nicht erreichbar, kein Guthaben oder die Antwort war kein gültiges JSON
            log.warn("Karteikarten für Dokument {} konnten nicht erstellt werden", document.getId(), e);
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                    "Die Karteikarten konnten gerade nicht erstellt werden, bitte später nochmal versuchen", e);
        } finally {
            generationsRunning.remove(document.getId());
        }
    }

    // Speichert, ob die Karte richtig oder falsch beantwortet wurde. Kann jederzeit wieder geändert werden.
    @Transactional
    public FlashcardResponse updateStatus(Long courseId, Long documentId, Long flashcardId, FlashcardStatus status,
                                          User user) {
        StudyDocument document = documentService.findOwnDocument(courseId, documentId, user);
        Flashcard flashcard = flashcardRepository.findByIdAndStudyDocumentId(flashcardId, document.getId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND,
                        "Karteikarte mit ID " + flashcardId + " nicht gefunden"));

        flashcard.setStatus(status);
        return FlashcardResponse.from(flashcard);
    }

    // Zählt, wie viele Karten des Sets richtig, falsch oder noch nicht beantwortet sind
    @Transactional(readOnly = true)
    public FlashcardProgressResponse getProgress(Long courseId, Long documentId, User user) {
        StudyDocument document = documentService.findOwnDocument(courseId, documentId, user);
        Long id = document.getId();
        return new FlashcardProgressResponse(
                flashcardRepository.countByStudyDocumentId(id),
                flashcardRepository.countByStudyDocumentIdAndStatus(id, FlashcardStatus.CORRECT),
                flashcardRepository.countByStudyDocumentIdAndStatus(id, FlashcardStatus.WRONG),
                flashcardRepository.countByStudyDocumentIdAndStatus(id, FlashcardStatus.NOT_ANSWERED));
    }

    // Setzt alle Karten des Sets wieder auf "noch nicht beantwortet", wenn man von vorne lernen will
    @Transactional
    public void resetProgress(Long courseId, Long documentId, User user) {
        StudyDocument document = documentService.findOwnDocument(courseId, documentId, user);
        flashcardRepository.updateStatusForDocument(document.getId(), FlashcardStatus.NOT_ANSWERED);
    }

    @Transactional
    public void deleteFlashcards(Long courseId, Long documentId, User user) {
        StudyDocument document = documentService.findOwnDocument(courseId, documentId, user);
        flashcardRepository.deleteByStudyDocumentId(document.getId());
    }
}
