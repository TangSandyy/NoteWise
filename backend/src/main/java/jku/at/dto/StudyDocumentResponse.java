package jku.at.dto;

import jku.at.entity.StudyDocument;

import java.time.LocalDateTime;

// Daten, die das Backend zu einem hochgeladenen Dokument zurückgibt (ohne Speicherort und ohne den ganzen Text)
public record StudyDocumentResponse(Long id, String fileName, LocalDateTime uploadedAt) {

    public static StudyDocumentResponse from(StudyDocument document) {
        return new StudyDocumentResponse(document.getId(), document.getFileName(), document.getUploadedAt());
    }
}
