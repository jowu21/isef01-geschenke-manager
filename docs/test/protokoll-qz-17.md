# QZ-17 – Termingerechte Benachrichtigungen

## Allgemeine Angaben

| Merkmal | Beschreibung |
| --- | --- |
| Projekt | Geschenke-Manager |
| Testdatum | 03.12.2026 |
| Ausführende Person | Senta Schlegel |
| Testumgebung | Projektserver und GitHub Actions (Backend #32, Pull Request #20) |
| Testkonto | Demo-Konto |
| Testmethode | Manuelle funktionale Prüfung und automatisierte Backend-Tests |
| Testumfang | QZ-17 – Zuverlässigkeit |

## Prüfprotokoll

| Feld | Dokumentation |
| --- | --- |
| Qualitätsziel-ID | QZ-17 |
| Anforderungsbezug | E6.2 / E7.1 / ENT-04 |
| Ausgangslage | Demo-Konto mit Personen und Geburtstagen; automatisierte Integrationstests mit simulierter Zeit. |
| Testschritte | Geburtstag von Franz auf 03.01. und danach 02.01. setzen; Benachrichtigungen prüfen. Weihnachtsübersicht öffnen. Automatisierte Termin-, Zeitzonen- und Scheduler-Tests im CI auswerten. |
| Soll-Ergebnis | Keine Meldung bei 31 Tagen, Meldung bei 30 Tagen. Monats-/Jahreswechsel, 29.02. (Ersatztermin 28.02.), Europe/Vienna sowie Weihnachten ab 01.12. und wöchentlich korrekt; relevante CI-Tests erfolgreich. |
| Ist-Ergebnis | Bei 31 Tagen keine Meldung für Franz, bei 30 Tagen korrekte Meldung für 02.01.2027. Weihnachtsübersicht für 24.12. sichtbar. Alle 31 relevanten automatisierten Tests erfolgreich. |
| Status | Bestanden für den dokumentierten Backend-CI-Lauf und die manuellen Prüffälle |
| Datum | 03.12.2026 |
| Ausführende Person | Senta Schlegel (manuelle Prüfung) |
| Nachweis | Abb. 4–10 im Anhang; CI-Protokoll 1_Bauen und testen.txt |

Die manuelle Sichtprüfung belegt weder den exakten Startzeitpunkt noch die wöchentliche Wiederholung. Diese werden durch automatisierte Tests abgedeckt.

## 3. Automatisierte Testabdeckung – QZ-17

| Testklasse / Methode | Geprüfter Sachverhalt |
| --- | --- |
| BirthdayNotificationTest<br>windowIsThirtyDays | 30-/31-Tage-Grenze über Monats- und Jahreswechsel sowie Februar. |
| BirthdayNotificationTest<br>leapDayBirthday | 29.02.2028 bzw. 28.02.2027; korrekter Beginn des Erinnerungsfensters. |
| BirthdayNotificationTest<br>viennaNotUtc; ClockTest | Wiener Datum statt UTC, Sommer-/Winterzeit; Clock-Bean Europe/Vienna. |
| NextBirthdayTest | Nächster Geburtstag über Jahreswechsel; Schaltjahr, Nicht-Schaltjahr und Wiener Datum. |
| ChristmasNotificationTest<br>startsOnFirstDecemberVienna; weeklyReplacesAndIsUnreadAgain; catchUpCreatesOnlyLatest; visibleUntilChristmasEve | Beginn 01.12. um Mitternacht Wiener Zeit; Ersatz der Meldung am 08.12.; Nachholregel und Ende nach Heiligabend. |
| NotificationSchedulerTest | Täglicher Cron-Lauf um 00:05 Wiener Zeit (Sommer/Winter); Erzeugung ohne Abruf für alle Konten, keine Duplikate; Weihnachtslauf am 15.12. |

## 4. Ergebnisse des CI-Laufs

GitHub Actions – Backend #32, Pull Request #20, 03.12.2026. Job „Bauen und testen“, Maven verify.

| Testklasse | Tests \| Fehler / Fehlschläge / übersprungen |
| --- | --- |
| ClockTest | 1 \| 0 / 0 / 0 |
| BirthdayNotificationTest | 10 \| 0 / 0 / 0 |
| ChristmasNotificationTest | 5 \| 0 / 0 / 0 |
| NotificationSchedulerTest | 4 \| 0 / 0 / 0 |
| NextBirthdayTest | 11 \| 0 / 0 / 0 |
| Summe relevant | 31 \| 0 / 0 / 0 |
| Backend gesamt | 615 \| 0 / 0 / 0 |

Die zweite Spalte enthält die Testanzahl sowie Fehler / Fehlschläge / übersprungene Tests. Quelle: 1_Bauen und testen.txt, BUILD SUCCESS um 11:44:03 UTC.

Der separate Frontend-Workflow #11 scheiterte beim Trivy-Sicherheitsscan, nicht beim Frontend-Build. Dieser Befund ist nicht Bestandteil der zeitbezogenen Backend-Prüfung. Eine insgesamt grüne CI-Pipeline wird daher nicht behauptet. Nach späteren Änderungen sind die relevanten Tests erneut auszuführen.

## Zusammenfassung und Fazit

| Qualitätsziel | Testergebnis |
| --- | --- |
| QZ-17 | Bestanden für den dokumentierten Stand; 31 relevante Tests erfolgreich. |

## Screenshotnachweise

![Abb. 4: Geburtstag 03.01.](qz-screenshotnachweise/protokoll-qz-17/abb-04.png)

*Abb. 4: Geburtstag 03.01.*

![Abb. 5: Keine Meldung für Franz bei 31 Tagen.](qz-screenshotnachweise/protokoll-qz-17/abb-05.png)

*Abb. 5: Keine Meldung für Franz bei 31 Tagen.*

![Abb. 6: Geburtstag 02.01.](qz-screenshotnachweise/protokoll-qz-17/abb-06.png)

*Abb. 6: Geburtstag 02.01.*

![Abb. 7: Franz – in 30 Tagen.](qz-screenshotnachweise/protokoll-qz-17/abb-07.png)

*Abb. 7: Franz – in 30 Tagen.*

![Abb. 8: Weihnachtsübersicht am 03.12.2026.](qz-screenshotnachweise/protokoll-qz-17/abb-08.png)

*Abb. 8: Weihnachtsübersicht am 03.12.2026.*

![Abb. 9: Backend-Workflow #32 erfolgreich.](qz-screenshotnachweise/protokoll-qz-17/abb-09.png)

*Abb. 9: Backend-Workflow #32 erfolgreich.*

![Abb. 10: Maven BUILD SUCCESS.](qz-screenshotnachweise/protokoll-qz-17/abb-10.png)

*Abb. 10: Maven BUILD SUCCESS.*
