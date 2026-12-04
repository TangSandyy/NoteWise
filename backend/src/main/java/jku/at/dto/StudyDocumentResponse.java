package jku.at.dto;

import jku.at.entity.StudyDocument;

// Daten, die das Backend zu einem Dokument zurückgibt (ohne den ganzen Text)
public record StudyDocumentResponse(Long id, String fileName, Long courseId, String courseName) {

    public static StudyDocumentResponse from(StudyDocument document) {
        return new StudyDocumentResponse(document.getId(), document.getFileName(),
                document.getCourse().getId(), document.getCourse().getName());
    }
}
