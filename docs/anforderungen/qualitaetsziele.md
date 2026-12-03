# Teil B: Qualitätsziele

*Erstellt durch Backend mit Unterstützung von Claude Code (Anthropic); geprüft und verantwortet durch Backend.*

Messbare Ziele nach ISO/IEC 25010 mit Bezug auf die Anforderungen; Grundlage für die Qualitätsplanung in MS 3. „Zuständig“ = Rolle, die den Nachweis führt

| ID | Merkmal | Ziel | Messung / Nachweis | Zielwert | Bezug | Zuständig |
| --- | --- | --- | --- | --- | --- | --- |
| QZ-01 | Funktionale Eignung | Alle MUST-Anforderungen sind umgesetzt und nachgewiesen. | Akzeptanztest je MUST-Anforderung (Zuordnung ID → Test) | 100 % der MUST-IDs vor MS 4 | alle MUST | Projektleitung |
| QZ-02 | Benutzbarkeit | Geschenkideen lassen sich schnell erfassen. | Klicks/Zeit bis zur gespeicherten Geschenkidee | ≤ 3 Klicks, ≤ 30 s | E8.1 | Projektleitung |
| QZ-03 | Benutzbarkeit | Ohne Anleitung verständlich. | Usability-Test mit 3–5 Personen außerhalb des Teams | ≥ 80 % der Aufgaben ohne Hilfe | R.1 | Projektleitung |
| QZ-04 | Benutzbarkeit | Barrierearm bedienbar. | Lighthouse-Accessibility, Tastaturbedienung | Lighthouse ≥ 90; Formulare per Tastatur | R.1 | Projektleitung |
| QZ-05 | Kompatibilität | Gängige Browser, auch mobil. | manueller Test der Hauptabläufe | aktuelle Chrome, Firefox, Edge, Safari; ab 360 px ohne waagrechtes Scrollen | R.1, R.9 | Projektleitung |
| QZ-06 | Zuverlässigkeit | Keine Datenverluste, konsistente Daten. | Transaktionen, Constraints, Validierung; Wiederherstellungstest; automatisierte Tests der Invarianten I1–I3 (kein Anlass ohne Datum, kein Datum ohne Anlass bei geplanten Einträgen, Geschenk immer mit Anlass) | tägliches Backup, einmal wiederhergestellt; 0 verwaiste Datensätze; Invarianten: 0 Verstöße, Tests im CI | R.5, E1.2, ENT-01 | Backend |
| QZ-07 | Zuverlässigkeit | Für den Tutor erreichbar. | Aufruf von außen mit Testkonto vor jeder Abgabe | erreichbar von MS 4 bis zur Bewertung des Projektberichts (MS 6) | R.2 | Frontend |
| QZ-08 | Sicherheit | Jedes Konto sieht nur seine Daten. | automatisierte Tests je API-Endpunkt mit fremdem Konto | 0 Zugriffe auf fremde Daten; Tests im CI | R.4 | Backend |
| QZ-09 | Sicherheit | Zugangsdaten und Sitzungen geschützt. | Passwortregeln, Passwort-Hashing, Begrenzung der Anmeldeversuche, HTTPS, CSRF-Schutz, OWASP Top 10 | Passwörter ≥ 15 Zeichen, keine Komplexitätsregeln; gesalzener Hash (Argon2id); nur HTTPS; Seiten ohne Anmeldung (Teilen-Links, Rechtsseiten) geprüft; Checkliste abgearbeitet | R.4, R.5, ENT-08 | Backend |
| QZ-10 | Datenschutz | Teilen-Links zeigen nur die gewählten Einträge (Titel, Link, Bild, Anlass) und sind nicht erratbar. | Review der öffentlichen Ansicht; Token | Token ≥ 128 Bit | E10.2 | Backend |
| QZ-11 | Datenschutz | Datensparsam und rechtskonform. | Felder gegen Zweck prüfen; Rechtsseiten online; Kontolöschung testen | kein Feld ohne Zweck; Seiten vor MS 4 online; nach Löschung 0 Datensätze und 0 Links des Kontos | R.5, R.6, R.7 | Backend |
| QZ-12 | Leistung | Zügige Reaktion. | Gesamttest mit k6 nach dem Funktionsstopp: Last über die API, Messung im Browser, von außerhalb des Servers | 95 % der typischen Aktionen vom Klick bis zur Anzeige < 1 s, Fehlerquote < 1 %; bei 10 virtuellen Nutzern ohne Wartezeit, 100 Personen und 1 000 Geschenken | E5.1, E11.1, E12.1 | Backend |
| QZ-13 | Leistung | Bild-Upload zuverlässig. | Upload und Umwandlung großer Bilder je Format (JPEG, PNG, HEIC, WebP) | 15 MB in < 10 s bei ≥ 20 Mbit/s Upload | E8.2, ENT-06 | Backend |
| QZ-14 | Wartbarkeit | Testbar und änderbar. | Testabdeckung, statische Analyse, Code-Review | Fachlogik ≥ 60 % abgedeckt; keine kritischen Befunde; Merge nur mit grüner CI, Review bei Änderungen an der API | alle | Backend |
| QZ-15 | Wartbarkeit | Build und Auslieferung reproduzierbar. | CI-Pipeline, dokumentiertes Deployment | jeder Push baut und testet; Neuaufsetzen nach Anleitung | R.2, ENT-07 | Backend |
| QZ-16 | Funktionale Eignung | Liefergegenstände vollständig und geprüft. | Review jedes Dokuments vor Abgabe (Checkliste) | 100 % der Liefergegenstände vor Abgabe reviewt, Checkliste abgehakt | R.11 | Backend |
| QZ-17 | Zuverlässigkeit | Benachrichtigungen erscheinen zum richtigen Termin. | automatisierte Tests für Termine, Zeitzone und Scheduler (Geburtstag, Weihnachten wöchentlich) | Tests für Monats-/Jahreswechsel, 29.02. (in Jahren ohne Schaltjahr am 28.02.), Zeitzone Europe/Vienna und ab 1.12.; alle grün im CI | E6.2, E7.1, ENT-04 | Frontend |
