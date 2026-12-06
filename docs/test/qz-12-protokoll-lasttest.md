# Protokoll QZ-12: Antwortzeit unter Last

*KI-Hinweis: Erstellt durch Backend mit Unterstützung von Claude Code (Anthropic).*

Zielwert (QZ-12): 95 % der typischen Aktionen vom Klick bis zur Anzeige < 1 s, Fehlerquote < 1 %, bei 10 virtuellen
Nutzern ohne Wartezeit, 100 Personen und 1 000 Geschenken. Messung mit k6 nach dem Funktionsstopp, Last über die API,
von außerhalb des Servers.

## Vorgehen

- Werkzeug: k6 2.4.0 unter Windows 11, Anschluss mit 117 Mbit/s Download und 82 Mbit/s Upload, Server am Standort
  Falkenstein. Stand am Server: main `b2c99ab`.
- Testdaten: Ein Testkonto bekam per Skript über die API 100 Personen („LT Person 001“ bis „LT Person 100“) mit je 10
  Geschenkideen, also 1 000 Einträge, zusätzlich zu seinen bisherigen Daten. Die Personen haben keine Anlässe, es
  entstehen keine Benachrichtigungen. Nach der Messung wurden alle Lasttest-Personen samt Einträgen wieder gelöscht.
- Last: 10 virtuelle Nutzer ohne Wartezeit über 3 Minuten. Jeder meldet sich einmal an (eigene Sitzung, alle mit
  demselben Konto) und ruft dann im Kreis die Daten der Hauptseiten ab, wie das Frontend beim Öffnen einer Seite:
  `GET /persons`, `/gifts`, `/gift-list`, `/occasions`, `/notifications`, `/notifications/unread-count`.
- Messung im Browser: Während der Last wurde in Google Chrome mit demselben Konto elfmal jede Hauptseite angeklickt.
  Gemessen wurde die Zeit vom Klick bis zur ersten gezeichneten Anzeige nach dem Ende der API-Anfragen (Resource
  Timing API und `requestAnimationFrame`).
- Die Skripte liegen nicht im Repository.

Abweichungen von der Wirklichkeit: Alle 10 Nutzer lesen dieselben Daten. Die Datenbank hat diese Zeilen eher im
Speicher, und es gibt keine Konflikte durch gleichzeitiges Ändern, weil die Last nur liest. Ein erster Lauf war wegen
eines Fehlers im Skript ungültig (die Sitzung ging nach jeder Runde verloren, 401) und wurde wiederholt.

## Ergebnis

Durchgeführt am: 06.12.2026, ca. 15:30 Uhr (vor der Auslieferung von `8bb4f39` um 15:45 Uhr)

Last über die API (k6, 10 Nutzer, 3 Minuten, 3 546 Runden, 21 296 Anfragen (davon 20 für die Anmeldung der 10 Nutzer), rund 118 Anfragen je Sekunde):

| Aktion | Anfragen | Median | 95. Perzentil | Maximum | Fehlerquote | Ziel erreicht |
| --- | --- | --- | --- | --- | --- | --- |
| Personen | 3 546 | 33 ms | 51 ms | 356 ms | 0 % | ja |
| Geschenke | 3 546 | 155 ms | 236 ms | 525 ms | 0 % | ja |
| Gesamtliste | 3 546 | 165 ms | 250 ms | 468 ms | 0 % | ja |
| Anlässe | 3 546 | 31 ms | 48 ms | 104 ms | 0 % | ja |
| Benachrichtigungen | 3 546 | 49 ms | 76 ms | 324 ms | 0 % | ja |
| Ungelesene Meldungen | 3 546 | 47 ms | 76 ms | 328 ms | 0 % | ja |
| alle | 21 296 | 49 ms | 208 ms | 1,27 s | 0 % | ja |

Im Browser unter dieser Last, vom Klick bis zur Anzeige (je 11 Messungen):

| Seite | Median | Maximum |
| --- | --- | --- |
| Personen | 0,21 s | 0,79 s |
| Geschenkideen | 0,09 s | 0,30 s |
| Geschenke | 0,10 s | 0,28 s |
| Anlässe | 0,07 s | 0,09 s |
| Gesamtliste | 0,25 s | 0,71 s |
| alle 55 Messungen | 0,11 s (95. Perzentil 0,64 s) | 0,79 s, keine über 1 s |

Bewertung: QZ-12 ist erfüllt. 95 % der Aktionen liegen deutlich unter 1 s, sowohl in der API (höchstens 250 ms je
Aktion) als auch im Browser (95. Perzentil 0,64 s). Die Fehlerquote ist 0 %. Am langsamsten sind Geschenke und
Gesamtliste, weil sie alle 1 000 Einträge liefern.
