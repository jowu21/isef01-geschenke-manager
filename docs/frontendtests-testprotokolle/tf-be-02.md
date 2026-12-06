# TF-BE-02 – Geburtstagsbenachrichtigungen

[Zurück zur Übersicht](README.md)

| Feld | Dokumentation |
| --- | --- |
| Testfall-ID | TF-BE-02 |
| Anforderungsbezug | Thema E – Geburtstag / QZ-17 |
| Ausgangslage | Angemeldetes Demo-Konto mit Personen mit unterschiedlichen Geburtsdaten. |
| Testschritte | Geburtstagsbenachrichtigungen über den Jahreswechsel überprüfen. Den 29.02. als Geburtsdatum eingeben und die Verarbeitung der Schaltjahrlogik überprüfen. |
| Soll-Ergebnis | Geburtstage werden auch über den Jahreswechsel hinweg korrekt berücksichtigt. Der 29.02. wird als gültiges Geburtsdatum eines Schaltjahres akzeptiert und bei der Benachrichtigungsberechnung korrekt verarbeitet. |
| Ist-Ergebnis | Die Berücksichtigung von Geburtstagen über den Jahreswechsel funktioniert. Die Schaltjahrvalidierung bei der Datumseingabe wurde erfolgreich geprüft. Lediglich die Auslösung der Geburtstagserinnerung für am 29.02. geborene Personen in Nichtschaltjahren konnte aufgrund des aktuellen Testzeitpunkts nicht überprüft werden. |
| Status | Teilweise geprüft |
| Datum | 03.12.2026 |
| Ausführende Person | Senta Schlegel |
| Nachweis | Screenshots der Validierung im Anhang |

Einschränkung der Testdurchführung: Die korrekte Verarbeitung von Geburtstagsbenachrichtigungen für den 29.02. in Schaltjahren und Nichtschaltjahren kann aufgrund des aktuellen Datums nicht vollständig durch eine manuelle Prüfung nachgewiesen werden.

## Screenshotnachweise

Die Datumsvalidierung ist nachgewiesen; die Erinnerungslogik für den 29.02. in Nichtschaltjahren wurde nicht vollständig geprüft.

![Abb. 18: Geburtstagserinnerung für Thomas am 02.01.2027 in 30 Tagen.](bilder/abb-18.png)

*Abb. 18: Geburtstagserinnerung für Thomas am 02.01.2027 in 30 Tagen.*

![Abb. 19: Eingabe des ungültigen Geburtsdatums 29.02.2025.](bilder/abb-19.png)

*Abb. 19: Eingabe des ungültigen Geburtsdatums 29.02.2025.*

![Abb. 20: Fehlermeldung zum ungültigen Geburtsdatum.](bilder/abb-20.png)

*Abb. 20: Fehlermeldung zum ungültigen Geburtsdatum.*

![Abb. 21: Eingabe des gültigen Geburtsdatums 29.02.2024.](bilder/abb-21.png)

*Abb. 21: Eingabe des gültigen Geburtsdatums 29.02.2024.*

![Abb. 22: Gespeicherte Person Franz mit gültigem Schaltjahrdatum.](bilder/abb-22.png)

*Abb. 22: Gespeicherte Person Franz mit gültigem Schaltjahrdatum.*
