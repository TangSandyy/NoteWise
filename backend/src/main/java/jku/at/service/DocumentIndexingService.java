package jku.at.service;

import java.util.List;
import java.util.Map;

import jku.at.entity.StudyDocument;
import org.springframework.ai.document.Document;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.ai.vectorstore.filter.FilterExpressionBuilder;
import org.springframework.stereotype.Service;

// Indexiert Textabschnitte mit ihrer Dokument-ID für die spätere Chat-Suche
@Service
public class DocumentIndexingService {

    private final DocumentChunkingService chunkingService;
    private final VectorStore vectorStore;

    public DocumentIndexingService(
            DocumentChunkingService chunkingService, VectorStore vectorStore) {
        this.chunkingService = chunkingService;
        this.vectorStore = vectorStore;
    }

    public void index(StudyDocument studyDocument) {
        Long documentId = studyDocument.getId();
        // DocumentID holen
        if (documentId == null) {
            throw new IllegalArgumentException("Das Dokument braucht eine ID.");
        }

        // Extrahierten Text holen
        String text = studyDocument.getContent();
        if (text == null || text.isBlank()) {
            return;
        }

        // Chunks erzeugen und zuordnen
        List<Document> chunks = chunkingService.split(text).stream()
                .map(chunk -> new Document(
                        chunk.getText(), Map.of("studyDocumentId", documentId)))
                .toList();

        // Chunks speichern
        if (!chunks.isEmpty()) {
            vectorStore.add(chunks);
        }
    }

    // Entfernt alle Chunks eines Dokuments, damit der Chat nicht mehr aus gelöschten PDFs antwortet
    public void removeFromIndex(Long studyDocumentId) {
        vectorStore.delete(new FilterExpressionBuilder().eq("studyDocumentId", studyDocumentId).build());
    }
}
