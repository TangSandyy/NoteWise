package jku.at.console;

import jku.at.dto.CourseResponse;
import jku.at.entity.User;
import jku.at.repository.UserRepository;
import jku.at.service.CourseService;
import jku.at.service.DocumentChatService;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Scanner;
import java.util.function.Function;

// NUR FÜR DEMOS: Chat mit der KI in der Konsole.
// Aktiv nur mit dem Profil "console-chat". Zum Entfernen einfach diese Datei löschen.
@Component
@Profile("console-chat")
@Order(Ordered.LOWEST_PRECEDENCE) // läuft nach dem DataInitializer, damit die Testdaten schon da sind
public class ConsoleChatDemo implements CommandLineRunner {
    // Testuser aus dem DataInitializer (in der Konsole gibt es keinen Keycloak-Login)
    private static final String USERNAME = "elisabeth";

    private final UserRepository userRepository;
    private final CourseService courseService;
    private final DocumentChatService documentChatService;

    public ConsoleChatDemo(UserRepository userRepository, CourseService courseService, DocumentChatService documentChatService) {
        this.userRepository = userRepository;
        this.courseService = courseService;
        this.documentChatService = documentChatService;
    }

    @Override
    public void run(String... args) {
        User user = userRepository.findByUsername(USERNAME)
                .orElseThrow(() -> new IllegalStateException("User " + USERNAME + " nicht gefunden"));
        Scanner scanner = new Scanner(System.in);

        // 1. Kurs auswählen
        CourseResponse course = choose("Deine Kurse", courseService.getCourses(user),
                CourseResponse::id, CourseResponse::name, scanner);
        if (course == null) {
            return;
        }

        // 2. Chat starten (alle Dokumente des Kurses vorbereiten, Gedächtnis leeren)
        System.out.println("\nDokumente werden vorbereitet ...");
        System.out.println("KI: " + documentChatService.startChat(course.id(), user).answer());
        System.out.println("(\"exit\" beendet den Chat)");

        // 3. Fragen stellen, bis "exit" eingegeben wird
        while (true) {
            System.out.print("\nDu: ");
            System.out.flush();
            if (!scanner.hasNextLine()) {
                break;
            }
            String question = scanner.nextLine().strip();
            if (question.isEmpty()) {
                continue;
            }
            if (question.equalsIgnoreCase("exit")) {
                break;
            }
            try {
                System.out.println("\nKI: " + documentChatService.ask(course.id(), question, user).answer());
            } catch (RuntimeException e) {
                // z. B. kein Internet: Fehler anzeigen und weiterchatten
                System.out.println("\nFehler: " + e.getMessage());
            }
        }

        // 4. Chat beenden (Gedächtnis leeren)
        documentChatService.endChat(course.id(), user);
        System.out.println("Chat beendet.");
    }

    private <T> T choose(String title, List<T> items, Function<T, Long> id, Function<T, String> name,
                         Scanner scanner) {
        if (items.isEmpty()) {
            System.out.println(title + ": keine Einträge vorhanden.");
            return null;
        }
        System.out.println("\n" + title + ":");
        for (T item : items) {
            System.out.println("  " + id.apply(item) + ": " + name.apply(item));
        }
        while (true) {
            System.out.print("Nummer: ");
            System.out.flush();
            if (!scanner.hasNextLine()) {
                return null;
            }
            String input = scanner.nextLine().strip();
            for (T item : items) {
                if (id.apply(item).toString().equals(input)) {
                    return item;
                }
            }
            System.out.println("Diese Nummer gibt es nicht, bitte noch einmal.");
        }
    }
}
