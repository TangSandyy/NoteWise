package jku.at.console;

import jku.at.NoteWiseApplication;
import org.springframework.boot.SpringApplication;
import org.springframework.context.ConfigurableApplicationContext;

import java.nio.charset.Charset;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Scanner;

// Startet NoteWise mit einem Chat in der Konsole (grüner Pfeil neben main)
public class ConsoleChatApplication {

    // Testuser aus dem DataInitializer
    private static final String USERNAME = "elisabeth";

    public static void main(String[] args) {
        // Einstellungen nur für den Konsolen-Chat
        System.setProperty("spring.devtools.restart.enabled", "false");
        System.setProperty("server.port", "0");                 // freier Port, falls die App schon auf 8080 läuft
        System.setProperty("spring.jpa.show-sql", "false");     // kein SQL zwischen den Chat-Nachrichten
        System.setProperty("logging.level.root", "WARN");

        // IntelliJ startet oft im Projektordner statt in backend, dann die Dateien dort suchen
        if (!Files.exists(Path.of("compose.yaml")) && Files.exists(Path.of("backend", "compose.yaml"))) {
            System.setProperty("spring.docker.compose.file", "backend/compose.yaml");
            System.setProperty("spring.config.import", "optional:file:backend/.env[.properties]");
        }

        System.out.println("NoteWise startet, das kann kurz dauern ...");
        try (ConfigurableApplicationContext context = SpringApplication.run(NoteWiseApplication.class, args);
             Scanner scanner = new Scanner(System.in, consoleCharset())) {
            context.getBean(ConsoleChat.class).start(USERNAME, scanner);
        }
    }

    // Zeichensatz der Konsole, damit Umlaute in den Fragen richtig ankommen
    private static Charset consoleCharset() {
        String name = System.getProperty("stdin.encoding", System.getProperty("stdout.encoding"));
        return name == null ? Charset.defaultCharset() : Charset.forName(name);
    }
}
