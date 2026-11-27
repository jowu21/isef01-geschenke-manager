# Teil C: Entwurfsentscheidungen

*Erstellt durch Backend mit Unterstützung von Claude Code (Anthropic); geprüft und verantwortet durch Backend.*

Wie umgesetzt wird – keine fachlichen Anforderungen, aber verbindlich (Grundlage für MS 3); dazu das Bedienkonzept

## Entwurfsentscheidungen

### ENT-01

Ein Datensatz von der Geschenkidee bis zum vergangenen Geschenk: Status `vorgemerkt` = Geschenkidee → `in-arbeit`/`bereit` = Geschenk (Anlass Pflicht, Datum aus dem Anlass; aus den Aufgaben abgeleitet, Anzeige „in Arbeit“/„fertig“) → `verschenkt` = vergangenes Geschenk. „fertig“ nur, wenn mindestens eine Aufgabe existiert und alle erledigt sind, sonst „in Arbeit“. Geschenkideen tragen die geplanten Aufgaben ohne eigenen Zustand; abgehakt wird erst am Geschenk (E4.2; Abhaken an der Idee COULD, E4.4). Jede neue Geschenkidee erhält beim Anlegen die Standardaufgabe „Besorgen“ (überschreibbar; wird eine leere Liste, wird sie wieder angelegt); beim Umwandeln bleiben die Aufgaben erhalten. Empfänger ist genau eine Person. Ob Geschenkidee oder Geschenk, bestimmt allein der Status. Invarianten als Datenbank-Constraints und Validierung: I1 kein Anlass ohne Datum (Geburtstag nur mit Geburtsdatum), I2 geplante Einträge speichern kein eigenes Datum (berechnet aus dem Anlass), I3 Geschenk immer mit Anlass, vergangenes Geschenk mit Datum höchstens heute. Ideen-Vorlagen (E8.3) sind eine eigene Entität; Felder für SHOULD/COULD gleich vorsehen.

### ENT-02

Geburtstag in getrennten Feldern Tag, Monat, Jahr (Jahr darf leer sein); zusammengeführt nur, wo nötig.

### ENT-03

Ein Anlass ist eine Entität mit Datum, als Serie gespeichert (jährlich/einmalig); beim Geburtstag kommt das Datum je Person aus dem Geburtsdatum. Keine Unterebene.

### ENT-04

Benachrichtigungen erzeugt ein Scheduler im Backend und speichert sie samt Status „gelesen“.

### ENT-05

Vorschläge aus einer festen Themen- und Ideenliste im Code, keine Admin-Oberfläche und unabhängig von Ideen-Vorlagen (E8.3). Abgleich mit Titeln und Beschreibungen der vergangenen Geschenke und Geschenkideen, mit Tags, falls vorhanden (E12.5). Die Punkte je Fall stehen in einer einzigen Tabelle im Code, damit sie sich leicht anpassen lassen (Ort siehe README des Backends). Die Vorschläge werden beim Öffnen von „Ideen vorschlagen“ erzeugt (E12.1).

### ENT-06

Bilder: Upload bis 15 MB (JPEG, PNG, WebP, HEIC), serverseitig nach WebP (maximale Breite vorläufig 1600 px, wird in der Implementierung festgelegt; Qualität ca. 80 %), Ablage auf der Serverplatte (Docker-Volume). HEIC früh auf Machbarkeit prüfen.

### ENT-07

Betrieb auf eigenem Hetzner-Server CX23 mit Docker Compose: Caddy (HTTPS), Spring Boot, Frontend nach Wahl der Frontend-Rolle, PostgreSQL nur intern; tägliche Sicherung außerhalb des Servers.

### ENT-08

Zugang nur per Login mit vorbereiteten Testkonten; keine Selbstregistrierung (W.12). Passwörter mindestens 15 Zeichen, keine Komplexitätsregeln, Speicherung als gesalzener Hash, Begrenzung der Anmeldeversuche (Nachweis QZ-09). Ohne Anmeldung erreichbar: Teilen-Links (`/geteilt/*`), Impressum, Datenschutzerklärung und Cookies-Seite. Die Zugangsdaten der Testkonten bekommt der Tutor über Redmine.

### ENT-09

Admin-Account aus MS 4 = Betriebszugang (Betriebsdokumentation); Test-Accounts = vorbereitete Testkonten (R.4); keine Admin-Rolle in der Anwendung. Vom Professor bestätigt (02.11.2026).

### ENT-10

Teilen-Link mit zufälligem Token (≥ 128 Bit); beim Erstellen wird ein Snapshot der gewählten Einträge (nur freigegebene Felder) gespeichert, den ein eigener öffentlicher Endpunkt ohne Anmeldung ausliefert (eigenes DTO).

## Bedienkonzept (aus dem Prototyp, Entwurf)

Verbindlicher Entwurf für das Frontend; keine Anforderungen im Sinne von Teil A.

| ID | Festlegung |
| --- | --- |
| BK-1 | Die Personenliste ist die einzige Personenansicht; jeder Eintrag ist aufklappbar und zeigt drei Bereiche (Geschenkideen, Geschenke, vergangene Geschenke) immer zugleich. „Alle aufklappen“ dient nur dem Bedienkomfort; der Knopf „Gesamtliste“ in der Personenliste öffnet die Seite nach E11.1. |
| BK-2 | Bearbeiten über das Zahnrad im Eintrag, im selben Formular wie beim Anlegen; „Person löschen“ im Formular. Beziehung als Pflichtfeld (Freitext mit Vorschlagsliste); Zuweisung zu eigenen Anlässen per Häkchen im Formular oder auf der Seite Anlässe. |
| BK-3 | Löschen einer Person nur nach Rückfrage (E1.2); dabei keine Vorauswahl der mitzulöschenden Geschenke, dazu „Alle löschen“ (E1.4). |
| BK-4 | Teilen-Symbol neben dem Zahnrad im Personeneintrag; der Teilen-Dialog startet mit dieser Person und bietet „Weitere Personen hinzufügen“ (E10.1); dazu Kategorien und „Alle auswählen/abwählen“ (Einzelauswahl E10.5). Verwaltung der Links auf einer Seite „Links“ (E10.4). |
| BK-5 | Aufgaben sind im Personeneintrag direkt ergänzbar, bei Geschenken auch abhakbar (E4.2). |
| BK-6 | Geschenkidee über einen von jeder Seite erreichbaren Einstieg erfassen; „Für wen?“ als Auswahl mit Suche, auch mehrere Personen (E8.4). „Als Vorlage speichern“ am Geschenk (E8.3). |
| BK-7 | Tag-Auswahl als Kacheln; das Kosten-Kennzeichen steht immer an erster Stelle, „+ Tag“ zuletzt. |
| BK-8 | Benachrichtigungen als Liste mit Zähler der ungelesenen (E6.5); je Termin eine Benachrichtigung, chronologisch, nächster Termin zuerst; zweizeiliger Kopf „Geburtstag: Name“ / „am TT.MM. · in n Tagen · Zustand“ (bester Stand), aufgeklappt Ideen und Geschenke (E6.6), ab drei Einträgen zugeklappt. Standard-Vorlaufzeit im Profil, je Anlass änderbar (E6.3). |
| BK-9 | Suche mit Treffern beim Tippen und Ergebnisseite mit Filter nach Trefferart (E5.2). |
| BK-10 | Übersichtsseite mit Kalender der Anlässe und den Personen als Kacheln (E1.5). |
| BK-11 | Login-Seite mit Hinweis auf die Testkonten, ohne Registrierung (R.4, ENT-08); auf der Kontoseite der Knopf „Testdaten zurücksetzen“, nur bei Testkonten (R.10). |
| BK-12 | Im Prototyp sind Funktionen als MUST, SHOULD oder COULD gekennzeichnet. |
