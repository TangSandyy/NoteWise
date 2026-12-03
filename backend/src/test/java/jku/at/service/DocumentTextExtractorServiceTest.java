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
        // Test-PDF laden und prüfen, ob es vorhanden ist
        var pdf = getClass().getResource("/pdfs/NoteWiseTestDocument.pdf");
        assertNotNull(pdf, "Das Test-PDF fehlt unter src/test/resources/pdfs.");

        // Pfad zum PDF im Testdokument hinterlegen
        StudyDocument document = new StudyDocument();
        document.setStoragePath(Path.of(pdf.toURI()).toString());

        // Text aus dem PDF extrahieren
        String text = new DocumentTextExtractorService()
                .extractTextFromStoredPdf(document.getStoragePath());

        // Extrahierten Text in der Konsole anzeigen
        System.out.println("=== Extrahierter PDF-Text ===");
        System.out.println(text);

        // Prüfen, ob der Text bekannte Stellen der ersten und letzten Seite enthält
        assertTrue(text.contains("IK Einführung in die Makroökonomie"),
                "Der Titel auf der ersten Seite fehlt.");
        assertTrue(text.contains("München 2021, Kapitel 1 und 2."),
                "Die Literaturangabe auf der letzten Seite fehlt.");
    }

    @Test
    void splitsStoredPdfTextIntoChunks() throws Exception {
        // Test-PDF laden und den Pfad im Testdokument hinterlegen
        var pdf = getClass().getResource("/pdfs/NoteWiseTestDocument.pdf");
        assertNotNull(pdf, "Das Test-PDF fehlt unter src/test/resources/pdfs.");

        StudyDocument document = new StudyDocument();
        document.setStoragePath(Path.of(pdf.toURI()).toString());

        // PDF-Text extrahieren und in kleinere Abschnitte teilen
        String text = new DocumentTextExtractorService()
                .extractTextFromStoredPdf(document.getStoragePath());

        List<Document> chunks = new DocumentChunkingService().split(text);

        // Anzahl und Inhalt der Chunks in der Konsole anzeigen
        System.out.println("Anzahl der Chunks: " + chunks.size());
        for (int i = 0; i < chunks.size(); i++) {
            System.out.printf("%n===================== Chunk %d von %d =====================%n", i + 1, chunks.size());
            System.out.println(chunks.get(i).getText());
        }

        // Prüfen, ob mehrere Chunks entstehen und die erwarteten Textstellen enthalten sind
        assertTrue(chunks.size() > 1, "Die Vorlesung soll in mehrere Chunks aufgeteilt werden.");
        assertTrue(chunks.get(0).getText().contains("IK Einführung in die Makroökonomie"),
                "Der Titel fehlt im ersten Chunk.");
        assertTrue(chunks.get(chunks.size() - 1).getText().contains("München 2021, Kapitel 1 und 2."),
                "Die Literaturangabe fehlt im letzten Chunk.");
    }
}
