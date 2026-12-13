# Frontend

Das Frontend verwendet Nuxt als Framework und nutzt dabei `Client-Side Rendering`. 

## Frontend starten

**Voraussetzungen**

- Node.js 22 ab 22.22.3, Node.js 24 ab 24.15.0 oder Node.js 26 und neuer
- pnpm 12.21.0

**Starten**

```bash
cd frontend
pnpm install
pnpm dev
```

Die Anwendung ist unter [http://localhost:3000/](http://localhost:3000/) erreichbar.

## Konfiguration

Für andere Umgebungen können

- `NUXT_PUBLIC_API_BASE_URL`,
- `NUXT_PUBLIC_KEYCLOAK_URL`,
- `NUXT_PUBLIC_KEYCLOAK_REALM` und
- `NUXT_PUBLIC_KEYCLOAK_CLIENT_ID` 

über ein `env`-Datei überschrieben werden. 

Für weitere Infos, siehe [Offizielle Nuxt Dokumentation](https://nuxt.com/docs/4.x/guide/going-further/runtime-config#example)

Da die Seite statisch generiert wird, müssen die Werte gesetzt sein.

## Frontend prüfen

**Voraussetzungen**

- Die Frontend-Abhängigkeiten sind mit `pnpm install` installiert.

**Ausführen**

```bash
cd frontend
pnpm test
pnpm lint
pnpm typecheck
```

Die Unit-Tests verwenden simulierte Antworten von Keycloak und der API.

## End-to-End-Tests

Die End-to-End-Tests in `e2e/` prüfen Abläufe im Browser mit dem lokalen Backend.

**Voraussetzungen**

- Das lokale Backend läuft mit PostgreSQL und Keycloak.
- Für Testfälle mit KI-Funktionen ist im Backend ein Embedding-Dienst konfiguriert.
- Die Frontend-Abhängigkeiten sind mit `pnpm install` installiert.

**Chromium installieren**

```bash
cd frontend
pnpm exec playwright install chromium
```

**Playwright-Tests ausführen**

```bash
pnpm test:e2e
```

Playwright startet den lokalen Dev-Server oder verwendet den bereits laufenden Server auf `http://localhost:3000`.

### Playwright-MCP-Tests ausführen

Für die MCP-Tests gelten dieselben Voraussetzungen und die Chromium-Installation aus dem vorherigen Abschnitt.

**Frontend starten**

```bash
cd frontend
pnpm dev
```

**Tests in einem zweiten Terminal ausführen**

```bash
cd frontend
pnpm test:e2e:mcp
```

Das Skript startet den Playwright-MCP-Server und führt die dafür eingebundenen End-to-End-Tests aus.
