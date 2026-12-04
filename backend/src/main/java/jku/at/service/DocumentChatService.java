package jku.at.service;

import jku.at.dto.ChatResponse;
import jku.at.entity.StudyDocument;
import jku.at.entity.User;
import jku.at.repository.StudyDocumentRepository;
import org.apache.tika.exception.TikaException;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.client.advisor.MessageChatMemoryAdvisor;
import org.springframework.ai.chat.memory.ChatMemory;
import org.springframework.ai.document.Document;
import org.springframework.ai.vectorstore.SearchRequest;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.io.IOException;
import java.util.List;
import java.util.stream.Collectors;

@Service
public class DocumentChatService {

    private static final String START_CHAT_PROMPT = """
                                                Du bist ein pädagogischer Lernassistent. Beantworte alle folgenden
                                                Fragen ausschließlich auf Basis des vorliegenden Dokuments. Beantworte
                                                Fragen konkret und strukturiert. Wenn die Antwort nicht im Kontext
                                                steht, sage das ehrlich.""";

    private final ChatClient chatClient;
    private final VectorStore vectorStore;
    private final StudyDocumentRepository studyDocumentRepository;
    private final ChatMemory chatMemory;
    private final DocumentTextExtractorService textExtractor;
    private final DocumentIndexingService indexingService;

    public DocumentChatService(ChatClient.Builder chatClientBuilder,
                               VectorStore vectorStore,
                               StudyDocumentRepository studyDocumentRepository,
                               ChatMemory chatMemory,
                               DocumentTextExtractorService textExtractor,
                               DocumentIndexingService indexingService) {
        this.chatClient = chatClientBuilder
                .defaultSystem(START_CHAT_PROMPT)
                // Gedaechtnis: schickt die letzten Nachrichten des Gespraechs bei jeder Frage mit
                .defaultAdvisors(MessageChatMemoryAdvisor.builder(chatMemory).build())
                .build();
        this.vectorStore = vectorStore;
        this.studyDocumentRepository = studyDocumentRepository;
        this.chatMemory = chatMemory;
        this.textExtractor = textExtractor;
        this.indexingService = indexingService;
    }

    @Transactional
    public ChatResponse startChat(Long courseId, Long documentId, User user) {
        // Prüfe, ob das Dokument zu diesem Kurs und dem eingeloggten User gehört
        StudyDocument document = findOwnDocument(courseId, documentId, user);

        // Prüfe, ob das Dokument schon in der Vektor-DB liegt
        boolean alreadyIndexed = !vectorStore.similaritySearch(SearchRequest.builder()
                .query(document.getFileName()).topK(1)
                .filterExpression("studyDocumentId == " +
                        document.getId()).build()).isEmpty();

        if (!alreadyIndexed) {
            // Lies den Text aus, falls er noch fehlt
            if(document.getContent() == null || document.getContent().isBlank()) {
                document.setContent(extractText(document));
                if (document.getContent().isBlank()) {
                    throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_ENTITY,
                            "Im PDF wurde kein Text gefunden.");
                }
            }
            // Text in Chunks zerlegen und in die Vektor-Datenbank legen
            indexingService.index(document);
        }

        // Lösche bisherigen Gesprächsverlauf zu diesem Dokument, falls es noch welchen gibt
        chatMemory.clear(conversationId(document, user));

        return new ChatResponse("Chat gestartet. Stelle mir eine Frage zum Dokument " +
                document.getFileName() + "!");
    }

    @Transactional(readOnly = true)
    public ChatResponse ask(Long courseId, Long documentId, String question, User user) {
        // Dokument aufrufen
        StudyDocument document = findOwnDocument(courseId, documentId, user);

        // Passende Chunks aus dem Dokument abfragen
        List<Document> chunks = vectorStore.similaritySearch(SearchRequest.builder()
                .query(question).topK(5).filterExpression("studyDocumentId == " +
                        document.getId()).build());

        if(chunks.isEmpty()) {
            return new ChatResponse("Zu diesem Dokument wurden noch keine Inhalte gefunden");
        }

        // Chunks zu einem Kontext zusammenbauen
        String context = chunks.stream().map(Document::getText).collect(Collectors.joining("\n---\n"));

        // Prompt bauen und KI fragen
        String answer = chatClient.prompt()
                // sagt dem Gedaechtnis, zu welchem Gespraech diese Frage gehoert
                .advisors(a -> a.param(ChatMemory.CONVERSATION_ID, conversationId(document, user)))
                .user(u -> u.text("""
                        Textauszüge aus dem Dokument "{fileName}":
                        {context}
                        
                        Frage: {question}
                        """)
                    .param("fileName", document.getFileName())
                    .param("context", context)
                    .param("question", question))
                .call().content();
        return new ChatResponse(answer);
    }


    //Gespraechsverlauf eines Users zu einem Dokument loeschen ("neuer Chat")
   /* @Transactional(readOnly = true)
    public void resetConversation(Long documentId, User user) {
        StudyDocument document = findOwnDocument(documentId, user);
        chatMemory.clear(conversationId(document, user));
    }*/

    private StudyDocument findOwnDocument(Long courseId, Long documentId, User user) {
        return studyDocumentRepository.findByIdAndCourseId(documentId, courseId)
                .filter(doc -> doc.getCourse().getUser().getId().equals(user.getId()))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Dokument mit ID " + documentId +
                        " nicht gefunden"));
    }

    private String extractText(StudyDocument document) {
        try {
            return textExtractor.extractTextFromStoredPdf(document.getStoragePath());
        } catch (IOException | TikaException e) {
            throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_ENTITY,
                    "Der Text konnte nicht aus dem PDF gelesen werden.", e);
        }
    }

    // Jeder User hat pro Dokument ein eigenes Gespraech
    private String conversationId(StudyDocument document, User user) {
        return user.getId() + "-" + document.getId();
    }
}
