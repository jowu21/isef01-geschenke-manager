# Protokoll QZ-13: Bild-Upload je Format am Server

*KI-Hinweis: Erstellt durch Backend mit Unterstützung von Claude Code (Anthropic).*

Zielwert (QZ-13): 15 MB in < 10 s bei ≥ 20 Mbit/s Upload, je Format JPEG (Joint Photographic Experts Group), PNG
(Portable Network Graphics), HEIC (High Efficiency Image Container) und WebP. Die Umwandlung prüfen die
automatisierten Tests (`GiftImageTest`, `HeicConversionTest`), hier geht es um Zeit und Verhalten am echten Server.

## Vorgehen

1. Upload-Geschwindigkeit des Anschlusses messen und notieren.
2. Mit einem Testkonto in der Anwendung anmelden, eine Geschenkidee öffnen.
3. Entwicklerwerkzeuge des Browsers, Reiter „Netzwerk“, Cache deaktivieren.
4. Je Datei das Bild hochladen. Gemessen wird die Dauer der Anfrage `PUT /api/v1/gifts/{id}/image` (Senden,
   Umwandlung, Antwort). Danach prüfen, ob das Bild angezeigt wird.
5. Gegenproben: eine Datei über 15 MiB (erwartet 413 `FILE_TOO_LARGE`) und eine Datei, die kein Bild ist, z. B. eine
   umbenannte Textdatei (erwartet 415).

Testdateien: Bilder aus Zufallsrauschen ohne Personen und ohne Metadaten, knapp unter 15 MiB, damit die Kompression
die Größe nicht verringert. Für HEIC ein echtes Foto eines iPhones ohne Personen. Die Dateien liegen nicht im
Repository.

## Ergebnis

Durchgeführt am: {offen} von: Rolle Backend, Browser: {offen}, Upload-Geschwindigkeit: {offen} Mbit/s

| Format | Datei | Größe | Pixel | Dauer der Anfrage | Status | Bild angezeigt | < 10 s |
| --- | --- | --- | --- | --- | --- | --- | --- |
| JPEG | Rauschen | 13,7 MiB | 3500 × 3500 | | | | |
| PNG | Rauschen | 14,3 MiB | 2236 × 2236 | | | | |
| WebP | Rauschen | 14,5 MiB | 3700 × 3700 | | | | |
| HEIC | iPhone-Foto | | | | | | |
| Gegenprobe zu groß | über 15 MiB | | | | erwartet 413 | – | – |
| Gegenprobe kein Bild | Textdatei | | | | erwartet 415 | – | – |

Bewertung: {offen}
