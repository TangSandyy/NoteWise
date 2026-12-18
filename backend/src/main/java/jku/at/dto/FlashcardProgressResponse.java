package jku.at.dto;

// Lernfortschritt eines Kartensets: wie viele Karten richtig, falsch oder noch offen sind
public record FlashcardProgressResponse(long total, long correct, long wrong, long notAnswered) {
}
