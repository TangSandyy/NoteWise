package jku.at.service;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Consumer;

import jku.at.entity.Course;
import jku.at.entity.StudyDocument;
import jku.at.entity.User;
import jku.at.repository.StudyDocumentRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Answers;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.memory.ChatMemory;
import org.springframework.ai.chat.memory.MessageWindowChatMemory;
import org.springframework.ai.document.Document;
import org.springframework.ai.vectorstore.SearchRequest;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.http.HttpStatus;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.server.ResponseStatusException;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

// Unit-Test: Datenbank, Vektor-Datenbank und OpenAI werden durch Attrappen (Mocks) ersetzt
@ExtendWith(MockitoExtension.class)
class DocumentChatServiceTest {

    @Mock
    private StudyDocumentRepository studyDocumentRepository;

    @Mock
    private VectorStore vectorStore;

    // RETURNS_SELF: defaultSystem(...), defaultAdvisors(...) usw. geben einfach wieder den Builder zurück
    @Mock(answer = Answers.RETURNS_SELF)
    private ChatClient.Builder chatClientBuilder;

    @Mock
    private ChatClient chatClient;

    // Attrappe für die Kette prompt().advisors(...).user(...).call().content()
    @Mock(answer = Answers.RETURNS_SELF)
    private ChatClient.ChatClientRequestSpec requestSpec;

    @Mock
    private ChatClient.CallResponseSpec callResponse;

    private DocumentChatService service;
    private User anna;

    @BeforeEach
    void setUp() {
        when(chatClientBuilder.build()).thenReturn(chatClient);
        ChatMemory chatMemory = MessageWindowChatMemory.builder().build();
        service = new DocumentChatService(chatClientBuilder, vectorStore, studyDocumentRepository, chatMemory);

        anna = user(1L);
    }

    @Test
    void eigenesDokument_liefertAntwortDerKi() {
        when(studyDocumentRepository.findById(5L)).thenReturn(Optional.of(document(5L, anna)));
        when(vectorStore.similaritySearch(any(SearchRequest.class))).thenReturn(List.of(
                new Document("Das BIP misst die Wirtschaftsleistung.", Map.of("studyDocumentId", 5L))));
        when(chatClient.prompt()).thenReturn(requestSpec);
        when(requestSpec.call()).thenReturn(callResponse);
        when(callResponse.content()).thenReturn("Das BIP ist ...");

        String antwort = service.ask(5L, "Was ist das BIP?", anna);

        assertEquals("Das BIP ist ...", antwort);

        // Wurde in der Vektor-Datenbank mit der Frage und nur in Dokument 5 gesucht?
        ArgumentCaptor<SearchRequest> captor = ArgumentCaptor.forClass(SearchRequest.class);
        verify(vectorStore).similaritySearch(captor.capture());
        assertEquals("Was ist das BIP?", captor.getValue().getQuery());
        assertTrue(captor.getValue().getFilterExpression().toString().contains("studyDocumentId"));

        // Ausgabe: System-Prompt, Frage an die KI (so wie sie gesendet würde) und Antwort
        System.out.println("\n======== System-Prompt ========");
        System.out.println(systemPrompt());
        System.out.println("======== Frage an die KI ========");
        System.out.println(gesendeterUserPrompt());
        System.out.println("======== Antwort der KI (Attrappe, kein echtes OpenAI) ========");
        System.out.println(antwort);
    }

    @Test
    void unbekannteDokumentId_wirft404() {
        when(studyDocumentRepository.findById(99L)).thenReturn(Optional.empty());

        ResponseStatusException fehler = assertThrows(ResponseStatusException.class,
                () -> service.ask(99L, "Frage", anna));

        assertEquals(HttpStatus.NOT_FOUND, fehler.getStatusCode());
        verifyNoInteractions(vectorStore); // es darf gar nicht erst gesucht werden
    }

    @Test
    void fremdesDokument_wirft404() {
        User bernd = user(2L);
        when(studyDocumentRepository.findById(7L)).thenReturn(Optional.of(document(7L, bernd)));

        ResponseStatusException fehler = assertThrows(ResponseStatusException.class,
                () -> service.ask(7L, "Frage", anna));

        assertEquals(HttpStatus.NOT_FOUND, fehler.getStatusCode());
        verifyNoInteractions(vectorStore);
    }

    @Test
    void keineChunksGefunden_fragtKiNicht() {
        when(studyDocumentRepository.findById(5L)).thenReturn(Optional.of(document(5L, anna)));
        when(vectorStore.similaritySearch(any(SearchRequest.class))).thenReturn(List.of());

        String antwort = service.ask(5L, "Was ist das BIP?", anna);

        assertTrue(antwort.startsWith("Zu diesem Dokument wurden noch keine Inhalte gefunden"));
        verify(chatClient, never()).prompt(); // OpenAI wird nicht aufgerufen
    }

    // --- Hilfsmethoden für die Ausgabe ---

    // Holt den System-Prompt, den der Service beim Erstellen des ChatClients gesetzt hat
    private String systemPrompt() {
        ArgumentCaptor<String> captor = ArgumentCaptor.forClass(String.class);
        verify(chatClientBuilder).defaultSystem(captor.capture());
        return captor.getValue().strip();
    }

    // Baut den User-Prompt so zusammen, wie der Service ihn an die KI schicken würde:
    // Vorlage mit {fileName}, {context}, {question} und die eingesetzten Werte
    @SuppressWarnings("unchecked")
    private String gesendeterUserPrompt() {
        ArgumentCaptor<Consumer<ChatClient.PromptUserSpec>> consumerCaptor =
                ArgumentCaptor.forClass(Consumer.class);
        verify(requestSpec).user(consumerCaptor.capture());
        Consumer<ChatClient.PromptUserSpec> userPrompt = consumerCaptor.getValue();

        // Attrappe, die sich Vorlage und Werte merkt
        StringBuilder vorlage = new StringBuilder();
        Map<String, Object> werte = new LinkedHashMap<>();
        ChatClient.PromptUserSpec spec = mock(ChatClient.PromptUserSpec.class, Answers.RETURNS_SELF);
        when(spec.text(anyString())).thenAnswer(inv -> {
            vorlage.append((String) inv.getArgument(0));
            return spec;
        });
        when(spec.param(anyString(), any())).thenAnswer(inv -> {
            werte.put(inv.getArgument(0), inv.getArgument(1));
            return spec;
        });
        userPrompt.accept(spec);

        String prompt = vorlage.toString();
        for (Map.Entry<String, Object> wert : werte.entrySet()) {
            prompt = prompt.replace("{" + wert.getKey() + "}", String.valueOf(wert.getValue()));
        }
        return prompt.strip();
    }

    // --- Hilfsmethoden für Testdaten ---

    private User user(Long id) {
        User user = new User();
        ReflectionTestUtils.setField(user, "id", id);
        return user;
    }

    private StudyDocument document(Long id, User owner) {
        Course course = new Course();
        course.setUser(owner);

        StudyDocument document = new StudyDocument();
        ReflectionTestUtils.setField(document, "id", id);
        document.setFileName("Makro_VO1.pdf");
        document.setCourse(course);
        return document;
    }
}
