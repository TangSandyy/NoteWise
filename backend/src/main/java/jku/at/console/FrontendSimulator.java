package jku.at.console;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Scanner;

// NUR FÜR DEMOS: simuliert das Frontend in der Konsole (Chat pro Kurs).
// Loggt sich bei Keycloak ein und ruft die echten REST-Endpoints über HTTP auf.
// Voraussetzung: NoteWiseApplication läuft, und im Keycloak-Client ist "Direct access grants" aktiviert.
// Zum Entfernen einfach diese Datei löschen.
public class FrontendSimulator {

    private static final String API = "http://localhost:8080";
    private static final String TOKEN_URL = "http://localhost:8180/realms/notewise/protocol/openid-connect/token";
    private static final String CLIENT_ID = "notewise-frontend";
    private static final String USERNAME = "elisabeth";
    private static final String PASSWORD = "test";

    private static final HttpClient http = HttpClient.newHttpClient();
    private static final ObjectMapper json = new ObjectMapper();

    private static String token;
    private static Instant tokenTime;

    public static void main(String[] args) throws Exception {
        Scanner scanner = new Scanner(System.in);
        login();
        System.out.println("Eingeloggt als " + USERNAME);

        // 1. Kurs auswählen (wie die Liste im Frontend)
        JsonNode course = choose("Deine Kurse", send("GET", "/api/courses", null), "name", scanner);
        if (course == null) {
            return;
        }
        long courseId = course.get("id").asLong();
        String chatUrl = "/api/courses/" + courseId + "/chat";

        // 2. Klick auf "Chat starten"
        System.out.println("\nDokumente werden vorbereitet ...");
        try {
            System.out.println("KI: " + send("POST", chatUrl + "/start", null).get("answer").asText());
        } catch (Exception e) {
            // z. B. 422, wenn der Kurs keine Dokumente oder keinen lesbaren Text hat
            System.out.println("Chat konnte nicht gestartet werden: " + e.getMessage());
            return;
        }
        System.out.println("(\"exit\" beendet den Chat)");

        // 3. Nachrichten schicken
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
                JsonNode body = json.createObjectNode().put("question", question);
                System.out.println("KI: " + send("POST", chatUrl, body).get("answer").asText());
            } catch (Exception e) {
                System.out.println("Fehler: " + e.getMessage());
            }
        }

        // 4. Klick auf "Chat beenden"
        send("DELETE", chatUrl, null);
        System.out.println("Chat beendet.");
    }

    // Login wie im Frontend, nur ohne Browserfenster (Passwort direkt an Keycloak)
    private static void login() throws Exception {
        String form = "grant_type=password"
                + "&client_id=" + CLIENT_ID
                + "&username=" + URLEncoder.encode(USERNAME, StandardCharsets.UTF_8)
                + "&password=" + URLEncoder.encode(PASSWORD, StandardCharsets.UTF_8);
        HttpRequest request = HttpRequest.newBuilder(URI.create(TOKEN_URL))
                .header("Content-Type", "application/x-www-form-urlencoded")
                .POST(HttpRequest.BodyPublishers.ofString(form))
                .build();
        HttpResponse<String> response = http.send(request, HttpResponse.BodyHandlers.ofString());
        if (response.statusCode() != 200) {
            throw new IllegalStateException("Login fehlgeschlagen (" + response.statusCode() + "): " + response.body());
        }
        token = json.readTree(response.body()).get("access_token").asText();
        tokenTime = Instant.now();
    }

    // Schickt eine Anfrage mit Token ans Backend und zeigt an, welcher Endpoint aufgerufen wurde
    private static JsonNode send(String method, String path, JsonNode body) throws Exception {
        // Keycloak-Tokens gelten nur 5 Minuten, deshalb nach 4 Minuten neu einloggen
        if (tokenTime.plusSeconds(240).isBefore(Instant.now())) {
            login();
        }
        HttpRequest request = HttpRequest.newBuilder(URI.create(API + path))
                .header("Authorization", "Bearer " + token)
                .header("Content-Type", "application/json")
                .method(method, body == null
                        ? HttpRequest.BodyPublishers.noBody()
                        : HttpRequest.BodyPublishers.ofString(json.writeValueAsString(body)))
                .build();
        HttpResponse<String> response = http.send(request, HttpResponse.BodyHandlers.ofString());
        System.out.println("  [" + method + " " + path + " -> " + response.statusCode() + "]");
        if (response.statusCode() >= 400) {
            throw new IllegalStateException("HTTP " + response.statusCode() + ": " + response.body());
        }
        return response.body().isBlank() ? null : json.readTree(response.body());
    }

    // Zeigt eine nummerierte Liste an und lässt einen Eintrag auswählen
    private static JsonNode choose(String title, JsonNode items, String nameField, Scanner scanner) {
        if (items == null || items.isEmpty()) {
            System.out.println(title + ": keine Einträge vorhanden.");
            return null;
        }
        System.out.println("\n" + title + ":");
        for (JsonNode item : items) {
            System.out.println("  " + item.get("id").asLong() + ": " + item.get(nameField).asText());
        }
        while (true) {
            System.out.print("Nummer: ");
            System.out.flush();
            if (!scanner.hasNextLine()) {
                return null;
            }
            String input = scanner.nextLine().strip();
            for (JsonNode item : items) {
                if (item.get("id").asText().equals(input)) {
                    return item;
                }
            }
            System.out.println("Diese Nummer gibt es nicht, bitte noch einmal.");
        }
    }
}
