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
5. Gegenproben: eine Datei über 15 MiB (die Grenze „15 MB“ rechnet das Backend als 15 × 1 024 × 1 024 Byte; erwartet 413 `FILE_TOO_LARGE`) und eine Datei, die kein Bild ist, z. B. eine
   umbenannte Textdatei (erwartet 415).

Testdateien: Bilder aus Zufallsrauschen ohne Personen und ohne Metadaten, knapp unter 15 MiB, damit die Kompression
die Größe nicht verringert. Für HEIC ein echtes Foto eines iPhones ohne Personen. Die Dateien liegen nicht im
Repository.

## Ergebnis

Durchgeführt am: 06.12.2026, ca. 15:00 Uhr von: Rolle Backend (mit Claude in Chrome), Browser: Google Chrome unter
Windows 11, Upload-Geschwindigkeit: 82,0 Mbit/s (Download 117,2 Mbit/s, Latenz 17 ms, Speedtest im Browser). Stand am
Server: main `b2c99ab`.

Abweichung im Vorgehen: Die Rauschbilder wurden im Browser erzeugt (Canvas, Zufallsrauschen, ohne Metadaten) und über
das Formular „Geschenkidee bearbeiten“ hochgeladen, weil das Werkzeug keine lokalen Dateien über 10 MB übergeben kann.
Die Dauer stammt aus der Resource Timing API des Browsers (`PerformanceResourceTiming.duration` der Anfrage
`PUT /api/v1/gifts/{id}/image`: Senden, Umwandlung, Antwort).

| Format | Datei | Größe | Pixel | Dauer der Anfrage | Status | Bild angezeigt | < 10 s |
| --- | --- | --- | --- | --- | --- | --- | --- |
| JPEG | Rauschen, Qualität 100 | 13,97 MiB | 2240 × 2240 | 2,03 s | 200 | ja, WebP 1600 × 1600 | ja |
| PNG | Rauschen | 13,92 MiB | 2060 × 2060 | 1,98 s | 200 | ja | ja |
| WebP | Rauschen, Qualität 100 | 14,36 MiB | 2240 × 2240 | 2,05 s | 200 | ja, WebP 1600 × 1600 | ja |
| iPhone-Foto | Foto ohne Personen, am iPhone in der Anwendung hochgeladen | HEIF (High Efficiency Image File Format), 2,6 MB (Angabe der Fotos-App) | 4032 × 3024 (12 MP) | Bruchteil einer Sekunde, nicht wahrnehmbar (beobachtet, nicht gemessen) | 200 (Eintrag mit Bild gespeichert) | ja, WebP 1600 × 1200, 35 KB, ohne EXIF/XMP/ICC | ja |
| Gegenprobe zu groß | 16 MiB Zufallsdaten als `.jpg` | 16,00 MiB | – | 0,08 s | 413 `FILE_TOO_LARGE` | – | – |
| Gegenprobe kein Bild | Textdatei als `.jpg` | 55 Byte | – | 0,04 s | 415 | – | – |

Zur Gegenprobe „zu groß“: Das Frontend prüft die Größe schon vor dem Senden und meldet „Das Bild darf maximal 15 MB
groß sein.“, ohne Anfrage an den Server. Die 413 stammt aus einer direkten Anfrage an den Endpunkt mit gültiger
Sitzung und CSRF-Token (Cross-Site Request Forgery: Schutz gegen gefälschte Anfragen).

Zum iPhone-Foto: Aus einem HEIF-Foto (2,6 MB, 4032 × 3024 Pixel) wurden 35 KB mit 1600 × 1200 Pixeln, das Seitenverhältnis blieb erhalten. Ob Safari das Foto als HEIC sendet oder beim Hochladen in JPEG umwandelt, ist von außen nicht
sichtbar. Die Umwandlung von HEIC prüft `HeicConversionTest` automatisiert.

Bewertung: Der Zielwert „15 MB in < 10 s“ ist für JPEG, PNG und WebP erfüllt (rund 2 s bei knapp 14 MiB). Rechnerisch
dauert allein das Senden von 15 MB bei 20 Mbit/s etwa 6 s; mit der hier gemessenen Umwandlung bliebe die Anfrage auch
dann unter 10 s. Für HEIC liegt nur die Beobachtung mit einem Foto von 2,6 MB vor, eine Messung mit knapp 15 MB fehlt; die Umwandlung prüft `HeicConversionTest`. Zu große Dateien und Dateien, die kein Bild sind, werden wie vorgesehen abgewiesen.
