package jku.at.service;

import java.util.List;

import org.springframework.ai.document.Document;
import org.springframework.ai.transformer.splitter.TokenTextSplitter;
import org.springframework.stereotype.Service;

@Service
public class DocumentChunkingService {

    // Teilt den ausgelesenen PDF Text auf. Jeder Chunk ist ein Spring-AI-Document
    public List<Document> split(String text) {
        return textSplitter.apply(List.of(new Document(text)));
    }

    // Einstellungen noch testen, können noch geändert und angepasst werden: Deepeval
    private final TokenTextSplitter textSplitter = TokenTextSplitter.builder()
            .withChunkSize(800)             // Zielgröße 800 Tokens pro Chunk
            .withMinChunkSizeChars(350)     // Vermeidet zu frühe Schnitte an Satzzeichen
            .withMinChunkLengthToEmbed(5)   // Filtert sehr kurze Textstücke beim Aufteilen
            .withMaxNumChunks(10000)        // Maximal 10.000 Chunks
            .withKeepSeparator(true)        // Trennzeichen des Textes beibehalten
            .build();
}