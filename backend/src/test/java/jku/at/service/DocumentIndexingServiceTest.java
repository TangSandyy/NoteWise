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

@ExtendWith(MockitoExtension.class)
class DocumentIndexingServiceTest {

    @Mock
    private VectorStore vectorStore;

    @Captor
    private ArgumentCaptor<List<Document>> chunksCaptor;

    @Test
    void indexesStoredPdfChunksWithStudyDocumentId() throws Exception {
        var pdf = getClass().getResource("/pdfs/NoteWiseTestDocument.pdf");
        assertNotNull(pdf, "Das Test-PDF fehlt unter src/test/resources/pdfs.");

        Long documentId = 42L;
        StudyDocument studyDocument = new StudyDocument();
        ReflectionTestUtils.setField(studyDocument, "id", documentId);
        studyDocument.setStoragePath(Path.of(pdf.toURI()).toString());

        String text = new DocumentTextExtractorService()
                .extractTextFromStoredPdf(studyDocument.getStoragePath());
        studyDocument.setContent(text);

        DocumentIndexingService indexingService = new DocumentIndexingService(
                new DocumentChunkingService(), vectorStore);

        indexingService.index(studyDocument);

        verify(vectorStore).add(chunksCaptor.capture());
        List<Document> chunks = chunksCaptor.getValue();

        assertTrue(chunks.size() > 1,
                "Die Vorlesung soll in mehrere Chunks aufgeteilt werden.");
        assertTrue(chunks.get(0).getText().contains("IK Einführung in die Makroökonomie"),
                "Der Titel fehlt im ersten Chunk.");
        assertTrue(chunks.get(chunks.size() - 1).getText()
                        .contains("München 2021, Kapitel 1 und 2."),
                "Die Literaturangabe fehlt im letzten Chunk.");

        System.out.println("Anzahl der Chunks: " + chunks.size());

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