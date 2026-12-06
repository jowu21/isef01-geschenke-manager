# Testprotokoll – Geschenke-Manager

## 1. Allgemeine Angaben

| Merkmal | Beschreibung |
| --- | --- |
| Projekt | Geschenke-Manager |
| Testdatum | 03.12.2026 |
| Ausführende Person | Senta Schlegel |
| Testumgebung | Bereitgestellte Anwendung auf dem Server |
| Testkonto | Demo-Konto |
| Testmethode | Manuelle funktionale Prüfung |
| Testumfang | Systemtests, ausgewählte Backend-Funktionen über die Benutzeroberfläche sowie Frontend-Tests |

Die Testdurchführung erfolgte auf dem Server unter Verwendung des vorbereiteten Demo-Kontos. Dadurch wurde die Anwendung unter vergleichbaren Bedingungen geprüft, wie sie dem Dozenten bei der späteren Bewertung zur Verfügung steht.

Für die Testdurchführung wurden überwiegend bestehende Demodaten verwendet und bei Bedarf angepasst. Neue Datensätze wurden nur dann angelegt, wenn dies zur Durchführung eines Testfalls erforderlich war.

## 2. Testprotokolle

- [TF-SYS-01 – Pflichtfeldvalidierung bei Personen](tf-sys-01.md)
- [TF-SYS-02 – Pflichtfeldvalidierung bei Geschenkideen](tf-sys-02.md)
- [TF-SYS-03 – Geschenkverlauf](tf-sys-03.md)
- [TF-SYS-04 – Anlässe und Aufgaben](tf-sys-04.md)
- [TF-BE-01 – Weihnachtsbenachrichtigungen](tf-be-01.md)
- [TF-BE-02 – Geburtstagsbenachrichtigungen](tf-be-02.md)
- [TF-SYS-05 – Teilen von Geschenkideen](tf-sys-05.md)
- [TF-SYS-06 – HTML-Liste und Geschenkempfehlungen](tf-sys-06.md)
- [TF-FE-01 – Fehlerbehandlung](tf-fe-01.md)

## 3. Abgrenzung zu den Qualitätszielprüfungen

Einige Testfälle des Testkatalogs überschneiden sich inhaltlich mit den separat vorgesehenen Qualitätszielprüfungen. Um redundante Testdurchführungen und eine doppelte Dokumentation zu vermeiden, werden diese Testfälle nicht erneut in diesem Prüfungsprotokoll aufgeführt.

Die vollständige Abdeckung der entsprechenden Testinhalte erfolgt im Rahmen der jeweiligen Qualitätszielprüfungen.

| Testfall-ID | Anforderungsbezug | Abdeckung |
| --- | --- | --- |
| TF-BE-03 | QZ-08 | Separate Qualitätszielprüfung |
| TF-FE-02 | QZ-04 / QZ-05 | Separate Qualitätszielprüfung |
| TF-BE-04 | QZ-11 | Separate Qualitätszielprüfung |
| TF-SYS-07 | QZ-12 / QZ-13 | Qualitätszielprüfung durch die Projektleitung |
| TF-SYS-08 | QZ-06 / QZ-15 | Qualitätszielprüfung durch den Backend-Verantwortlichen |

Die genannten Testfälle entfallen somit nicht grundsätzlich, sondern werden im Rahmen der separaten Qualitätszielprüfungen berücksichtigt und dokumentiert.

**Redaktioneller Hinweis:** Die Abgrenzungstabelle nennt fünf Testfall-IDs; die Zusammenfassung des Originaldokuments nennt sechs separat zugeordnete Testfälle. Die Angabe wurde nicht eigenständig korrigiert.

## 4. Verbesserungspotenziale hinsichtlich der Benutzerfreundlichkeit

Im Rahmen der Testdurchführung wurden Möglichkeiten zur weiteren Verbesserung der Benutzerfreundlichkeit identifiziert. Diese stellen keine funktionalen Fehler dar, da die entsprechenden Validierungsmechanismen bereits vorhanden sind und ungültige Eingaben zuverlässig abgefangen werden.

| ID | Testfall | Aktuelles Verhalten | Mögliche Verbesserung |
| --- | --- | --- | --- |
| V-FE-01 | TF-SYS-01 – E1.1 / BK-2 | Bei fehlendem Namen oder fehlender Beziehung erscheint ein Browser-Pop-up. | Zusätzliche rote Umrandung der betroffenen Pflichtfelder, um fehlende Angaben unmittelbar im Formular hervorzuheben. |
| V-FE-02 | TF-SYS-02 – E8.1 | Bei fehlendem Titel erscheint ein Browser-Pop-up. | Zusätzliche rote Umrandung des Titelfeldes, um die fehlende Pflichtangabe unmittelbar kenntlich zu machen. |

Durch eine feldbezogene visuelle Hervorhebung könnten Benutzer fehlende Pflichtangaben schneller identifizieren und korrigieren.

Da die funktionalen Anforderungen bereits erfüllt werden, sind diese Anpassungen nicht zwingend für die Fertigstellung der Anwendung erforderlich. Sie können im Rahmen einer zukünftigen Weiterentwicklung umgesetzt werden.

## 5. Einschränkungen der Testdurchführung

Nicht alle Testfälle konnten aufgrund zeitabhängiger Bedingungen oder fehlender aktueller Fehlerzustände vollständig im Rahmen der manuellen Testdurchführung überprüft werden.

| Testfall | Einschränkung |
| --- | --- |
| TF-BE-01 – E7.1 / QZ-17 | Aufgrund der zeitlichen Nähe zu Weihnachten kann die vollständige zeitabhängige Benachrichtigungslogik nicht überprüft werden. Der wöchentliche Benachrichtigungsstatus ab Dezember wurde bestätigt. |
| TF-BE-02 – Thema E Geburtstag / QZ-17 | Die Schaltjahrlogik kann zum aktuellen Zeitpunkt nicht vollständig überprüft werden. Die Berücksichtigung des Jahreswechsels und die Akzeptanz des 29.02. als Geburtsdatum wurden bestätigt. |
| TF-FE-01 – Fehlerbehandlung | Eine erneute Prüfung erfolgte nicht. Die korrekte Funktion wurde bereits durch frühere Testdurchführungen bestätigt. |

Die zeitabhängigen Funktionen können ergänzend durch automatisierte Tests mit simulierten Datumswerten überprüft werden.

## 6. Zusammenfassung der Testergebnisse

- **Testfälle im Prüfungsprotokoll:** 9

- **Separaten QZ-Prüfungen zugeordnet:** 6

- **Festgestellte Funktionsfehler:** 0

- **Optionale Verbesserungspotenziale:** 2

| Testfall-ID | Testergebnis |
| --- | --- |
| TF-SYS-01 | Bestanden – Frontend-Prüfung |
| TF-SYS-02 | Bestanden |
| TF-SYS-03 | Bestanden |
| TF-SYS-04 | Bestanden |
| TF-BE-01 | Teilweise geprüft |
| TF-BE-02 | Teilweise geprüft |
| TF-SYS-05 | Bestanden |
| TF-SYS-06 | Geprüfte Teilfunktion bestanden |
| TF-FE-01 | Durch frühere Tests bestätigt |

## 7. Fazit und Freigabeempfehlung

Im Rahmen der Testdurchführung wurden keine funktionalen Fehler festgestellt, die eine zwingende Anpassung des Frontends erforderlich machen. Die geprüften Funktionen zur Verwaltung von Personen, Geschenkideen, Geschenken, Anlässen und Aufgaben sowie zum Teilen und Übernehmen von Geschenkideen funktionieren erwartungsgemäß.

Die identifizierten Verbesserungspotenziale betreffen ausschließlich die Benutzerfreundlichkeit der Pflichtfeldvalidierung und können im Rahmen einer zukünftigen Weiterentwicklung berücksichtigt werden.

Einschränkungen bestehen hinsichtlich der vollständigen manuellen Überprüfbarkeit zeitabhängiger Benachrichtigungsfunktionen. Darüber hinaus werden einzelne Testfälle aufgrund inhaltlicher Überschneidungen im Rahmen der separaten Qualitätszielprüfungen abgedeckt.

Auf Grundlage der vorliegenden Testergebnisse kann aus Sicht des Frontends eine Freigabeempfehlung ausgesprochen werden. Die abschließende Freigabe der Gesamtanwendung setzt die vollständige Durchführung und Auswertung der noch ausstehenden Prüfungen voraus.
