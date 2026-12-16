package jku.at.service;

import jku.at.dto.ChatResponse;
import jku.at.entity.Course;
import jku.at.entity.StudyDocument;
import jku.at.entity.User;
import jku.at.repository.CourseRepository;
import jku.at.repository.StudyDocumentRepository;
import org.apache.tika.exception.TikaException;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.client.advisor.MessageChatMemoryAdvisor;
import org.springframework.ai.chat.memory.ChatMemory;
import org.springframework.ai.document.Document;
import org.springframework.ai.vectorstore.SearchRequest;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.ai.vectorstore.filter.Filter;
import org.springframework.ai.vectorstore.filter.FilterExpressionBuilder;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

@Service
public class DocumentChatService {

    private static final String START_CHAT_PROMPT = """
            Du bist ein pädagogischer Lernassistent. Beantworte alle folgenden
            Fragen ausschließlich auf Basis der vorliegenden Dokumente. Beantworte
            Fragen konkret und strukturiert. Wenn die Antwort nicht im Kontext
            steht, sage das ehrlich.""";

    private final ChatClient chatClient;
    private final VectorStore vectorStore;
    private final StudyDocumentRepository studyDocumentRepository;
    private final CourseRepository courseRepository;
    private final ChatMemory chatMemory; // Derzeitiger Standard von Spring AI: max. 20 Nachrichten werden gespeichert
    private final DocumentTextExtractorService textExtractor;
    private final DocumentIndexingService indexingService;

    // Gespräche, die mit startChat gestartet und noch nicht beendet wurden
    private final Set<String> activeChats = ConcurrentHashMap.newKeySet();

    public DocumentChatService(ChatClient.Builder chatClientBuilder,
                               VectorStore vectorStore,
                               StudyDocumentRepository studyDocumentRepository,
                               CourseRepository courseRepository,
                               ChatMemory chatMemory,
                               DocumentTextExtractorService textExtractor,
                               DocumentIndexingService indexingService) {
        this.chatClient = chatClientBuilder
                .defaultSystem(START_CHAT_PROMPT)
                // Gedächtnis: schickt die letzten Nachrichten des Gesprächs bei jeder Frage mit
                .defaultAdvisors(MessageChatMemoryAdvisor.builder(chatMemory).build())
                .build();
        this.vectorStore = vectorStore;
        this.studyDocumentRepository = studyDocumentRepository;
        this.courseRepository = courseRepository;
        this.chatMemory = chatMemory;
        this.textExtractor = textExtractor;
        this.indexingService = indexingService;
    }

    // Starte Chat zu allen Dokumenten innerhalb eines spezifischen Kurses
    @Transactional
    public ChatResponse startChat(Long courseId, User user) {
        // Prüfe, ob der Kurs dem eingeloggten User gehört
        Course course = findOwnCourse(courseId, user);

        // Prüfe, ob der Kurs Dokumente enthält
        List<StudyDocument> documents = studyDocumentRepository.findByCourseId(course.getId());
        if(documents.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_CONTENT,
                    "Dieser Kurs enthält keine Dokumente.");
        }

        // Gefundene Dokumente überprüfen und in usable/skipped speichern
        List<Long> usableDocumentIds = new ArrayList<>();
        List<String> skippedDocuments = new ArrayList<>();

        for (StudyDocument document : documents) {
            // Prüfe, ob Dokument in Vektor-DB bzw. ob Text fehlt
            if(documentPrepared(document)) {
                usableDocumentIds.add(document.getId());
            } else {
                skippedDocuments.add(document.getFileName());
            }
        }

        if (usableDocumentIds.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_CONTENT,
                    "Kein Dokument zu diesem Kurs enthält lesbaren Text.");
        }

        // Lösche bisherigen Gesprächsverlauf zu diesem Kurs, falls es noch welchen gibt
        chatMemory.clear(conversationId(course, user));

        // Chat gestartet - Rückmeldung und Kursname ausgeben
        activeChats.add(conversationId(course, user));
        String startMessage = "Chat zu " + course.getName() + " gestartet.";

        if (skippedDocuments.isEmpty()) {
            startMessage = startMessage + "\nStelle mir eine Frage!";
        } else {
            startMessage = startMessage + " Folgende Dokumente enthalten keinen lesbaren Text und werden nicht berücksichtigt:\n"
                + String.join("\n", skippedDocuments) + "\nStelle mir eine Frage zu den verbliebenen Dokumenten!";
        }

        return new ChatResponse(startMessage);
    }

/*    // Starte Chat zu einem spezifischen Dokument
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
            if (document.getContent() == null || document.getContent().isBlank()) {
                document.setContent(extractText(document));
                if (document.getContent().isBlank()) {
                    throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_CONTENT,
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
    }*/

    @Transactional(readOnly = true)
    public ChatResponse ask(Long courseId, String question, User user) {
        // Prüfe, ob der Kurs dem eingeloggten User gehört
        Course course = findOwnCourse(courseId, user);

        // Prüfe, ob noch ein gestarteter Chat zum Kurs existiert
        if (!activeChats.contains(conversationId(course, user))) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Der Chat wurde noch nicht gestartet. Bitte zuerst /chat/start aufrufen.");
        }

        // Alle Dokumente des Kurses
        Map<Long, String> fileNames = studyDocumentRepository.findByCourseId(course.getId()).stream()
                .collect(Collectors.toMap(StudyDocument::getId, StudyDocument::getFileName));

        if (fileNames.isEmpty()) {
            return new ChatResponse("Dieser Kurs enthält keine Dokumente.");
        }

        // Passende Chunks aus allen Dokumenten des Kurses abfragen
        Filter.Expression onlyThisCourse = new FilterExpressionBuilder()
                .in("studyDocumentId", fileNames.keySet().toArray())
                .build();

        List<Document> chunks = vectorStore.similaritySearch(SearchRequest.builder()
                .query(question)
                .topK(5)
                .filterExpression(onlyThisCourse)
                .build());

        if(chunks.isEmpty()) {
            return new ChatResponse("Zu diesem Kurs wurden noch keine Inhalte gefunden.");
        }

        // Chunks mit ihrer Quelle zu einem Kontext zusammenbauen
        String context = chunks.stream().map(chunk -> "[Quelle: " + fileNames.get(documentIdOf(chunk)) + "]\n" +
                chunk.getText()).collect(Collectors.joining("\n---\n"));

        // Prompt bauen und KI fragen
        String answer = chatClient.prompt()
                // sage dem Gedächtnis, zu welchem Gespräch diese Frage gehört
                .advisors(a -> a.param(ChatMemory.CONVERSATION_ID, conversationId(course, user)))
                .user(u -> u.text("""
                        Textauszüge aus den Dokumenten des Kurses "{courseName}":
                        {context}
                         
                        Frage: {question}
                        """)
                        .param("courseName", course.getName())
                        .param("context", context)
                        .param("question", question))
                .call().content();
        return new ChatResponse(answer);
    }

    /*@Transactional(readOnly = true)
    public ChatResponse ask(Long courseId, Long documentId, String question, User user) {
        StudyDocument document = findOwnDocument(courseId, documentId, user);

        // Passende Chunks aus dem Dokument abfragen
        List<Document> chunks = vectorStore.similaritySearch(SearchRequest.builder()
                .query(question).topK(5).filterExpression("studyDocumentId == " +
                        document.getId()).build());

        if (chunks.isEmpty()) {
            return new ChatResponse("Zu diesem Dokument wurden noch keine Inhalte gefunden");
        }

        // Chunks zu einem Kontext zusammenbauen
        String context = chunks.stream().map(Document::getText).collect(Collectors.joining("\n---\n"));

        // Prompt bauen und KI fragen
        String answer = chatClient.prompt()
                // sagt dem Gedächtnis, zu welchem Gespräch diese Frage gehört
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
    }*/

    @Transactional(readOnly = true)
    public void endChat(Long courseId, User user) {
        Course course = findOwnCourse(courseId, user);
        chatMemory.clear(conversationId(course, user));
        activeChats.remove(conversationId(course, user));
    }

    private Course findOwnCourse(Long courseId, User user) {
        return courseRepository.findByIdAndUserId(courseId, user.getId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Der Kurs wurde nicht gefunden."));
    }

//    private StudyDocument findOwnDocument(Long courseId, Long documentId, User user) {
//        return studyDocumentRepository.findByIdAndCourseId(documentId, courseId)
//                .filter(doc -> doc.getCourse().getUser().getId().equals(user.getId()))
//                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Dokument mit ID " + documentId +
//                        " nicht gefunden"));
//    }

    private boolean documentPrepared(StudyDocument document) {
        boolean alreadyIndexed = !vectorStore.similaritySearch(SearchRequest.builder()
                .query(document.getFileName()).topK(1)
                .filterExpression("studyDocumentId == " +
                        document.getId()).build()).isEmpty();
        if(alreadyIndexed) {
            return true;
        }
        if (document.getContent() == null || document.getContent().isBlank()) {
            try {
                document.setContent(extractText(document));
            } catch (ResponseStatusException e) {
                return false; // PDF nicht lesbar -> wird übersprungen
            }
            if (document.getContent().isBlank()) {
                return false;
            }
        }
        indexingService.index(document);
        return true;
    }

    private String extractText(StudyDocument document) {
        try {
            return textExtractor.extractTextFromStoredPdf(document.getStoragePath());
        } catch (IOException | TikaException e) {
            throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_CONTENT,
                    "Der Text konnte nicht aus dem PDF gelesen werden.", e);
        }
    }

    // Die Dokument-ID steht in den Metadaten jedes Chunks (siehe DocumentIndexingService)
    private Long documentIdOf(Document chunk) {
        return ((Number) chunk.getMetadata().get("studyDocumentId")).longValue();
    }

    // Jeder User hat pro Kurs max. ein eigenes Gespräch
    private String conversationId(Course course, User user) {
        return user.getId() + "-" + course.getId();
    }
}
