# TF-SYS-01 – Pflichtfeldvalidierung bei Personen

[Zurück zur Übersicht](README.md)

| Feld | Dokumentation |
| --- | --- |
| Testfall-ID | TF-SYS-01 |
| Anforderungsbezug | E1.1 / BK-2 |
| Ausgangslage | Angemeldetes Demo-Konto mit bestehenden Personen. |
| Testschritte | Person ohne Namen speichern. Person ohne Beziehung speichern. Anschließend den vorhandenen Datenbestand überprüfen. |
| Soll-Ergebnis | Das Speichern ohne vollständige Pflichtangaben wird verhindert. Eine verständliche Fehlermeldung erscheint. Es entstehen keine ungültigen Datensätze. |
| Ist-Ergebnis | Bei fehlendem Namen oder fehlender Beziehung erscheint ein Browser-Pop-up mit einem entsprechenden Hinweis. Das Speichern wird verhindert. Es entstehen keine zusätzlichen Datensätze. |
| Status | Bestanden – Frontend-Prüfung |
| Datum | 03.12.2026 |
| Ausführende Person | Senta Schlegel |
| Nachweis | Screenshots der Validierungsmeldungen im Anhang |

## Screenshotnachweise

Eine rote Markierung fehlender Pflichtfelder wäre eine mögliche Verbesserung der Benutzerfreundlichkeit.

![Abb. 1: Personenformular mit leerem Pflichtfeld Name.](bilder/abb-01.png)

*Abb. 1: Personenformular mit leerem Pflichtfeld Name.*

![Abb. 2: Fehlermeldung beim Speichern ohne Namen.](bilder/abb-02.png)

*Abb. 2: Fehlermeldung beim Speichern ohne Namen.*

![Abb. 3: Personenformular mit leerem Pflichtfeld Beziehung.](bilder/abb-03.png)

*Abb. 3: Personenformular mit leerem Pflichtfeld Beziehung.*

![Abb. 4: Fehlermeldung beim Speichern ohne Beziehung.](bilder/abb-04.png)

*Abb. 4: Fehlermeldung beim Speichern ohne Beziehung.*
