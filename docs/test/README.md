# Testbericht Backend

*KI-Hinweis: Erstellt durch Backend mit Unterstützung von Claude Code (Anthropic).*

Stand: 06.12.2026, Tests auf main `b9df0bf`, Protokolle vom 06.12.2026. Anteil der Rolle Backend am Testabschlussbericht: Testfälle, Testzuordnung,
Testprotokolle und Nachweise der Qualitätsziele QZ-06 und QZ-08 bis QZ-16. Die Qualitätsziele stehen in
[Teil B des Katalogs](../anforderungen/qualitaetsziele.md).

| Datei | Inhalt |
| --- | --- |
| [testzuordnung.md](testzuordnung.md) | Anforderung → Testklassen → Ergebnis, dazu das Protokoll je Testklasse |
| [testfaelle.md](testfaelle.md) | alle automatisierten Testfälle des Backends |
| [qz-09-owasp-checkliste.md](qz-09-owasp-checkliste.md) | Zugangsschutz, Checkliste OWASP Top 10 (Open Worldwide Application Security Project) |
| [qz-10-review-teilen-ansicht.md](qz-10-review-teilen-ansicht.md) | Review der öffentlichen Teilen-Ansicht |
| [qz-11-datensparsamkeit.md](qz-11-datensparsamkeit.md) | gespeicherte Felder und ihr Zweck, Cookies, Kontolöschung |
| [protokoll-qz-06-wiederherstellung.md](protokoll-qz-06-wiederherstellung.md) | Wiederherstellung aus der Sicherung |
| [protokoll-qz-12-lasttest.md](protokoll-qz-12-lasttest.md) | Antwortzeit unter Last |
| [protokoll-qz-13-bild-upload.md](protokoll-qz-13-bild-upload.md) | Bild-Upload je Format am Server |
| [qz-16-checkliste-liefergegenstaende.md](qz-16-checkliste-liefergegenstaende.md) | Prüfung der Liefergegenstände des Backends |

## Testvorgehen

- **Automatisierte Tests** mit JUnit 6 und Spring Boot Test gegen die echte API über HTTP. Die Datenbank ist PostgreSQL
  18 in einem Container (Testcontainers), die Bilder wandelt das echte Programm `vips` um. Eine stellbare Uhr ersetzt
  die Systemuhr, damit Termine (Monats- und Jahreswechsel, 29.02., Beginn der Weihnachtsmeldungen) prüfbar sind.
- **Schwerpunkt Randfälle:** Grenzwerte, leere, fehlende und `null`-Werte, Datumsgrenzen, fremde Konten, Sperrfristen.
  Das Normalverhalten prüft je Endpunkt mindestens ein Test.
- **Anzeigenamen nennen die Anforderung:** Muster „Anforderung: Situation → erwartetes Ergebnis“, z. B. „E1.1: nur Name
  und Beziehung → 201 mit allen Feldern der Person“. Daraus entsteht die [Testzuordnung](testzuordnung.md).
- **Vertrag:** `OpenApiContractTest` prüft, dass jeder Endpunkt mit Methode und Pfad im [Vertrag](../api/openapi.yaml)
  steht und umgekehrt.
- **CI (Continuous Integration: automatischer Bau und Test bei jeder Änderung):** Jeder Pull Request und jeder Merge auf `main` baut und testet ([`backend.yml`](../../.github/workflows/backend.yml)). Gemergt wird nur mit grüner CI.

## Ergebnis

CI-Lauf [46509784276](https://github.com/jowu21/isef01-geschenke-manager/actions/runs/46509784276) vom 30.11.2026
auf main `b9df0bf` (letzte Änderung am Backend vor der Abgabe):

| Kennzahl | Wert |
| --- | --- |
| Testklassen | 62 |
| Testmethoden | 470 |
| Testausführungen (parametrisierte Tests je Fall) | 615 |
| fehlgeschlagen, Fehler, übersprungen | 0, 0, 0 |
| MUST-Anforderungen mit automatisiertem Backend-Test | 23 von 28, die übrigen fünf (R.1, R.2, R.5, R.6, R.11) mit Nachweis außerhalb, siehe [Testzuordnung](testzuordnung.md#must) |

## Testabdeckung und statische Analyse (QZ-14)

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

## Reproduzierbarkeit (QZ-15)

Jeder Pull Request und jeder Merge auf `main` baut und testet in der CI, jeder Merge auf `main` wird automatisch ausgeliefert. Der Server wurde am
24.11.2026 nach der [Anleitung](../../deploy/README.md#einrichtung-des-servers-einmalig) eingerichtet. Ein zweites
Neuaufsetzen auf einem leeren Server ist nicht erfolgt. Die Einrichtung nach Anleitung gilt als Nachweis, die
Abweichung steht im Projektbericht.

## Qualitätsziele der Rolle Backend

| QZ | Ziel | Nachweis | Ergebnis |
| --- | --- | --- | --- |
| QZ-06 | keine Datenverluste | Tests der Invarianten und Löschregeln (Testzuordnung), [Wiederherstellung](protokoll-qz-06-wiederherstellung.md) | Tests bestanden, Wiederherstellung erfüllt (06.12.2026, in eigene Datenbank) |
| QZ-08 | Datentrennung | Tests mit fremdem Konto je Endpunkt (Testzuordnung) | bestanden |
| QZ-09 | Zugangsschutz | Tests (Testzuordnung), [OWASP-Checkliste](qz-09-owasp-checkliste.md) | erfüllt, zwei Kategorien teilweise (A06, A09) |
| QZ-10 | Teilen-Links | Tests, [Review](qz-10-review-teilen-ansicht.md) | erfüllt |
| QZ-11 | Datensparsamkeit | Löschtests, [Felder und Rechtsseiten](qz-11-datensparsamkeit.md) | erfüllt, zwei Felder als Befund dokumentiert |
| QZ-12 | Antwortzeit | [Lasttest](protokoll-qz-12-lasttest.md) | erfüllt (95. Perzentil API höchstens 250 ms, Browser 0,64 s) |
| QZ-13 | Bild-Upload | [Upload am Server](protokoll-qz-13-bild-upload.md) | erfüllt für JPEG, PNG, WebP; HEIC beobachtet, Umwandlung per Test |
| QZ-14 | Wartbarkeit | JaCoCo, SpotBugs (oben) | erfüllt |
| QZ-15 | reproduzierbar | CI, Einrichtung nach Anleitung (oben) | erfüllt mit Abweichung |
| QZ-16 | Liefergegenstände geprüft | [Checkliste](qz-16-checkliste-liefergegenstaende.md) | siehe Checkliste |

QZ-01 bis QZ-05 weist die Projektleitung nach, QZ-07 und QZ-17 (Anzeige) das Frontend. Die Termine der
Benachrichtigungen (QZ-17) prüft das Backend mit den Tests in der Testzuordnung.
## Qualitätszielprüfung – Iskender Dumlu

[Prüfprotokoll zu QZ-01, QZ-02, QZ-03, QZ-04, QZ-05 und QZ-16 (Word)](./MS4_Qualitätszielprüfung_Iskender_ISEF01.docx)
