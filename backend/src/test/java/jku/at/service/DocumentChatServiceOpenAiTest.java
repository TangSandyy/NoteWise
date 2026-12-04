package jku.at.service;

import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import jku.at.entity.Course;
import jku.at.entity.StudyDocument;
import jku.at.entity.User;
import jku.at.repository.StudyDocumentRepository;
import org.junit.jupiter.api.Test;
import org.springframework.ai.document.Document;
import org.springframework.ai.vectorstore.SearchRequest;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.util.ReflectionTestUtils;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assumptions.assumeTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

// Echter KI-Test: ruft wirklich OpenAI auf (kostet ein paar Cent, braucht den API-Key und Docker).
// Nur Datenbank und Vektor-Datenbank sind Attrappen, damit die echten Daten unverändert bleiben.
// Als Dokument-Inhalt dienen echte Textabschnitte aus dem Test-PDF.
@SpringBootTest
class DocumentChatServiceOpenAiTest {

    @Autowired
    private DocumentChatService service;

    @MockitoBean
    private StudyDocumentRepository studyDocumentRepository;

    @MockitoBean
    private VectorStore vectorStore;

    @Value("${spring.ai.openai.api-key}")
    private String apiKey;

    @Test
    void echteKiAntwortZumTestPdf() throws Exception {
        assumeTrue(apiKey != null && !apiKey.isBlank() && !"not-set".equals(apiKey),
                "Kein OpenAI-Key gefunden (backend/.env oder Umgebungsvariable OPENAI_API_KEY) - Test übersprungen.");

        // Test-PDF auslesen und in Chunks teilen, wie beim echten Upload
        var pdf = getClass().getResource("/pdfs/NoteWiseTestDocument.pdf");
        assertNotNull(pdf, "Das Test-PDF fehlt unter src/test/resources/pdfs.");
        String text = new DocumentTextExtractorService().extractTextFromStoredPdf(Path.of(pdf.toURI()).toString());
        List<Document> chunks = new DocumentChunkingService().split(text).stream()
                .limit(5)
                .map(chunk -> new Document(chunk.getText(), Map.of("studyDocumentId", 5L)))
                .toList();

        // Anna besitzt Dokument 5, die "Suche" liefert die ersten Abschnitte des PDFs
        User anna = new User();
        ReflectionTestUtils.setField(anna, "id", 1L);
        Course course = new Course();
        course.setUser(anna);
        StudyDocument document = new StudyDocument();
        ReflectionTestUtils.setField(document, "id", 5L);
        document.setFileName("NoteWiseTestDocument.pdf");
        document.setCourse(course);

        when(studyDocumentRepository.findById(5L)).thenReturn(Optional.of(document));
        when(vectorStore.similaritySearch(any(SearchRequest.class))).thenReturn(chunks);

        String frage = "Worum geht es in dieser Vorlesung? Nenne die drei wichtigsten Punkte.";

        // Echter Aufruf: DocumentChatService -> ChatClient -> OpenAI
        String antwort = service.ask(5L, frage, anna);

        System.out.println("\n======== Frage ========");
        System.out.println(frage);
        System.out.println("======== Echte Antwort der KI ========");
        System.out.println(antwort);

        assertNotNull(antwort);
        assertFalse(antwort.isBlank(), "Die KI hat keine Antwort geliefert.");
    }
}
