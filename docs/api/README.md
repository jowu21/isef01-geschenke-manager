# REST-API Geschenke-Manager

*Erstellt durch Backend mit Unterstützung von Claude Code (Anthropic); geprüft und verantwortet durch Backend.*

[`openapi.yaml`](openapi.yaml) (OpenAPI 3.1) ist der Vertrag zwischen Frontend und Backend. Grundlage ist der
[Anforderungskatalog 1.0](../anforderungen/README.md); die Kürzel in den `summary`-Zeilen (E…, R…, ENT…, QZ…) verweisen darauf.

**Ändern** nur per Pull Request mit Zustimmung von Frontend und Backend.

## Ansehen

`openapi.yaml` ist eine Textdatei. Als übersichtliche Seite mit allen Endpunkten (Swagger UI) zeigen sie zwei Wege;
**Weg A** braucht nichts außer einem Browser.

### Weg A: im Browser (ohne Installation)

1. Auf GitHub im Repository `docs/api/openapi.yaml` öffnen.
2. Oben rechts über der Datei auf das Symbol **„Copy raw file“** klicken (zwei überlappende Rechtecke). Der ganze
   Inhalt ist jetzt in der Zwischenablage.
3. <https://editor.swagger.io> öffnen.
4. Im linken Feld mit **Strg+A** alles markieren, löschen und mit **Strg+V** einfügen (Mac: Cmd statt Strg).
5. Rechts erscheint die Ansicht. Auf einen Endpunkt klicken, um Felder und Antworten zu sehen.

Änderungen im Editor gehen nicht ins Repository; der Editor merkt sich den Inhalt nur im eigenen Browser.

### Weg B: in VS Code

1. VS Code öffnen, links auf **Extensions** (Strg+Umschalt+X).
2. Nach **„OpenAPI (Swagger) Editor“** suchen (Herausgeber 42Crunch), **Install**.
3. Den Ordner des Repositorys öffnen, dann `docs/api/openapi.yaml`.
4. Oben rechts im Editor auf das Vorschau-Symbol klicken.

## Regeln für alle Aufrufe

- **Ohne Anmeldung** gehen nur `GET /auth/csrf`, `POST /auth/login` und `GET /public/…` (Teilen-Link).
- **IDs** sind lange Zufallskennungen (UUID), z. B. `3f6c…`.
- **Datum und Zeit:** „Heute“ richtet sich nach dem Datum des Servers (Österreich), nicht nach dem des Browsers.
  Zeitpunkte wie `createdAt` kommen in UTC (Weltzeit). Ein Geburtstag am 29.02. zählt in Jahren ohne Schaltjahr am 28.02.
- **Felder, die nur der Server setzt** (z. B. `id`, `status`, `createdAt`), werden beim Senden ignoriert.
- **Aktionen an einem Geschenk** (Aufgaben, Bild, umwandeln, verschenken, zurückstufen) antworten mit dem ganzen
  Geschenk; damit lässt sich die Anzeige direkt aktualisieren.
- **Gleichzeitiges Ändern:** Speichern zwei Fenster denselben Eintrag, gilt die zuletzt gespeicherte Fassung.
