package jku.at.service;

import org.apache.tika.Tika;
import org.apache.tika.exception.TikaException;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.nio.file.Path;

@Service
public class DocumentTextExtractorService {

    private final Tika tika = new Tika();

    // Apache Tika extrahiert den Text des PDFs das unter storagePath abgelegt ist und gibt ihn als String zurück
    public String extractTextFromStoredPdf(String storagePath)
            throws IOException, TikaException {
        return tika.parseToString(Path.of(storagePath).toFile()).strip();
    }
}