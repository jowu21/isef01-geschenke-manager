# Anforderungskatalog Geschenke-Manager

*Erstellt durch Backend mit Unterstützung von Claude Code (Anthropic); geprüft und verantwortet durch Backend.*

**Version 1.3** (Stand 03.12.2026; Version 1.0 eingefroren am 03.11.2026, Änderungen siehe unten) · 69 Anforderungen (28 MUST, 9 SHOULD, 20 COULD, 12 WON'T) · 17 Qualitätsziele · 10 Entwurfsentscheidungen · 12 Punkte Bedienkonzept

| Dokument | Inhalt |
| --- | --- |
| [Begriffe und Zustände](begriffe.md) | Begriffe, Zustände eines Geschenks |
| [Teil A: Anforderungen](anforderungen.md) | E1–E12, R Rahmen, WON'T |
| [Teil B: Qualitätsziele](qualitaetsziele.md) | QZ nach ISO/IEC 25010 |
| [Teil C: Entwurfsentscheidungen](entwurfsentscheidungen.md) | ENT, Bedienkonzept BK |
| [Teil D: Auslegung](auslegung.md) | Wie die Hauptanforderungen gelesen werden |

## Prioritäten

- **MUST** – direkt aus einer Hauptanforderung von Thema E oder zwingend dafür nötig (in Minimalform), oder durch Aufgabenstellung bzw. Recht vorgegeben.
- **SHOULD** – wird nach den MUST umgesetzt; für die finale Abgabe geplant, aber nicht zugesagt.
- **COULD** – Erweiterung, erst nach MUST und SHOULD. Innerhalb von COULD kann *niedrigste Priorität* vermerkt sein.
- **WON'T** – nicht in dieser Version.

COULD und WON'T sind keine Wertung, sondern heißen nur: nicht verlangt.

## Änderungen

| Datum | Änderung |
| --- | --- |
| 01.11.2026 | Katalog vom 27.10.2026 aus HTML nach Markdown übertragen, inhaltlich unverändert. |
| 03.11.2026 | Beschlüsse des Teammeetings vom 02.11.2026 und Antworten des Professors eingearbeitet: Zugang nur per Login mit Testkonten (ENT-08, R.3, R.4, BK-11, neu W.12), R.8 ohne Registrierung, R.10 neu „Testdaten zurücksetzen“ (SHOULD), Impressum (Teil D), ENT-09 bestätigt; E1.1 Beziehung als Pflichtfeld (Antrag Frontend); Qualitätsziele QZ-07, QZ-09, QZ-12, QZ-13, QZ-14 und QZ-17 angepasst; Regel für den 29.02. (Teil D); offene Fragen an den Tutor entfernt. |
| 12.11.2026 | Beschluss Teammeeting: R.4 Testkonten – je Teammitglied eines und eines für den Tutor. |
| 12.11.2026 | Beschluss Teammeeting: QZ-09 Passwort-Hash Argon2id statt „bcrypt/Argon2“ (bcrypt verarbeitet nur die ersten 72 Bytes). Version 1.1. |
| 27.11.2026 | Antrag Backend: E12.5 Reaktion 1 liefert bei Vorschlägen keinen Beitrag (vorher „1–2 schwächt ab ohne Ausschluss“). ENT-05: Punkte in einer einzigen Tabelle im Code. R.10: Testdaten per Skript statt „Testdaten zurücksetzen“ in der Anwendung, BK-11 angepasst. Version 1.2. |
| 27.11.2026 | Antrag Backend: ENT-06 längste Seite höchstens 1600 px statt „maximale Breite vorläufig 1600 px“, kleinere Bilder werden nicht vergrößert. Version 1.3. |
| 30.11.2026 | Beschluss Teammeeting: Qualitätsziele mit Spalte „Zuständig“ (Rolle, die den Nachweis führt): Projektleitung QZ-01 bis QZ-05, Frontend QZ-07 und QZ-17, Backend die übrigen. Version 1.3. |
| 01.12.2026 | Antrag Frontend: BK-5 Aufgaben auf den Seiten „Geschenkideen“ und „Geschenke“ ergänzbar statt im Personeneintrag, ein Klick auf ein Geschenk im Personeneintrag führt zur Geschenkansicht. Version 1.3. |
| 03.12.2026 | Antrag Backend: R.10 gestrichen (keine Skripte für Testdaten, Testkonten werden beim Neuaufsetzen angelegt). E3.6: Geburtstag nur vorbelegt, wenn ein Geburtsdatum angegeben ist (kein Anlass ohne Datum, I1). Version 1.3. |
