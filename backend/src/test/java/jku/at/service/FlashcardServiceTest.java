package jku.at.service;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import jku.at.entity.Course;
import jku.at.entity.Flashcard;
import jku.at.entity.StudyDocument;
import jku.at.repository.CourseRepository;
import jku.at.repository.FlashcardRepository;
import jku.at.repository.StudyDocumentRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;

// Spring-Kontext für den Integrationstest mit den konfigurierten Services starten
@SpringBootTest
class FlashcardServiceTest {

    @Autowired
    private DocumentTextExtractorService textExtractor;

    @Autowired
    private FlashcardService flashcardService;

    @Autowired
    private CourseRepository courseRepository;

    @Autowired
    private StudyDocumentRepository studyDocumentRepository;

    @Autowired
    private FlashcardRepository flashcardRepository;

    @PersistenceContext
    private EntityManager entityManager;

    @Test
    // Änderungen in der Datenbank werden nach dem Test standardmäßig zurückgeroll
    @Transactional
    void generatesAndStoresFlashcardsForDocumentWithOpenAi() throws Exception {
        // Test-PDF laden und prüfen, ob es vorhanden ist
        var pdf = getClass().getResource("/pdfs/NoteWiseTestDocument.pdf");
        assertNotNull(pdf, "Das Test-PDF fehlt unter src/test/resources/pdfs.");

        // Text extrahieren und prüfen, ob das PDF lesbaren Text geliefert hat
        Path pdfPath = Path.of(pdf.toURI());
        String text = textExtractor.extractTextFromStoredPdf(pdfPath.toString());
        assertFalse(text.isBlank(), "Aus dem Test-PDF wurde kein Text extrahiert.");

        // Einen vorhandenen Kurs für das Testdokument aus der Datenbank holen
        Course course = courseRepository.findAll().stream()
                .findFirst()
                .orElseThrow(() -> new IllegalStateException(
                        "Für den Integrationstest muss mindestens ein Kurs vorhanden sein."));

        // Testdokument mit Dateipfad, extrahiertem Text und Kurs vorbereiten
        StudyDocument document = new StudyDocument();
        document.setFileName(pdfPath.getFileName().toString());
        document.setStoragePath(pdfPath.toString());
        document.setContent(text);
        document.setCourse(course);

        // Dokument speichern und seine ID für die Kartengenerierung holen
        Long documentId = studyDocumentRepository.saveAndFlush(document).getId();

        // Karten für das Dokument mit OpenAI erzeugen und durch den Service speichern lassen
        List<Flashcard> generatedCards = flashcardService.generateFlashcard(documentId);
        // Prüfen, ob mindestens eine Karte erzeugt wurde
        assertFalse(generatedCards.isEmpty(), "Es wurden keine Karteikarten erzeugt.");

        // Ausstehende Änderungen in die Datenbank schreiben und den JPA-Kontext leeren
        entityManager.flush();
        entityManager.clear();

        // Die Karten für dieselbe Dokument-ID aus der Datenbank laden
        List<Flashcard> storedCards = flashcardRepository.findByStudyDocumentId(documentId);
        // Anzahl der erzeugten und der für dieses Dokument geladenen Karten vergleichen
        assertEquals(generatedCards.size(), storedCards.size(),
                "Alle erzeugten Karten sollen für dieses Dokument gespeichert sein.");

        System.out.printf("%n=== Gespeicherte Karten für Dokument %d ===%n", documentId);

        for (Flashcard card : storedCards) {
            // Prüfen, ob Frage und Antwort vorhanden sind und Text enthalten
            assertNotNull(card.getQuestion(), "Die gespeicherte Frage fehlt.");
            assertNotNull(card.getAnswer(), "Die gespeicherte Antwort fehlt.");
            assertFalse(card.getQuestion().isBlank(), "Die gespeicherte Frage ist leer.");
            assertFalse(card.getAnswer().isBlank(), "Die gespeicherte Antwort ist leer.");

            // Frage und Antwort für die Demo in der Konsole anzeigen
            System.out.println("Frage: " + card.getQuestion());
            System.out.println("Antwort: " + card.getAnswer());
            System.out.println();
        }

        System.out.printf("Insgesamt gespeicherte Karten: %d%n", storedCards.size());
    }
}