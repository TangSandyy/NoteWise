package jku.at.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;

@Service
public class FileStorageService {

    private final Path uploadDir;

    public FileStorageService(@Value("${notewise.upload.dir}") String uploadDir) {
        this.uploadDir = Path.of(uploadDir);
    }

    // Speichert das PDF unter uploads/{userId}/{courseId}/ und gibt den Pfad für storagePath zurück.
    // Die Datei bekommt einen zufälligen Namen, damit sich zwei PDFs mit gleichem Namen nicht überschreiben.
    public String store(MultipartFile file, Long userId, Long courseId) {
        checkPdf(file);

        Path folder = uploadDir.resolve(userId.toString()).resolve(courseId.toString());
        Path target = folder.resolve(UUID.randomUUID() + ".pdf");

        try {
            Files.createDirectories(folder);
            try (InputStream in = file.getInputStream()) {
                Files.copy(in, target);
            }
        } catch (IOException e) {
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR,
                    "Datei konnte nicht gespeichert werden", e);
        }

        return target.toString();
    }

    // Prüft die ersten Bytes der Datei statt nur der Endung, weil man eine Endung einfach umbenennen kann.
    // Jedes echte PDF beginnt mit "%PDF-".
    private void checkPdf(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Es wurde keine Datei mitgeschickt");
        }

        try (InputStream in = file.getInputStream()) {
            byte[] start = in.readNBytes(5);
            if (!"%PDF-".equals(new String(start, StandardCharsets.US_ASCII))) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Es sind nur PDF-Dateien erlaubt");
            }
        } catch (IOException e) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Datei konnte nicht gelesen werden", e);
        }
    }

    // Löscht das PDF wieder, z. B. wenn ein Dokument gelöscht wird. Fehlt die Datei schon, passiert nichts.
    public void delete(String storagePath) {
        try {
            Files.deleteIfExists(Path.of(storagePath));
        } catch (IOException e) {
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR,
                    "Datei konnte nicht gelöscht werden", e);
        }
    }
}
