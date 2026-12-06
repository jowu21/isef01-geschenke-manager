# TF-SYS-02 – Pflichtfeldvalidierung bei Geschenkideen

[Zurück zur Übersicht](README.md)

| Feld | Dokumentation |
| --- | --- |
| Testfall-ID | TF-SYS-02 |
| Anforderungsbezug | E8.1 |
| Ausgangslage | Angemeldetes Demo-Konto mit geöffnetem Formular zum Anlegen einer Geschenkidee. |
| Testschritte | Geschenkidee mit einem Link, aber ohne Titel speichern. Geschenkidee mit einem Bild, aber ohne Titel speichern. Anschließend einen Titel manuell eingeben und die Geschenkidee speichern. |
| Soll-Ergebnis | Der Titel wird nicht automatisch aus einem Link oder Bild übernommen. Das Speichern ohne Titel wird verhindert. Mit einem manuell eingegebenen Titel kann die Geschenkidee gespeichert werden. |
| Ist-Ergebnis | Bei fehlendem Titel erscheint ein Browser-Pop-up mit einem entsprechenden Hinweis. Das Speichern ohne Titel wird verhindert. Mit einem manuell eingegebenen Titel funktioniert das Speichern erwartungsgemäß. |
| Status | Bestanden |
| Datum | 03.12.2026 |
| Ausführende Person | Senta Schlegel |
| Nachweis | Screenshots der Validierungsmeldungen im Anhang |

## Screenshotnachweise

Eine rote Markierung des fehlenden Titels wäre eine mögliche Verbesserung der Benutzerfreundlichkeit.

![Abb. 5: Geschenkideenformular ohne Titel, mit hinterlegtem Link.](bilder/abb-05.png)

*Abb. 5: Geschenkideenformular ohne Titel, mit hinterlegtem Link.*

![Abb. 6: Fehlermeldung aufgrund des fehlenden Titels.](bilder/abb-06.png)

*Abb. 6: Fehlermeldung aufgrund des fehlenden Titels.*

![Abb. 7: Geschenkideenformular ohne Titel, mit Bildvorschau.](bilder/abb-07.png)

*Abb. 7: Geschenkideenformular ohne Titel, mit Bildvorschau.*

![Abb. 8: Fehlermeldung trotz hinzugefügtem Bild.](bilder/abb-08.png)

*Abb. 8: Fehlermeldung trotz hinzugefügtem Bild.*

![Abb. 9: Vollständig ausgefüllte Pflichtangaben mit Bild und Link.](bilder/abb-09.png)

*Abb. 9: Vollständig ausgefüllte Pflichtangaben mit Bild und Link.*

![Abb. 10: Gespeicherte Geschenkidee Fußballtrikot für Ben mit Bild und Link.](bilder/abb-10.png)

*Abb. 10: Gespeicherte Geschenkidee Fußballtrikot für Ben mit Bild und Link.*
