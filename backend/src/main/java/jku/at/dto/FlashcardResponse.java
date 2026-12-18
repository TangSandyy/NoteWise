package jku.at.dto;

import jku.at.entity.Flashcard;
import jku.at.entity.FlashcardStatus;

import java.time.LocalDateTime;

// Daten, die das Backend zu einer Karteikarte zurückgibt
public record FlashcardResponse(Long id, String question, String answer, FlashcardStatus status,
                                LocalDateTime createdAt) {

    public static FlashcardResponse from(Flashcard flashcard) {
        return new FlashcardResponse(flashcard.getId(), flashcard.getQuestion(), flashcard.getAnswer(),
                flashcard.getStatus(), flashcard.getCreatedAt());
    }
}
