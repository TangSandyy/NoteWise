package jku.at.console;

import jku.at.dto.StudyDocumentResponse;
import jku.at.entity.User;
import jku.at.repository.UserRepository;
import jku.at.service.DocumentChatService;
import jku.at.service.StudyDocumentService;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Scanner;

// Chat in der Konsole, zum Ausprobieren ohne Frontend.
// Wird nur von ConsoleChatApplication gestartet, die normale App ist davon nicht betroffen.
@Component
public class ConsoleChat {

    private final UserRepository userRepository;
    private final StudyDocumentService studyDocumentService;
    private final DocumentChatService documentChatService;

    public ConsoleChat(UserRepository userRepository,
                       StudyDocumentService studyDocumentService,
                       DocumentChatService documentChatService) {
        this.userRepository = userRepository;
        this.studyDocumentService = studyDocumentService;
        this.documentChatService = documentChatService;
    }

    public void start(String username, Scanner scanner) {
        // 1. User laden (in der Konsole gibt es keinen Keycloak-Login)
        User user = userRepository.findByUsername(username)
                .orElseThrow(() -> new IllegalArgumentException("User " + username + " nicht gefunden"));

        // 2. Dokument auswählen
        StudyDocumentResponse document = chooseDocument(user, scanner);
        if (document == null) {
            return;
        }

        // 3. Dokument in die Vektor-Datenbank legen, damit der Chat die Textstellen findet
        System.out.println("Dokument wird vorbereitet ...");
        studyDocumentService.index(document.id(), user);

        // 4. Chatten, bis "exit" eingegeben wird
        chat(document, user, scanner);
    }

    private StudyDocumentResponse chooseDocument(User user, Scanner scanner) {
        List<StudyDocumentResponse> documents = studyDocumentService.getDocuments(user);
        if (documents.isEmpty()) {
            System.out.println("Du hast noch keine Dokumente.");
            return null;
        }

        System.out.println("\nDeine Dokumente:");
        for (StudyDocumentResponse document : documents) {
            System.out.println("  " + document.id() + ": " + document.fileName()
                    + " (" + document.courseName() + ")");
        }

        while (true) {
            System.out.print("Nummer des Dokuments: ");
            System.out.flush();
            if (!scanner.hasNextLine()) {
                return null;
            }
            String input = scanner.nextLine().strip();
            for (StudyDocumentResponse document : documents) {
                if (document.id().toString().equals(input)) {
                    return document;
                }
            }
            System.out.println("Diese Nummer gibt es nicht, bitte noch einmal.");
        }
    }

    private void chat(StudyDocumentResponse document, User user, Scanner scanner) {
        System.out.println("\nChat zu " + document.fileName());
        System.out.println("\"neu\" startet ein neues Gespräch, \"exit\" beendet den Chat.");

        while (true) {
            System.out.print("\nDu: ");
            System.out.flush();
            if (!scanner.hasNextLine()) {
                return;
            }
            String question = scanner.nextLine().strip();

            if (question.isEmpty()) {
                continue;
            }
            if (question.equalsIgnoreCase("exit")) {
                System.out.println("Chat beendet.");
                return;
            }
            if (question.equalsIgnoreCase("neu")) {
                documentChatService.resetConversation(document.id(), user);
                System.out.println("Neues Gespräch gestartet.");
                continue;
            }

            try {
                System.out.println("\nKI: " + documentChatService.ask(document.id(), question, user));
            } catch (RuntimeException e) {
                // z. B. kein Internet: Fehler anzeigen und weiterchatten
                System.out.println("\nFehler beim KI-Aufruf: " + e.getMessage());
            }
        }
    }
}
