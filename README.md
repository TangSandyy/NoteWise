# NoteWise

Web-Service, der aus hochgeladenen Vorlesungsunterlagen (PDF) automatisch Lernhilfen erstellt: Karteikarten, Zusammenfassungen und einen Chat zu den eigenen Dokumenten.

Praktikum Service Engineering (259.017), WS 2026/27, JKU 
Team: Elisabeth Heumel, Firdes Kiraci, Selina Kopf, Sandy Tang

## Funktionen

| Funktion | Stand |
|---|---|
| Login und Registrierung über Keycloak | fertig |
| Kurse anlegen, bearbeiten, löschen (mit LVA-Nummer und Semester) | fertig |
| PDF-Upload pro Kurs mit automatischer Text-Extraktion | fertig |
| Karteikarten mit KI erstellen und lernen | fertig |
| Lernfortschritt pro Karte (richtig / falsch / offen) und Reset | fertig |
| Chat zu den Dokumenten eines Kurses (RAG) | in Arbeit |
| Zusammenfassungen | offen |

## Technik

| Bereich | Technologie |
|---|---|
| Backend | Spring Boot 4 (Java 17, Maven), Spring AI 2.0 |
| Datenbank | PostgreSQL mit pgvector (Docker) |
| Login | Keycloak 26 (Docker), OAuth2 / OpenID Connect |
| KI | OpenAI (`gpt-4o-mini`), Apache Tika für die Text-Extraktion |
| Frontend | Nuxt (TypeScript, Nuxt UI, Pinia) |
| API-Doku | Swagger / OpenAPI |

## Projektstruktur

```
NoteWise/
├── backend/    Spring Boot: REST-API, Datenbank, KI-Anbindung, Keycloak-Konfiguration
├── frontend/   Nuxt-Frontend (eigene README unter frontend/README.md)
└── docs/       Datenmodell (datenmodell.puml / .png), Systemarchitektur (architektur.drawio / .png)
```

Aufbau des Backends (`backend/src/main/java/jku/at/`):

| Package | Aufgabe |
|---|---|
| `controller` | REST-Endpoints, nehmen Anfragen an und geben JSON zurück |
| `service` | Logik: Besitzprüfung, Upload, Karteikarten, Lernfortschritt, KI-Aufrufe |
| `repository` | Datenbankzugriff mit Spring Data JPA |
| `entity` | Tabellen als Java-Klassen (User, Course, StudyDocument, Summary, Flashcard) |
| `dto` | Daten, die zwischen Frontend und Backend ausgetauscht werden |
| `config` | Security (Keycloak), CORS, Swagger, Testdaten |
| `event` | Event nach dem Upload, startet das Indexieren für den Chat |

## Schnellstart

1. Docker Desktop starten
2. Backend starten (siehe unten), dabei starten PostgreSQL und Keycloak automatisch mit
3. Frontend starten (siehe unten), dann http://localhost:3000 öffnen
4. Mit einem Test-User einloggen, z. B. `sandy` / `test`

## Backend starten

**Voraussetzungen**
- Java 17 oder neuer
- Docker Desktop installiert und gestartet

**Starten**

```bash
cd backend
./mvnw spring-boot:run
```

Die PostgreSQL-Datenbank startet dabei automatisch über Docker Compose (Container `notewise-db`) und läuft nach dem Stoppen der App weiter. Beim ersten Start werden Testdaten angelegt (Kurse, Dokumente, Karteikarten für jedes Teammitglied).

**In IntelliJ**
1. Den Ordner `NoteWise` öffnen und `backend/pom.xml` als Maven-Projekt laden („Load Maven Project“).
2. `NoteWiseApplication` starten. Falls der Fehler „No Docker Compose file found“ kommt: Run → Edit Configurations → **Working directory** auf den Ordner `backend` setzen.

**OpenAI-API-Key**

`backend/.env.example` nach `backend/.env` kopieren und den Key eintragen:

```
OPENAI_API_KEY=sk-...
```

Die `.env` wird nicht gepusht. Ohne Key startet die App trotzdem, aber alles mit KI funktioniert nicht (Karteikarten erstellen, Chat, Indexieren nach dem Upload). Nach einer Änderung an der `.env` die App neu starten.

## Frontend starten

**Voraussetzungen**
- Node.js 22 (ab 22.22.3), 24 (ab 24.15.0) oder 26 und neuer
- pnpm 12.21.0
- Backend und Keycloak laufen (siehe oben), sonst funktionieren Login und Daten nicht

**Starten**

```bash
cd frontend
pnpm install
pnpm dev
```

Das Frontend läuft dann auf **http://localhost:3000**. Beim ersten Mal reicht `pnpm install`, danach genügt `pnpm dev`.

**Prüfen** (Unit-Tests, Linting, Typen):

```bash
cd frontend
pnpm test
pnpm lint
pnpm typecheck
```

Standardmäßig spricht das Frontend mit dem Backend auf `http://localhost:8080` und mit Keycloak auf `http://localhost:8180`. Mehr Details (andere Adressen per `.env`, End-to-End-Tests mit Playwright) stehen in `frontend/README.md`.

## Login mit Keycloak

Keycloak läuft als eigener Container (`notewise-keycloak`) auf **http://localhost:8180** und wird über `backend/compose.yaml` gestartet. Realm, Client, Test-User und das NoteWise-Login-Design werden beim ersten Start aus `backend/keycloak/notewise-realm.json` importiert.

| | Wert |
|---|---|
| Realm | `notewise` |
| Client (Frontend und Swagger) | `notewise-frontend` |
| Admin-Oberfläche | http://localhost:8180, Login `admin` / `admin` |
| Test-User | `sandy`, `firdes`, `selina`, `elisabeth`, Passwort jeweils `test` |

Ein Login gilt 5 Minuten. Danach kommt 401 („Jwt expired“). Das Frontend holt sich automatisch einen neuen Token, in Swagger muss man sich abmelden und neu anmelden.

**Keycloak starten** (falls die Datenbank schon läuft, startet Spring Keycloak nicht automatisch mit):

```bash
cd backend
docker compose up -d
```

**Beim ersten Start einmalig** (sonst kommt beim Admin-Login „HTTPS required“), ca. 30 Sekunden nach dem Start:

```bash
docker exec notewise-keycloak /opt/keycloak/bin/kcadm.sh config credentials --server http://localhost:8080 --realm master --user admin --password admin
docker exec notewise-keycloak /opt/keycloak/bin/kcadm.sh update realms/master -s sslRequired=NONE
```

**Keycloak zurücksetzen** (z. B. wenn sich die Realm-Datei oder das Login-Design geändert hat):

```bash
docker compose up -d --force-recreate keycloak
```

Danach die zwei Befehle von oben nochmal ausführen.

## API-Übersicht

Alle Endpoints unter `/api` brauchen einen gültigen Keycloak-Token (`Authorization: Bearer <Token>`). Man sieht und ändert immer nur die eigenen Daten, fremde Kurse, Dokumente oder Karten geben 404.

**User**

| Methode | Endpoint | Beschreibung |
|---|---|---|
| GET | `/api/users/me` | eingeloggter User |

**Kurse**

| Methode | Endpoint | Beschreibung |
|---|---|---|
| GET | `/api/courses` | eigene Kurse |
| GET | `/api/courses/{courseId}` | ein Kurs |
| POST | `/api/courses` | Kurs anlegen: `{ "name", "courseNumber", "semester" }` (nur `name` ist Pflicht) |
| PUT | `/api/courses/{courseId}` | Kurs bearbeiten |
| DELETE | `/api/courses/{courseId}` | Kurs mit allen Dokumenten, Karteikarten, PDFs und Chunks löschen |

**Dokumente**

| Methode | Endpoint | Beschreibung |
|---|---|---|
| POST | `/api/courses/{courseId}/documents` | PDF hochladen (multipart, Feld `file`) |
| GET | `/api/courses/{courseId}/documents` | Dokumente des Kurses |
| GET | `/api/courses/{courseId}/documents/{documentId}` | ein Dokument |
| DELETE | `/api/courses/{courseId}/documents/{documentId}` | Dokument mit Karteikarten, PDF-Datei und Chunks löschen |

**Karteikarten** (unter `/api/courses/{courseId}/documents/{documentId}/flashcards`)

| Methode | Endpoint | Beschreibung |
|---|---|---|
| POST | `…/flashcards` | Karteikarten mit der KI erstellen (dauert ein paar Sekunden) |
| GET | `…/flashcards` | Karteikarten des Dokuments, jeweils mit `status` |
| DELETE | `…/flashcards` | ganzen Stapel löschen |
| PATCH | `…/flashcards/{flashcardId}` | Lernstand setzen: `{ "status": "CORRECT" }` (`CORRECT`, `WRONG` oder `NOT_ANSWERED`) |
| GET | `…/flashcards/progress` | Fortschritt: `{ total, correct, wrong, notAnswered }` |
| POST | `…/flashcards/reset` | alle Karten wieder auf `NOT_ANSWERED` |

**Fehlercodes**

Fehler kommen immer im gleichen JSON-Format zurück (Problem Details, Feld `detail` mit der Meldung).

| Status | Bedeutung |
|---|---|
| 400 | ungültige Eingabe, z. B. keine PDF-Datei oder ungültiger Status |
| 401 | nicht eingeloggt oder Login abgelaufen |
| 404 | nicht gefunden oder gehört einem anderen User |
| 409 | Karteikarten gibt es schon oder werden gerade erstellt |
| 413 | Datei größer als 20 MB |
| 422 | PDF hat keinen lesbaren Text (z. B. Scan) oder ist beschädigt |
| 503 | KI (OpenAI) gerade nicht erreichbar |

## Upload und Daten

- Erlaubt sind nur echte PDFs (geprüft über den Dateiinhalt) bis **20 MB**.
- Die PDFs liegen in `backend/uploads/{userId}/{courseId}/` mit zufälligem Dateinamen. In der Datenbank stehen nur Dateiname und Pfad. Der Ordner wird nicht gepusht.
- Beim Upload wird der Text mit Apache Tika ausgelesen und in `study_document.content` gespeichert. Daraus entstehen später Karteikarten und Chat-Antworten.
- Nach dem Speichern wird der Text in Abschnitte (Chunks) geteilt und für den Chat in der Tabelle `vector_store` (pgvector) abgelegt.
- Das Datenmodell ist in `docs/datenmodell.png` (Quelle: `docs/datenmodell.puml`).

**Datenbank zurücksetzen** (z. B. damit die Testdaten neu angelegt werden):

```bash
docker exec notewise-db psql -U notewise -d notewise -c "DROP TABLE flashcard, summary, study_document, course, users CASCADE;"
```

Danach das Backend neu starten.

## API testen

- Swagger UI: http://localhost:8080/swagger-ui.html
- OpenAPI-Definition (JSON): http://localhost:8080/v3/api-docs
- Health-Check: http://localhost:8080/actuator/health

In Swagger oben rechts auf **Authorize** klicken, dann **Authorize** und mit einem Test-User anmelden (z. B. `sandy` / `test`). Nach einem Neuladen der Seite oder nach 5 Minuten muss man sich erneut anmelden.

## Arbeitsweise mit Git

- `main` enthält nur fertige, getestete Stände
- Für jede Aufgabe gibt es ein Issue. Der Branch wird von `main` erstellt und trägt die Issue-Nummer, z. B. `feature/32-karteikarten-backend`
- Commit-Nachrichten enden mit der Issue-Nummer, z. B. `add flashcard endpoints #32`
- Zusammenführen über Pull Request in `main` mit `Closes #<Issue>`, nach einem Review aus dem Team
- Nach dem Merge wird der Branch gelöscht
