# Frontend

Die Nuxt-Anwendung läuft mit `ssr: false` als Single-Page Application (SPA)
im Browser. Pinia verwaltet den Anmeldestatus und die kursbezogenen Demodaten
in `app/stores/`. Keycloak verwaltet weiterhin die Anmeldung und die Tokens.

## Lokal entwickeln

```bash
cd frontend
pnpm install
pnpm dev
```

Die Anwendung ist unter `http://localhost:3000/` erreichbar.

## Anmeldung und Registrierung

Starte [das Backend und Keycloak](../README.md#login-mit-keycloak). Die
Startseite öffnet die Anmeldung und Registrierung direkt in Keycloak. Nach
erfolgreicher Anmeldung öffnet sich die ursprünglich angeforderte Seite
oder das Dashboard. Keycloak verwendet das NoteWise-Theme aus `keycloak/notewise`.
Bei einem bereits importierten Realm wähle in Keycloak unter
**Realm settings → Themes → Login theme** einmalig `notewise` aus, sobald
der neue Theme-Mount aus `backend/compose.yaml` geladen ist.

Für andere Umgebungen können `NUXT_PUBLIC_API_BASE_URL`,
`NUXT_PUBLIC_KEYCLOAK_URL`, `NUXT_PUBLIC_KEYCLOAK_REALM` und
`NUXT_PUBLIC_KEYCLOAK_CLIENT_ID` gesetzt werden. Bei statischem Hosting müssen
die Werte beim Generieren gesetzt sein. Die Frontend-Adresse muss auch in den
Redirect- und CORS-Einstellungen von Keycloak und Spring erlaubt sein.

## Statisch bereitstellen

Im Verzeichnis `frontend` erzeugt `pnpm generate` die Dateien für das Hosting in
`.output/public/`. Lade den Inhalt dieses Verzeichnisses auf den statischen Webserver.
Nuxt verwendet Hash-Routing. Bei einer URL wie `/#/kurse` lädt der Webserver
die Startseite und der Browser öffnet die Route. Dadurch funktionieren direkte
Links und Neuladen auch ohne eigene Rewrite-Regeln auf dem Webserver.
