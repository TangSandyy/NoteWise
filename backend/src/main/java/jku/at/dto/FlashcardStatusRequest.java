package jku.at.dto;

import jakarta.validation.constraints.NotNull;
import jku.at.entity.FlashcardStatus;

// Was das Frontend schickt, wenn eine Karte beim Lernen als richtig oder falsch markiert wird
public record FlashcardStatusRequest(@NotNull FlashcardStatus status) {
}
