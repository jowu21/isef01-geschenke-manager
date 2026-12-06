# Testabschlussbericht

*KI-Hinweis: Erstellt durch Backend mit Unterstützung von Claude Code (Anthropic). Die verlinkten Protokolle der anderen Rollen tragen ihre eigenen Angaben.*

Stand: 06.12.2026. Einstieg in alle Testunterlagen des Teams: Qualitätsziele mit Nachweis je Rolle, automatisierte
Testfälle (Backend) und manuelle System- und Frontendtests. Die Qualitätsziele stehen in
[Teil B des Katalogs](../anforderungen/qualitaetsziele.md), die Zuständigkeit in dessen Spalte „Zuständig“.

## 1 Qualitätsziele: Nachweise und Ergebnis

| QZ | Ziel | Zuständig | Nachweis | Ergebnis |
| --- | --- | --- | --- | --- |
| QZ-01 | Alle MUST umgesetzt und nachgewiesen | Projektleitung | [Protokoll](protokoll-qz-01-funktionale-vollstaendigkeit.md), [Testzuordnung](testzuordnung.md#must) | akzeptiert (manuelle Prüfung der MUST) |
| QZ-02 | Ideen schnell erfassen | Projektleitung | [Protokoll](protokoll-qz-02-schnelle-ideenerfassung.md) | akzeptiert: 20 s gemessen (Zielwert ≤ 30 s), Klicks nicht gezählt |
| QZ-03 | ohne Anleitung verständlich | Projektleitung | [Protokoll](protokoll-qz-03-verstaendliche-bedienung.md) | akzeptiert als Eigenbewertung; Test mit Personen außerhalb des Teams nicht durchgeführt |
| QZ-04 | barrierearm bedienbar | Projektleitung | [Protokoll](protokoll-qz-04-barrierefreiheit.md) | Tastaturbedienung bestanden; Lighthouse nicht gemessen |
| QZ-05 | gängige Browser, auch mobil | Projektleitung | [Protokoll](protokoll-qz-05-responsives-layout.md) | Sichtprüfung bestanden (PC: Chrome, Firefox, Edge; iPad Safari; Android); Breite 360 px nicht belegt |
| QZ-06 | keine Datenverluste | Backend | Tests der Invarianten und Löschregeln ([Testzuordnung](testzuordnung.md)), [Wiederherstellung](protokoll-qz-06-wiederherstellung.md) | Tests bestanden, Wiederherstellung erfüllt (06.12.2026, in eigene Datenbank) |
| QZ-07 | für den Tutor erreichbar | Frontend | [Protokoll](protokoll-qz-07-erreichbarkeit.md) | bestanden zum Prüfzeitpunkt (03.12.2026) |
| QZ-08 | Datentrennung | Backend | Tests mit fremdem Konto je Endpunkt ([Testzuordnung](testzuordnung.md)) | bestanden |
| QZ-09 | Zugangsschutz | Backend | Tests ([Testzuordnung](testzuordnung.md)), [OWASP-Checkliste](qz-09-owasp-checkliste.md) | erfüllt, zwei Kategorien teilweise (A06, A09) |
| QZ-10 | Teilen-Links | Backend | Tests, [Review](qz-10-review-teilen-ansicht.md) | erfüllt |
| QZ-11 | Datensparsamkeit | Backend | Löschtests, [Felder und Rechtsseiten](qz-11-datensparsamkeit.md) | erfüllt, zwei Felder als Befund dokumentiert |
| QZ-12 | Antwortzeit | Backend | [Lasttest](protokoll-qz-12-lasttest.md) | erfüllt (95. Perzentil API höchstens 250 ms, Browser 0,64 s) |
| QZ-13 | Bild-Upload | Backend | [Upload am Server](protokoll-qz-13-bild-upload.md) | erfüllt für JPEG, PNG, WebP; HEIC beobachtet, Umwandlung per Test |
| QZ-14 | Wartbarkeit | Backend | JaCoCo, SpotBugs ([Abschnitt 4](#4-testabdeckung-und-statische-analyse-qz-14)) | erfüllt |
| QZ-15 | reproduzierbar | Backend | CI, Einrichtung nach Anleitung ([Abschnitt 5](#5-reproduzierbarkeit-qz-15)) | erfüllt mit Abweichung |
| QZ-16 | Liefergegenstände geprüft | Projektleitung (Katalog: Backend) | [Dokumentenreview](qz-16-dokumentenreview-projektleitung.md) | MS 1–3 akzeptiert, MS 4 zur Abgabe bereit |
| QZ-17 | Benachrichtigungen termingerecht | Frontend (Anzeige), Backend (Termine per Test) | [Protokoll](protokoll-qz-17-benachrichtigungen.md), Tests ([Testzuordnung](testzuordnung.md)) | bestanden |

## 2 Testfälle

| Art | Rolle | Dokument |
| --- | --- | --- |
| automatisierte Tests der API (JUnit, in der CI) | Backend | [Testfälle](testfaelle.md), [Testzuordnung](testzuordnung.md) (Anforderung → Testklassen → Ergebnis) |
| manuelle System- und Frontendtests (TF-SYS, TF-BE, TF-FE) | Frontend | [Systemtests](systemtests/README.md) |

Die Abschnitte 3 bis 5 beschreiben die automatisierten Tests des Backends.

## 3 Automatisierte Tests: Vorgehen

- **Automatisierte Tests** mit JUnit 6 und Spring Boot Test gegen die echte API (Programmierschnittstelle) über HTTP (Hypertext Transfer Protocol). Die Datenbank ist PostgreSQL
  18 in einem Container (Testcontainers), die Bilder wandelt das echte Programm `vips` um. Eine stellbare Uhr ersetzt
  die Systemuhr, damit Termine (Monats- und Jahreswechsel, 29.02., Beginn der Weihnachtsmeldungen) prüfbar sind.
- **Schwerpunkt Randfälle:** Grenzwerte, leere, fehlende und `null`-Werte, Datumsgrenzen, fremde Konten, Sperrfristen.
  Das Normalverhalten prüft je Endpunkt mindestens ein Test.
- **Anzeigenamen nennen die Anforderung:** Muster „Anforderung: Situation → erwartetes Ergebnis“, z. B. „E1.1: nur Name
  und Beziehung → 201 mit allen Feldern der Person“. Daraus entsteht die [Testzuordnung](testzuordnung.md).
- **Vertrag:** `OpenApiContractTest` prüft, dass jeder Endpunkt mit Methode und Pfad im [Vertrag](../api/openapi.yaml)
  steht und umgekehrt.
- **CI (Continuous Integration: automatischer Bau und Test bei jeder Änderung):** Jeder Pull Request und jeder Merge auf `main` baut und testet ([`backend.yml`](../../.github/workflows/backend.yml)). Gemergt wird nur mit grüner CI.

### Ergebnis

CI-Lauf [46509784276](https://github.com/jowu21/isef01-geschenke-manager/actions/runs/46509784276) vom 30.11.2026
auf main `b9df0bf` (letzte Änderung am Backend vor der Abgabe):

| Kennzahl | Wert |
| --- | --- |
| Testklassen | 62 |
| Testmethoden | 470 |
| Testausführungen (parametrisierte Tests je Fall) | 615 |
| fehlgeschlagen, Fehler, übersprungen | 0, 0, 0 |
| MUST-Anforderungen mit automatisiertem Backend-Test | 23 von 28, die übrigen fünf (R.1, R.2, R.5, R.6, R.11) mit Nachweis außerhalb, siehe [Testzuordnung](testzuordnung.md#must) |

## 4 Testabdeckung und statische Analyse (QZ-14)

Zielwert: Fachlogik ≥ 60 % abgedeckt, keine kritischen Befunde. Gemessen mit JaCoCo im selben CI-Lauf
(Bericht als Artefakt `jacoco` am Lauf).

| Paket | Zeilen | Zweige |
| --- | --- | --- |
| `account` | 99,2 % | 86,2 % |
| `common` | 92,4 % | 84,7 % |
| `gift` | 99,3 % | 97,0 % |
| `image` | 81,0 % | 75,0 % |
| `notification` | 98,0 % | 96,1 % |
| `occasion` | 99,0 % | 90,2 % |
| `person` | 99,6 % | 95,2 % |
| `share` | 96,8 % | 97,6 % |
| `suggestion` | 100,0 % | 96,0 % |
| `tag` | 100,0 % | – |
| **gesamt** | **96,5 %** | **91,0 %** |

Zielwert erfüllt. JaCoCo misst nur, eine Schwelle, bei der der Build abbricht, ist nicht eingestellt.

| Prüfung | Werkzeug | Ergebnis |
| --- | --- | --- |
| statische Analyse | SpotBugs, Schwelle „Medium“, `verify` bricht bei Befunden ab | keine Befunde |
| Formatierung | Spotless | keine Abweichung |
| Dokumentation im Code | Javadoc | ohne Fehler gebaut (nur in der CI, nicht veröffentlicht) |
| Geheimnisse in der Historie | gitleaks über alle Commits | keine Funde |
| Sicherheitslücken in den Images | Trivy, Stufen HIGH und CRITICAL, bricht ab (Workflows „Auslieferung“ und „Frontend“, nicht im Lauf oben) | keine Funde |
| veraltete Abhängigkeiten | Dependabot, wöchentlich | Vorschläge als Pull Request, Übernahme nach Prüfung |

## 5 Reproduzierbarkeit (QZ-15)

Jeder Pull Request und jeder Merge auf `main` baut und testet in der CI, jeder Merge auf `main` wird automatisch ausgeliefert. Der Server wurde am
24.11.2026 nach der [Anleitung](../../deploy/README.md#einrichtung-des-servers-einmalig) eingerichtet. Ein zweites
Neuaufsetzen auf einem leeren Server ist nicht erfolgt. Die Einrichtung nach Anleitung gilt als Nachweis, die
Abweichung steht im Projektbericht.
