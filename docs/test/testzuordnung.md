# Testzuordnung Backend: Anforderung → Testfall → Ergebnis

*KI-Hinweis: Erstellt durch Backend mit Unterstützung von Claude Code (Anthropic).*

Stand: 30.11.2026, Commit `b9df0bf`. Ergebnis aus dem CI-Lauf [46509784276](https://github.com/jowu21/isef01-geschenke-manager/actions/runs/46509784276) (Workflow „Backend“, `./mvnw verify`).

Erzeugt aus den Anzeigenamen (`@DisplayName`) der Tests: Jeder Test nennt die Anforderungen, die er prüft. Die einzelnen Testfälle stehen in [testfaelle.md](testfaelle.md).

**Ergebnis gesamt:** 615 Testausführungen, 0 Fehlschläge, 0 Fehler, 0 übersprungen (470 Testmethoden in 62 Testklassen, parametrisierte Tests zählen je Fall).

Spalten: **Tests** = Anzahl Testmethoden, die die ID nennen. **Ergebnis** = alle betroffenen Testklassen im CI-Lauf ohne Fehlschlag. „–“ = kein automatisierter Backend-Test, Nachweis siehe Spalte.


## MUST

| ID | Prio | Tests | Testklassen | Ergebnis | Nachweis / Hinweis |
| --- | --- | --- | --- | --- | --- |
| E1.1 | MUST | 20 | CreatePersonTest, UpdatePersonTest | bestanden |  |
| E1.2 | MUST | 5 | DeleteGiftTest, DeletePersonTest, PersonGiftRulesTest | bestanden |  |
| E2.1 | MUST | 1 | CreateGiftTest | bestanden |  |
| E2.2 | MUST | 1 | GiveGiftTest | bestanden |  |
| E3.1 | MUST | 6 | AccountSeedTest, FixedOccasionsTest | bestanden |  |
| E3.2 | MUST | 4 | CreateOccasionTest, DeleteOccasionTest, UpdateOccasionTest | bestanden |  |
| E3.3 | MUST | 8 | CreatePersonTest, FixedOccasionsTest, OccasionPersonsTest, UpdatePersonTest | bestanden |  |
| E4.1 | MUST | 4 | CreateGiftTest, UpdateGiftTest | bestanden |  |
| E4.2 | MUST | 3 | ConvertGiftTest, TasksTest | bestanden |  |
| E5.1 | MUST | 1 | ReadGiftsTest | bestanden |  |
| E6.1 | MUST | 5 | NotificationListTest, NotificationSchedulerTest | bestanden | Testklassen ohne ID im Namen, zugeordnet über die Klasse |
| E6.2 | MUST | 2 | BirthdayNotificationTest, NotificationSchedulerTest | bestanden |  |
| E7.1 | MUST | 4 | ChristmasNotificationTest, NotificationSchedulerTest | bestanden |  |
| E8.1 | MUST | 2 | CreateGiftTest | bestanden |  |
| E8.2 | MUST | 4 | CreateGiftTest, GiftImageTest, UpdateGiftTest | bestanden |  |
| E9.1 | MUST | 2 | ConvertGiftTest, UpdateGiftTest | bestanden |  |
| E10.1 | MUST | 1 | CreateShareTest | bestanden |  |
| E10.2 | MUST | 2 | PublicShareTest, ShareImageTest | bestanden |  |
| E11.1 | MUST | 1 | GiftListTest | bestanden |  |
| E12.1 | MUST | 1 | SuggestionsTest | bestanden |  |
| E12.2 | MUST | 1 | AcceptSuggestionsTest | bestanden |  |
| R.1 | MUST | – | – | – | Abnahme und QZ-03 bis QZ-05 (Projektleitung) |
| R.2 | MUST | – | – | – | QZ-07, Aufruf von außen (Frontend) |
| R.4 | MUST | 18 | AccountSeedTest, CreatePersonTest, DeletePersonTest, FixedOccasionsTest, LoginTest, ReadPersonTest, SessionTest, UpdatePersonTest | bestanden |  |
| R.5 | MUST | – | – | – | über QZ-06, QZ-08, QZ-09, QZ-11 (siehe unten) |
| R.6 | MUST | – | – | – | Rechtsseiten am Server, [QZ-11](qz-11-datensparsamkeit.md) |
| R.7 | MUST | 4 | DeleteAccountTest, SessionTest | bestanden |  |
| R.11 | MUST | – | – | – | QZ-16, [Dokumentenreview](qz-16-dokumentenreview-projektleitung.md) |

## SHOULD

| ID | Prio | Tests | Testklassen | Ergebnis | Nachweis / Hinweis |
| --- | --- | --- | --- | --- | --- |
| E3.6 | SHOULD | 2 | CreatePersonTest | bestanden |  |
| E6.5 | SHOULD | 1 | ReadNotificationTest | bestanden |  |
| E6.6 | SHOULD | 2 | NotificationEntriesTest | bestanden | Testklasse ohne ID im Namen, zugeordnet über die Klasse |
| E12.3 | SHOULD | 3 | TagsTest | bestanden |  |
| E12.4 | SHOULD | 2 | CreateGiftTest, UpdateGiftTest | bestanden |  |
| E12.5 | SHOULD | 3 | SuggestionsTest | bestanden |  |
| E12.8 | SHOULD | 1 | SuggestionsTest | bestanden |  |
| E12.9 | SHOULD | 3 | AcceptSuggestionsConcurrencyTest, AcceptSuggestionsTest, SuggestionsTest | bestanden |  |
| R.9 | SHOULD | – | – | – | QZ-05 (Projektleitung) |
| R.10 | SHOULD | – | – | – | nicht umgesetzt, Streichung im Katalog 1.3 beantragt |

## COULD (nur mit Test)

| ID | Prio | Tests | Testklassen | Ergebnis | Nachweis / Hinweis |
| --- | --- | --- | --- | --- | --- |
| E3.4 | COULD | 3 | DeleteOccasionTest, OccasionPersonsTest, UpdateOccasionTest | bestanden | |
| E9.2 | COULD | 1 | RevertGiftTest | bestanden | |

## Qualitätsziele

| ID | Prio | Tests | Testklassen | Ergebnis | Nachweis / Hinweis |
| --- | --- | --- | --- | --- | --- |
| QZ-01 | QZ | – | – | – | diese Tabelle (Backend) und Abnahme je MUST (Projektleitung) |
| QZ-02 | QZ | – | – | – | Projektleitung |
| QZ-03 | QZ | – | – | – | Projektleitung |
| QZ-04 | QZ | – | – | – | Projektleitung |
| QZ-05 | QZ | – | – | – | Projektleitung |
| QZ-06 | QZ | 6 | CreatePersonTest, DeleteGiftTest, DeleteOccasionTest, DeletePersonTest, PersonGiftRulesTest, TagsTest | bestanden | dazu [Wiederherstellungstest](protokoll-qz-06-wiederherstellung.md) |
| QZ-07 | QZ | – | – | – | Frontend |
| QZ-08 | QZ | 33 | AcceptSuggestionsTest, ConvertGiftTest, CreateGiftTest, CreateOccasionTest, CreateShareTest, DeleteAccountTest, DeleteGiftTest, DeleteOccasionTest, FixedOccasionsTest, GiftImageTest, GiftListTest, GiveGiftTest, OccasionPersonsTest, PersonDataSeparationTest, ReadGiftsTest, ReadNotificationTest, RevertGiftTest, SessionTest, SuggestionsTest, TasksTest, UpdateGiftTest | bestanden |  |
| QZ-09 | QZ | 56 | AccountSeedTest, CreatePersonTest, CsrfTest, LoginAddressLockoutTest, LoginLockoutTest, LoginTest, NotFoundAndMethodTest, PasswordEncoderTest, ProxyCookieTest, SessionTest, UntrustedConnectionTest | bestanden | dazu [OWASP-Checkliste](qz-09-owasp-checkliste.md) |
| QZ-10 | QZ | 2 | CreateShareTest, PublicShareEncodedPathTest | bestanden | dazu [Review der Teilen-Ansicht](qz-10-review-teilen-ansicht.md) |
| QZ-11 | QZ | 3 | DeleteAccountImagesTest, DeleteAccountTest | bestanden | dazu [Datensparsamkeit](qz-11-datensparsamkeit.md) |
| QZ-12 | QZ | – | – | – | [Lasttest](protokoll-qz-12-lasttest.md) |
| QZ-13 | QZ | – | – | – | [Bild-Upload am Server](protokoll-qz-13-bild-upload.md) |
| QZ-14 | QZ | – | – | – | [Testabschlussbericht](README.md#4-testabdeckung-und-statische-analyse-qz-14) |
| QZ-15 | QZ | – | – | – | [Testabschlussbericht](README.md#5-reproduzierbarkeit-qz-15) |
| QZ-16 | QZ | – | – | – | [Dokumentenreview](qz-16-dokumentenreview-projektleitung.md) |
| QZ-17 | QZ | 33 | AgeTest, BirthdayNotificationTest, ChristmasNotificationTest, ClockTest, ConvertGiftTest, CreateGiftTest, CreateOccasionTest, CreatePersonTest, FixedOccasionsTest, GiveGiftTest, ListOccasionsTest, NextBirthdayTest, NotificationSchedulerTest, ReadGiftsTest, UpdateGiftTest | bestanden | Frontend (Anzeige); Termine im Backend durch die genannten Tests |

## Weitere IDs in Testnamen

| ID | Tests | Testklassen |
| --- | --- | --- |
| ENT-01 | 11 | AcceptSuggestionsTest, CreateGiftTest, DeleteOccasionTest, RevertGiftTest, TasksTest, UpdateGiftTest |
| ENT-04 | 2 | NotificationListTest, NotificationSchedulerTest |
| ENT-05 | 2 | SuggestionsTest |
| ENT-06 | 4 | GiftImageTest, HeicConversionTest |
| ENT-10 | 3 | CreateShareTest, PublicShareTest, ShareDeletionTest |

## Testprotokoll je Testklasse (CI-Lauf)

| Testklasse | Anzeigename | Ausführungen | Fehlschläge | Fehler | übersprungen |
| --- | --- | --- | --- | --- | --- |
| [ApplicationStartTest](../../backend/src/test/java/geschenkemanager/ApplicationStartTest.java) | Grundgerüst: Start der Anwendung | 1 | 0 | 0 | 0 |
| [AccountSeedTest](../../backend/src/test/java/geschenkemanager/account/AccountSeedTest.java) | Konten: Prüfung der Konten beim Start | 11 | 0 | 0 | 0 |
| [CsrfTest](../../backend/src/test/java/geschenkemanager/account/CsrfTest.java) | CSRF-Schutz | 10 | 0 | 0 | 0 |
| [DeleteAccountImagesTest](../../backend/src/test/java/geschenkemanager/account/DeleteAccountImagesTest.java) | Konto: löschen mit Bildern | 1 | 0 | 0 | 0 |
| [DeleteAccountTest](../../backend/src/test/java/geschenkemanager/account/DeleteAccountTest.java) | Konto: löschen | 4 | 0 | 0 | 0 |
| [LoginAddressLockoutTest](../../backend/src/test/java/geschenkemanager/account/LoginAddressLockoutTest.java) | Anmeldung: Fehlversuchssperre je Client-Adresse | 21 | 0 | 0 | 0 |
| [LoginLockoutTest](../../backend/src/test/java/geschenkemanager/account/LoginLockoutTest.java) | Anmeldung: Fehlversuchssperre je Benutzername | 10 | 0 | 0 | 0 |
| [LoginTest](../../backend/src/test/java/geschenkemanager/account/LoginTest.java) | Anmeldung: Login | 21 | 0 | 0 | 0 |
| [PasswordEncoderTest](../../backend/src/test/java/geschenkemanager/account/PasswordEncoderTest.java) | Konten: Passwort-Hash Argon2id | 1 | 0 | 0 | 0 |
| [ProxyCookieTest](../../backend/src/test/java/geschenkemanager/account/ProxyCookieTest.java) | Anmeldung: Secure-Cookies hinter dem Reverse-Proxy | 5 | 0 | 0 | 0 |
| [SessionTest](../../backend/src/test/java/geschenkemanager/account/SessionTest.java) | Anmeldung: Sitzung, Konto, Abmelden | 10 | 0 | 0 | 0 |
| [UntrustedConnectionTest](../../backend/src/test/java/geschenkemanager/account/UntrustedConnectionTest.java) | Anmeldung: Proxy-Header von einer nicht vertrauten Verbindung werden übergangen | 2 | 0 | 0 | 0 |
| [ClockTest](../../backend/src/test/java/geschenkemanager/common/ClockTest.java) | Grundgerüst: Uhr und Zeitzone Europe/Vienna | 1 | 0 | 0 | 0 |
| [ControlCharacterTest](../../backend/src/test/java/geschenkemanager/common/ControlCharacterTest.java) | Textfelder: Steuerzeichen am Rand und in der Mitte | 20 | 0 | 0 | 0 |
| [MalformedRequestTest](../../backend/src/test/java/geschenkemanager/common/MalformedRequestTest.java) | Fehlerformat: Anfrage nicht lesbar (MALFORMED_REQUEST) | 5 | 0 | 0 | 0 |
| [NotFoundAndMethodTest](../../backend/src/test/java/geschenkemanager/common/NotFoundAndMethodTest.java) | Fehlerformat: Adresse, Methode, unerwarteter Fehler | 3 | 0 | 0 | 0 |
| [ValidationErrorTest](../../backend/src/test/java/geschenkemanager/common/ValidationErrorTest.java) | Fehlerformat: Eingabefehler je Feld (VALIDATION_FAILED) | 9 | 0 | 0 | 0 |
| [OpenApiContractTest](../../backend/src/test/java/geschenkemanager/contract/OpenApiContractTest.java) | Vertrag OpenAPI: openapi.yaml ↔ Endpunkte der Anwendung | 6 | 0 | 0 | 0 |
| [ConvertGiftTest](../../backend/src/test/java/geschenkemanager/gift/ConvertGiftTest.java) | Einträge: Idee umwandeln | 12 | 0 | 0 | 0 |
| [CreateGiftTest](../../backend/src/test/java/geschenkemanager/gift/CreateGiftTest.java) | Einträge: anlegen | 37 | 0 | 0 | 0 |
| [DateBefore1900Test](../../backend/src/test/java/geschenkemanager/gift/DateBefore1900Test.java) | Datumsfelder: Jahr vor 1900 | 5 | 0 | 0 | 0 |
| [DeleteGiftTest](../../backend/src/test/java/geschenkemanager/gift/DeleteGiftTest.java) | Einträge: löschen | 6 | 0 | 0 | 0 |
| [GiftListTest](../../backend/src/test/java/geschenkemanager/gift/GiftListTest.java) | Gesamtliste | 2 | 0 | 0 | 0 |
| [GiveGiftTest](../../backend/src/test/java/geschenkemanager/gift/GiveGiftTest.java) | Einträge: verschenken | 19 | 0 | 0 | 0 |
| [InputEdgeCasesTest](../../backend/src/test/java/geschenkemanager/gift/InputEdgeCasesTest.java) | Einträge und Anlässe: Randfälle der Eingabe | 6 | 0 | 0 | 0 |
| [MalformedIdPathTest](../../backend/src/test/java/geschenkemanager/gift/MalformedIdPathTest.java) | Einträge und Anlässe: keine UUID im Pfad | 1 | 0 | 0 | 0 |
| [ReadGiftsTest](../../backend/src/test/java/geschenkemanager/gift/ReadGiftsTest.java) | Einträge: lesen und Liste | 11 | 0 | 0 | 0 |
| [RevertGiftTest](../../backend/src/test/java/geschenkemanager/gift/RevertGiftTest.java) | Einträge: zurück zur Idee | 6 | 0 | 0 | 0 |
| [TasksTest](../../backend/src/test/java/geschenkemanager/gift/TasksTest.java) | Aufgaben: anlegen, ändern, abhaken, löschen | 26 | 0 | 0 | 0 |
| [UpdateGiftTest](../../backend/src/test/java/geschenkemanager/gift/UpdateGiftTest.java) | Einträge: ändern | 31 | 0 | 0 | 0 |
| [GiftImageTest](../../backend/src/test/java/geschenkemanager/image/GiftImageTest.java) | Bilder: hochladen, abrufen, entfernen | 21 | 0 | 0 | 0 |
| [HeicConversionTest](../../backend/src/test/java/geschenkemanager/image/HeicConversionTest.java) | Vorversuch Bilder: HEIC nach WebP mit libvips | 1 | 0 | 0 | 0 |
| [BirthdayNotificationTest](../../backend/src/test/java/geschenkemanager/notification/BirthdayNotificationTest.java) | Benachrichtigungen: Geburtstag | 10 | 0 | 0 | 0 |
| [ChristmasNotificationTest](../../backend/src/test/java/geschenkemanager/notification/ChristmasNotificationTest.java) | Benachrichtigungen: Weihnachten | 5 | 0 | 0 | 0 |
| [NotificationEntriesTest](../../backend/src/test/java/geschenkemanager/notification/NotificationEntriesTest.java) | Benachrichtigungen: Inhalt und bester Stand | 2 | 0 | 0 | 0 |
| [NotificationListTest](../../backend/src/test/java/geschenkemanager/notification/NotificationListTest.java) | Benachrichtigungen: Liste | 2 | 0 | 0 | 0 |
| [NotificationSchedulerTest](../../backend/src/test/java/geschenkemanager/notification/NotificationSchedulerTest.java) | Benachrichtigungen: täglicher Lauf | 4 | 0 | 0 | 0 |
| [ReadNotificationTest](../../backend/src/test/java/geschenkemanager/notification/ReadNotificationTest.java) | Benachrichtigungen: gelesen und Zähler | 3 | 0 | 0 | 0 |
| [CreateOccasionTest](../../backend/src/test/java/geschenkemanager/occasion/CreateOccasionTest.java) | Anlässe: eigenen Anlass anlegen | 27 | 0 | 0 | 0 |
| [DeleteOccasionTest](../../backend/src/test/java/geschenkemanager/occasion/DeleteOccasionTest.java) | Anlässe: löschen | 9 | 0 | 0 | 0 |
| [FixedOccasionsTest](../../backend/src/test/java/geschenkemanager/occasion/FixedOccasionsTest.java) | Anlässe: feste Anlässe Geburtstag und Weihnachten | 8 | 0 | 0 | 0 |
| [ListOccasionsTest](../../backend/src/test/java/geschenkemanager/occasion/ListOccasionsTest.java) | Anlässe: Liste mit eigenen Anlässen | 2 | 0 | 0 | 0 |
| [OccasionPersonsTest](../../backend/src/test/java/geschenkemanager/occasion/OccasionPersonsTest.java) | Anlässe: Personen zuweisen | 9 | 0 | 0 | 0 |
| [UpdateOccasionTest](../../backend/src/test/java/geschenkemanager/occasion/UpdateOccasionTest.java) | Anlässe: lesen und ändern | 9 | 0 | 0 | 0 |
| [AgeTest](../../backend/src/test/java/geschenkemanager/person/AgeTest.java) | Personen: Alter | 6 | 0 | 0 | 0 |
| [CreatePersonTest](../../backend/src/test/java/geschenkemanager/person/CreatePersonTest.java) | Personen: anlegen | 71 | 0 | 0 | 0 |
| [DeletePersonTest](../../backend/src/test/java/geschenkemanager/person/DeletePersonTest.java) | Personen: löschen | 5 | 0 | 0 | 0 |
| [NextBirthdayTest](../../backend/src/test/java/geschenkemanager/person/NextBirthdayTest.java) | Personen: nächster Geburtstag | 11 | 0 | 0 | 0 |
| [PersonDataSeparationTest](../../backend/src/test/java/geschenkemanager/person/PersonDataSeparationTest.java) | Personen: Datentrennung zwischen zwei Konten (QZ-08) | 8 | 0 | 0 | 0 |
| [PersonGiftRulesTest](../../backend/src/test/java/geschenkemanager/person/PersonGiftRulesTest.java) | Personen: Regeln mit Einträgen | 6 | 0 | 0 | 0 |
| [ReadPersonTest](../../backend/src/test/java/geschenkemanager/person/ReadPersonTest.java) | Personen: lesen | 9 | 0 | 0 | 0 |
| [UpdatePersonTest](../../backend/src/test/java/geschenkemanager/person/UpdatePersonTest.java) | Personen: ändern | 20 | 0 | 0 | 0 |
| [CreateShareTest](../../backend/src/test/java/geschenkemanager/share/CreateShareTest.java) | Teilen: Link anlegen | 8 | 0 | 0 | 0 |
| [PublicShareEncodedPathTest](../../backend/src/test/java/geschenkemanager/share/PublicShareEncodedPathTest.java) | Teilen: öffentliche Ansicht mit kodierter Adresse | 4 | 0 | 0 | 0 |
| [PublicShareRateLimitTest](../../backend/src/test/java/geschenkemanager/share/PublicShareRateLimitTest.java) | Teilen: Begrenzung der Abrufe | 3 | 0 | 0 | 0 |
| [PublicShareTest](../../backend/src/test/java/geschenkemanager/share/PublicShareTest.java) | Teilen: öffentliche Ansicht | 7 | 0 | 0 | 0 |
| [ShareDeletionTest](../../backend/src/test/java/geschenkemanager/share/ShareDeletionTest.java) | Teilen: Löschen von Personen und Einträgen | 3 | 0 | 0 | 0 |
| [ShareImageTest](../../backend/src/test/java/geschenkemanager/share/ShareImageTest.java) | Teilen: Bilder | 5 | 0 | 0 | 0 |
| [AcceptSuggestionsConcurrencyTest](../../backend/src/test/java/geschenkemanager/suggestion/AcceptSuggestionsConcurrencyTest.java) | Vorschläge: gleichzeitig übernehmen | 1 | 0 | 0 | 0 |
| [AcceptSuggestionsTest](../../backend/src/test/java/geschenkemanager/suggestion/AcceptSuggestionsTest.java) | Vorschläge: übernehmen | 9 | 0 | 0 | 0 |
| [SuggestionsTest](../../backend/src/test/java/geschenkemanager/suggestion/SuggestionsTest.java) | Vorschläge: erzeugen | 17 | 0 | 0 | 0 |
| [TagsTest](../../backend/src/test/java/geschenkemanager/tag/TagsTest.java) | Tags | 7 | 0 | 0 | 0 |
