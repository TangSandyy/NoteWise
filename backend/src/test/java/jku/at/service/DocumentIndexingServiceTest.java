package jku.at.service;

import java.nio.file.Path;
import java.util.List;

import jku.at.entity.StudyDocument;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.ai.document.Document;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.test.util.ReflectionTestUtils;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.verify;

// Mockito für diesen Test aktivieren
@ExtendWith(MockitoExtension.class)
class DocumentIndexingServiceTest {

    // Echten VectorStore im Test durch einen Mock ersetzen
    @Mock
    private VectorStore vectorStore;

    // Die Chunks abfangen, die an den VectorStore übergeben werden
    @Captor
    private ArgumentCaptor<List<Document>> chunksCaptor;

    @Test
    void indexesStoredPdfChunksWithStudyDocumentId() throws Exception {
        // Test-PDF laden und prüfen, ob es vorhanden ist
        var pdf = getClass().getResource("/pdfs/NoteWiseTestDocument.pdf");
        assertNotNull(pdf, "Das Test-PDF fehlt unter src/test/resources/pdfs.");

        // Testdokument mit einer festen ID und dem Pfad zum PDF vorbereiten
        Long documentId = 42L;
        StudyDocument studyDocument = new StudyDocument();
        ReflectionTestUtils.setField(studyDocument, "id", documentId);
        studyDocument.setStoragePath(Path.of(pdf.toURI()).toString());

        // Text aus dem PDF extrahieren und im Testdokument hinterlegen
        String text = new DocumentTextExtractorService()
                .extractTextFromStoredPdf(studyDocument.getStoragePath());
        studyDocument.setContent(text);

        // Indexierung mit echtem Chunking und simuliertem VectorStore starten
        DocumentIndexingService indexingService = new DocumentIndexingService(
                new DocumentChunkingService(), vectorStore);

        indexingService.index(studyDocument);

        // Prüfen, ob add() aufgerufen wurde, und die übergebenen Chunks holen
        verify(vectorStore).add(chunksCaptor.capture());
        List<Document> chunks = chunksCaptor.getValue();

        // Anzahl der Chunks und bekannte Textstellen am Anfang und Ende prüfen
        assertTrue(chunks.size() > 1,
                "Die Vorlesung soll in mehrere Chunks aufgeteilt werden.");
        assertTrue(chunks.get(0).getText().contains("IK Einführung in die Makroökonomie"),
                "Der Titel fehlt im ersten Chunk.");
        assertTrue(chunks.get(chunks.size() - 1).getText()
                        .contains("München 2021, Kapitel 1 und 2."),
                "Die Literaturangabe fehlt im letzten Chunk.");

        System.out.println("Anzahl der Chunks: " + chunks.size());

        // Jeden Chunk ausgeben und seine Dokument-ID prüfen
        for (int i = 0; i < chunks.size(); i++) {
            Document chunk = chunks.get(i);
            Object chunkDocumentId = chunk.getMetadata().get("studyDocumentId");

            System.out.printf("%n======== Chunk %d von %d | studyDocumentId = %s ========%n",
                    i + 1, chunks.size(), chunkDocumentId);
            System.out.println(chunk.getText());

            assertEquals(documentId, chunkDocumentId,
                    "Falsche Dokument-ID bei Chunk " + (i + 1));
        }
    }
}