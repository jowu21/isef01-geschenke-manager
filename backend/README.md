# Backend

*KI-Hinweis: Erstellt durch Backend mit Unterstützung von Claude Code (Anthropic).*

REST-API des Geschenke-Managers nach [`docs/api/openapi.yaml`](../docs/api/openapi.yaml); Regeln für alle Aufrufe in
[`docs/api/README.md`](../docs/api/README.md).

## Backend lokal starten (für das Frontend)

So läuft das Backend mit Datenbank auf dem eigenen Rechner, ohne Java oder Maven zu installieren.

### Voraussetzung

[Docker Desktop](https://www.docker.com/products/docker-desktop/) ist installiert und gestartet.

### Einmalig: Konten anlegen

Im Wurzelordner des Repositorys die Vorlage `.env.example` nach `.env` kopieren:

```powershell
Copy-Item .env.example .env
```

- `Copy-Item`: kopiert eine Datei (macOS/Linux: `cp .env.example .env`).
- `.env`: Diese Datei liest Docker beim Start. Sie enthält zwei Konten für die Anmeldung und bleibt auf dem eigenen
  Rechner; Git übernimmt sie nicht.

Benutzernamen und Passwörter in `.env` können so bleiben oder geändert werden. Ein Passwort braucht mindestens 15
Zeichen, sonst startet das Backend nicht.

### Starten

Im Wurzelordner des Repositorys:

```powershell
docker compose up --build
```

- `docker compose up`: startet die Dienste aus `compose.yaml`, also die Datenbank und das Backend.
- `--build`: baut das Backend vorher aus dem aktuellen Quelltext. Nach einem `git pull` deshalb immer mit `--build`
  starten.

Der erste Start dauert einige Minuten, weil Docker Java und die Bibliotheken herunterlädt; danach geht es schnell.
Das Fenster zeigt die Meldungen des Backends und bleibt offen. Fertig ist es, sobald eine Zeile mit
`Started GeschenkeManagerApplication` erscheint.

### Prüfen

Im Browser <http://localhost:8080/api/v1/auth/csrf> öffnen. Die Seite bleibt leer; in den Entwicklerwerkzeugen
(F12, Reiter „Netzwerk“) steht der Status **204**. Dann läuft das Backend.

Anmelden kann man sich mit den Konten aus `.env`, zum Beispiel `beispiel-anna`. Wie die Anmeldung über die API
abläuft (zuerst `GET /auth/csrf`, dann `POST /auth/login` mit dem Header `X-XSRF-TOKEN`), steht in
[`docs/api/openapi.yaml`](../docs/api/openapi.yaml) unter „Konventionen“.

Ein Konto lässt sich über die API löschen (`DELETE /account`), mit allen Daten. Steht es weiter in `.env`, legt das
Backend es beim nächsten Start leer wieder an: Die Daten bleiben gelöscht, die Anmeldung geht wieder.

### Verbindung vom Frontend

Das Backend ist unter `http://localhost:8080` erreichbar, alle Adressen der API beginnen mit `/api/v1`. Damit
Sitzungs-Cookie und CSRF-Schutz (Cross-Site Request Forgery: Schutz gegen Anfragen fremder Seiten im Namen des Nutzers) funktionieren, müssen die Anfragen aus Sicht des Browsers an dieselbe Adresse gehen
wie die Seite selbst. Der Entwicklungsserver des Frontends sollte Anfragen an `/api/v1` deshalb an
`http://localhost:8080` weiterreichen (Dev-Proxy), statt dass die Seite das Backend direkt aufruft.

### Stoppen

Im Fenster mit den Meldungen **Strg+C** drücken. Die Daten bleiben erhalten und sind beim nächsten Start wieder da.

Alternativ in einem zweiten Fenster:

```powershell
docker compose down
```

- `docker compose down`: stoppt die Dienste und entfernt ihre Container; die Daten bleiben.

### Daten zurücksetzen

```powershell
docker compose down -v
```

- `-v`: löscht zusätzlich die Datenspeicher (Volumes) der Datenbank und der hochgeladenen Bilder. Beim nächsten Start
  ist die Datenbank leer; die Konten aus `.env` werden neu angelegt.

Das ist auch nötig, wenn das Backend nach einem `git pull` mit einer Meldung zu „Flyway“ oder „Migration“ nicht
startet.

### Häufige Fehler

| Meldung | Ursache und Abhilfe |
| --- | --- |
| `Die Datei .env fehlt` oder `… fehlt in .env` | `.env.example` wurde noch nicht nach `.env` kopiert, oder ein Eintrag fehlt. |
| `port is already allocated` oder `address already in use` | Port 8080 (Backend) oder 5433 (Datenbank) ist belegt, meist durch ein zweites laufendes Backend. Das andere Programm beenden, dann neu starten. |
| `Cannot connect to the Docker daemon` oder `docker: command not found` | Docker Desktop läuft nicht oder ist nicht installiert. Docker Desktop starten und warten, bis es „running“ zeigt. |
| Backend beendet sich mit einer Meldung zu `geschenke.accounts` | Ein Wert in `.env` ist ungültig, meist ein Passwort mit weniger als 15 Zeichen. |
| Anmeldung liefert `429` | Zu viele Fehlversuche für diesen Benutzernamen. 15 Minuten warten oder das Backend neu starten. |

## Für die Entwicklung am Backend

Mit Java 25 lässt sich das Backend auch direkt starten; dann läuft nur die Datenbank in Docker.

```powershell
.\mvnw.cmd verify
```

- `mvnw.cmd`: der Maven Wrapper (macOS/Linux: `./mvnw`); er lädt Maven selbst.
- `verify`: übersetzt, führt alle Tests aus (Docker muss laufen) und prüft Formatierung und Code.
- Die Tests, die ein Bild hochladen und umwandeln, brauchen das Programm `vips` (libvips mit libheif). Ohne `vips` am
  eigenen Rechner (unter Windows der Normalfall) werden sie übersprungen, alle anderen laufen. In der CI (Continuous Integration) und im
  Docker-Image ist `vips` installiert; dort laufen alle.

```powershell
.\mvnw.cmd spring-boot:run
```

- `spring-boot:run`: startet die Anwendung aus dem Quelltext. Spring Boot startet dabei die Datenbank aus
  `compose.yaml` selbst; auch dafür muss die Datei `.env` im Wurzelordner vorhanden sein.

Bei diesem Start sind noch keine Konten gesetzt, es kann sich also niemand anmelden: Die Werte aus `.env` gelten nur
für den Container. Konten setzt man vorher als Umgebungsvariablen im selben Fenster, mit Werten wie in
`.env.example`:

```powershell
$env:GESCHENKE_ACCOUNTS_0_USERNAME = "beispiel-anna"
$env:GESCHENKE_ACCOUNTS_0_PASSWORD = "beispiel-passwort-anna"
$env:GESCHENKE_ACCOUNTS_0_DISPLAYNAME = "Beispiel Anna"
$env:GESCHENKE_ACCOUNTS_0_TESTACCOUNT = "true"
```

- `$env:NAME = "Wert"`: setzt eine Umgebungsvariable für dieses PowerShell-Fenster (macOS/Linux:
  `export NAME="Wert"`).
- `GESCHENKE_ACCOUNTS_0_…`: die Einstellung `geschenke.accounts[0].…` der Anwendung; ein zweites Konto heißt
  `…_1_…`.

### Bilder

Ein hochgeladenes Bild (`PUT /gifts/{id}/image`: JPEG, PNG, WebP oder HEIC bis 15 MiB) wandelt das Backend mit `vips`
in WebP um (längste Seite höchstens 1600 Pixel, ohne Metadaten) und legt es als Datei ab:
`<Bildverzeichnis>/<Konto>/<Kennung des Bildes>.webp`. In der Datenbank steht nur die Kennung.

- Das Bildverzeichnis ist die Einstellung `geschenke.images.dir`: beim Start aus dem Quelltext der Ordner
  `backend/bilder` (Git übernimmt ihn nicht), im Container `/app/bilder` mit einem Docker-Volume.
- Mit `spring-boot:run` unter Windows lässt sich kein Bild hochladen, weil `vips` fehlt (Antwort 500). Dafür das
  Backend mit `docker compose up --build` starten.
- Höchstens zwei Bilder werden gleichzeitig umgewandelt, weitere Uploads warten bis zu 30 Sekunden auf einen Platz.
  Während einer Umwandlung liegt im Bildverzeichnis (Ordner `tmp`) für Sekunden eine unkomprimierte Zwischendatei:
  bei einem Foto mit 12 Megapixeln 36 MB, im äußersten Fall etwa 400 MB.
- Die Umwandlung steht in
  [`ImageConverter.java`](src/main/java/geschenkemanager/image/ImageConverter.java), die Ablage und das Löschen der
  Dateien in [`ImageStore.java`](src/main/java/geschenkemanager/image/ImageStore.java).

### Vorschläge: Katalog und Punkte

Die Vorschläge (`GET /persons/{id}/suggestions`) entstehen nach festen Regeln, ohne KI. Zwei Dateien bestimmen das
Ergebnis:

- [`SuggestionCatalog.java`](src/main/java/geschenkemanager/suggestion/SuggestionCatalog.java): die Themen mit ihren
  Stichwörtern und Ideen. Neue Ideen oder Stichwörter kommen hier dazu; die Regeln dafür stehen im Kopf der Datei.
- [`SuggestionScores.java`](src/main/java/geschenkemanager/suggestion/SuggestionScores.java): die Punktetabelle, also
  wie stark ein vergangenes Geschenk je Reaktion, eine Geschenkidee und ein Interessen-Tag der Person zählen. **Das
  ist die eine Stelle, an der die Gewichtung angepasst wird.**
