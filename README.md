# Geschenke-Manager

*KI-Hinweis: Erstellt durch Backend mit Unterstützung von Claude Code (Anthropic).*

Webanwendung zum Planen von Geschenken: Personen mit Geburtstagen und Anlässen verwalten, Geschenkideen sammeln, vom
Einfall über die Besorgung bis zur Übergabe verfolgen, an anstehende Anlässe erinnert werden und Ideen als Liste mit
anderen teilen. Gruppenprojekt im Modul „Projekt: Software Engineering“ (ISEF01) der IU Internationale Hochschule,
Team aus drei Rollen: Projektleitung, Frontend, Backend.

Stand: Meilenstein 4, Dezember 2026.

## Anwendung

**<https://geschenke-manager.2-31-31-144.sslip.io>**

Anmeldung nur mit vorbereiteten Testkonten, eine Registrierung gibt es nicht. Die Zugangsdaten stehen nicht im
Repository, der Tutor erhält sie über Redmine. Ohne Anmeldung erreichbar: geteilte Listen (`/geteilt/…`),
[Impressum](https://geschenke-manager.2-31-31-144.sslip.io/impressum),
[Datenschutz](https://geschenke-manager.2-31-31-144.sslip.io/datenschutz) und
[Cookies](https://geschenke-manager.2-31-31-144.sslip.io/cookies).

## Aufbau

| Teil | Technik | Ordner |
|---|---|---|
| Frontend | Vue 3, Vite, Single-Page-Anwendung | [`frontend/`](frontend/) |
| Backend | Java, Spring Boot, REST-API unter `/api/v1` | [`backend/`](backend/README.md) |
| Datenbank | PostgreSQL 18, Migrationen mit Flyway | [`backend/src/main/resources/db/migration`](backend/src/main/resources/db/migration) |
| Betrieb | Docker Compose mit Caddy (HTTPS) auf einem Server, Auslieferung bei jedem Merge auf `main` | [`deploy/`](deploy/README.md), [`.github/workflows/`](.github/workflows) |

## Dokumentation

| Dokument | Inhalt |
|---|---|
| [Benutzerhandbuch](docs/benutzerhandbuch/README.md) | Bedienung aller Funktionen mit Screenshots |
| [Anforderungen](docs/anforderungen/README.md) | Anforderungskatalog, Qualitätsziele, Entwurfsentscheidungen, Begriffe |
| [API](docs/api/README.md) | Vertrag der Schnittstelle ([`openapi.yaml`](docs/api/openapi.yaml)) |
| [Technik Backend](docs/technik/backend.md), [Technik Frontend](docs/technik/frontend.md) | Architektur, Komponenten, Schnittstellen, Datenbank |
| [Fachlich](docs/fachlich/README.md) | Abläufe, fachliche Konzepte, Geschäftsregeln |
| [Betrieb](docs/betrieb/README.md) | Installation, Konfiguration, Admin-Account, Sicherung |
| [Testabschlussbericht](docs/test/README.md) | Nachweise aller Qualitätsziele, automatisierte Testfälle und Testzuordnung, manuelle Systemtests, Testprotokolle |

## Schnellstart lokal

Voraussetzung: [Docker Desktop](https://www.docker.com/products/docker-desktop/) läuft; für das Frontend zusätzlich
Node.js.

Backend mit Datenbank (Einzelheiten im [README des Backends](backend/README.md)):

```powershell
Copy-Item .env.example .env      # Beispielkonten für die Anmeldung
docker compose up --build        # fertig bei "Started GeschenkeManagerApplication", Probe: http://localhost:8080/api/v1/auth/csrf → 204
```

Frontend im Entwicklungsmodus:

```powershell
cd frontend
npm ci
npm run dev                      # Adresse steht in der Ausgabe, z. B. http://localhost:5173
```

Der Entwicklungsserver reicht `/api` an die Adresse weiter, die in
[`frontend/vite.config.js`](frontend/vite.config.js) steht (derzeit der Server). Für das lokale Backend dort
`http://localhost:8080` eintragen.

## Arbeitsweise

Änderungen kommen über Pull Requests auf `main`; gemergt wird nur mit grüner CI (Continuous Integration: Tests,
statische Analyse, Suche nach Geheimnissen). Vor der Auslieferung prüft Trivy die Images auf bekannte
Sicherheitslücken. Die Commits nennen eingesetzte KI-Werkzeuge im Trailer `Co-Authored-By`, die Dokumente in einer
Zeile „KI-Hinweis“.
