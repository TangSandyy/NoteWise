package jku.at.service;

import jku.at.entity.StudyDocument;
import org.junit.jupiter.api.Test;

import org.springframework.ai.document.Document;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DocumentTextExtractorServiceTest {

    @Test
    void extractsTextFromStoredPdf() throws Exception {
        var pdf = getClass().getResource("/pdfs/NoteWiseTestDocument.pdf");
        assertNotNull(pdf, "Das Test-PDF fehlt unter src/test/resources/pdfs.");

        StudyDocument document = new StudyDocument();
        document.setStoragePath(Path.of(pdf.toURI()).toString());

        String text = new DocumentTextExtractorService()
                .extractTextFromStoredPdf(document.getStoragePath());

        System.out.println("=== Extrahierter PDF-Text ===");
        System.out.println(text);

        assertTrue(text.contains("IK Einführung in die Makroökonomie"),
                "Der Titel auf der ersten Seite fehlt.");
        assertTrue(text.contains("München 2021, Kapitel 1 und 2."),
                "Die Literaturangabe auf der letzten Seite fehlt.");
    }

    @Test
    void splitsStoredPdfTextIntoChunks() throws Exception {
        var pdf = getClass().getResource("/pdfs/NoteWiseTestDocument.pdf");
        assertNotNull(pdf, "Das Test-PDF fehlt unter src/test/resources/pdfs.");

        StudyDocument document = new StudyDocument();
        document.setStoragePath(Path.of(pdf.toURI()).toString());

        String text = new DocumentTextExtractorService()
                .extractTextFromStoredPdf(document.getStoragePath());

        List<Document> chunks = new DocumentChunkingService().split(text);

        System.out.println("Anzahl der Chunks: " + chunks.size());
        for (int i = 0; i < chunks.size(); i++) {
            System.out.printf("%n===================== Chunk %d von %d =====================%n", i + 1, chunks.size());
            System.out.println(chunks.get(i).getText());
        }

        assertTrue(chunks.size() > 1, "Die Vorlesung soll in mehrere Chunks aufgeteilt werden.");
        assertTrue(chunks.get(0).getText().contains("IK Einführung in die Makroökonomie"),
                "Der Titel fehlt im ersten Chunk.");
        assertTrue(chunks.get(chunks.size() - 1).getText().contains("München 2021, Kapitel 1 und 2."),
                "Die Literaturangabe fehlt im letzten Chunk.");
    }
}
