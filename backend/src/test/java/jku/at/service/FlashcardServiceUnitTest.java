package jku.at.service;

import jku.at.repository.FlashcardRepository;
import jku.at.repository.StudyDocumentRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.ai.chat.model.ChatModel;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class FlashcardServiceUnitTest {

    @Mock
    private StudyDocumentRepository studyDocumentRepository;

    @Mock
    private FlashcardRepository flashcardRepository;

    // Ersetzt das echte KI-Modell durch einen Mock
    @Mock
    private ChatModel chatModel;

    @InjectMocks
    private FlashcardService flashcardService;

    // Prüft, ob gültige Karten übernommen werden
    @Test
    void keepsValidCards() {
        when(chatModel.call(anyString())).thenReturn("""
                {
                    "cards": [
                        {"question": "Was ist das BIP?",
                         "answer": "Bruttoinlandsprodukt"}
                    ]
                }
                """);

        var cards = flashcardService.generateFromText("Testinhalt");

        assertEquals(1, cards.size());
        assertEquals("Was ist das BIP?", cards.get(0).question());
        assertEquals("Bruttoinlandsprodukt", cards.get(0).answer());
    }

    // Prüft, ob ungültige Karten entfernt werden
    @Test
    void removesInvalidCards() {
        when(chatModel.call(anyString())).thenReturn("""
                {
                    "cards": [
                        null,
                        {"question": null, "answer": "Antwort"},
                        {"question": "Frage", "answer": null},
                        {"question": "", "answer": "Antwort"},
                        {"question": "Frage", "answer": ""},
                        {"question": "   ", "answer": "Antwort"},
                        {"question": "Frage", "answer": "   "},
                        {"question": "Gültige Frage",
                         "answer": "Gültige Antwort"}
                    ]
                }
                """);

        var cards = flashcardService.generateFromText("Testinhalt");

        assertEquals(1, cards.size());
        assertEquals("Gültige Frage", cards.get(0).question());
        assertEquals("Gültige Antwort", cards.get(0).answer());
    }

    // Prüft, ob identische Karteikarten entfernt werden
    @Test
    void removesDuplicateCards() {
        when(chatModel.call(anyString())).thenReturn("""
                {
                    "cards": [
                        {"question": "Frage 1", "answer": "Antwort 1"},
                        {"question": "Frage 1", "answer": "Antwort 1"},
                        {"question": "Frage 2", "answer": "Antwort 2"}
                    ]
                }
                """);

        var cards = flashcardService.generateFromText("Testinhalt");

        assertEquals(List.of(
                new FlashcardService.GeneratedCard("Frage 1", "Antwort 1"),
                new FlashcardService.GeneratedCard("Frage 2", "Antwort 2")
        ), cards);
    }

    // Prüft, ob überflüssige Leerzeichen entfernt werden
    @Test
    void trimsWhitespace() {
        when(chatModel.call(anyString())).thenReturn("""
                {
                    "cards": [
                        {"question": "  Frage  ",
                         "answer": "  Antwort  "}
                    ]
                }
                """);

        var cards = flashcardService.generateFromText("Testinhalt");

        assertEquals(1, cards.size());
        assertEquals("Frage", cards.get(0).question());
        assertEquals("Antwort", cards.get(0).answer());
    }

    // Prüft Duplikate mit unterschiedlichen äußeren Leerzeichen
    @Test
    void removesDuplicatesAfterTrimming() {
        when(chatModel.call(anyString())).thenReturn("""
                {
                    "cards": [
                        {"question": "Frage", "answer": "Antwort"},
                        {"question": "  Frage  ", "answer": "  Antwort  "}
                    ]
                }
                """);

        var cards = flashcardService.generateFromText("Testinhalt");

        assertEquals(1, cards.size());
    }

    // Prüft, ob eine leere Kartenliste zulässig ist
    @Test
    void acceptsEmptyCardList() {
        when(chatModel.call(anyString())).thenReturn("""
                {"cards": []}
                """);

        var cards = flashcardService.generateFromText("Testinhalt");

        assertTrue(cards.isEmpty());
    }

    // Prüft, ob ausschließlich ungültige Karten entfernt werden
    @Test
    void returnsEmptyListWhenAllCardsAreInvalid() {
        when(chatModel.call(anyString())).thenReturn("""
                {
                    "cards": [
                        {"question": "", "answer": "Antwort"},
                        {"question": "Frage", "answer": null}
                    ]
                }
                """);

        var cards = flashcardService.generateFromText("Testinhalt");

        assertTrue(cards.isEmpty());
    }
}