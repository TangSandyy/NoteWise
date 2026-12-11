package jku.at.dto;

import jku.at.entity.Flashcard;

import java.time.LocalDateTime;

// Daten, die das Backend zu einer Karteikarte zurückgibt
public record FlashcardResponse(Long id, String question, String answer, LocalDateTime createdAt) {

    public static FlashcardResponse from(Flashcard flashcard) {
        return new FlashcardResponse(flashcard.getId(), flashcard.getQuestion(), flashcard.getAnswer(),
                flashcard.getCreatedAt());
    }
}
