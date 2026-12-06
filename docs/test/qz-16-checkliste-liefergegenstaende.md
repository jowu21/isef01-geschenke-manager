# QZ-16: Checkliste Liefergegenstände Backend

*KI-Hinweis: Erstellt durch Backend mit Unterstützung von Claude Code (Anthropic).*

Zielwert (QZ-16): 100 % der Liefergegenstände vor der Abgabe reviewt, Checkliste abgehakt. Diese Liste deckt die
Liefergegenstände der Rolle Backend für Meilenstein 4 ab. Die übrigen prüfen die zuständigen Rollen.

Geprüft am: 06.12.2026 von: Rolle Backend

## Prüfpunkte je Dokument

| Prüfpunkt | [Technik](../technik/backend.md) | [Fachlich](../fachlich/README.md) | [Betrieb](../betrieb/README.md) | [Testbericht](README.md) |
| --- | --- | --- | --- | --- |
| Inhalt laut Aufgabenstellung vollständig (siehe unten) | ☑ | ☑ | ☑ | ☑ |
| Aussagen gegen Code und Konfiguration geprüft | ☑ | ☑ | ☑ | ☑ |
| Stand mit Datum und Commit | ☑ | ☑ | ☑ | ☑ |
| alle Links und Anker führen zum Ziel | ☑ | ☑ | ☑ | ☑ |
| Diagramme werden auf GitHub angezeigt | ☑ | ☑ | – | – |
| keine Zugangsdaten, keine personenbezogenen Daten | ☑ | ☑ | ☑ | ☑ |
| Abkürzungen beim ersten Vorkommen ausgeschrieben | ☑ | ☑ | ☑ | ☑ |
| KI-Hinweis vorhanden | ☑ | ☑ | ☑ | ☑ |
| Rechtschreibung | ☑ | ☑ | ☑ | ☑ |

Inhalt laut Aufgabenstellung:

- Technik: Architektur, Komponenten, Schnittstellen, Datenbank
- Fachlich: Prozesse, fachliche Konzepte, Geschäftsregeln
- Betrieb: Installation, Konfigurationen, Admin-Account
- Testbericht: Testfälle, Testprotokolle, Zuordnung zu den Anforderungen

## System und Repository

| Prüfpunkt | Ergebnis |
| --- | --- |
| Anwendung von außen erreichbar, Anmeldung mit Testkonto möglich | ☑ 06.12.2026 (Lasttest, Upload am Handy) |
| Impressum, Datenschutz, Cookies ohne Anmeldung erreichbar (R.6, QZ-11) | ☑ 06.12.2026, je 200 |
| CI auf `main` grün (Backend, Frontend, Auslieferung) | ☑ 06.12.2026, `8bb4f39` |
| gitleaks über die ganze Historie ohne Funde | ☑ in jedem Lauf von „Backend“, zuletzt `8bb4f39` |
| README mit Schnellstart und Link zum System | ☑ 06.12.2026 |
| Abgabestand markiert (Tag) | ☐ |
| Zugangsdaten der Testkonten nicht im Repository | ☑ 06.12.2026 |
