package jku.at.dto;

import jakarta.validation.constraints.NotBlank;

// Frage, die das Frontend (oder Swagger) zu einem Dokument an den Chat schickt
public record ChatRequest(@NotBlank String question) {
}
