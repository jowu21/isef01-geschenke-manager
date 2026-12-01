# Fachliche Dokumentation Geschenke-Manager

*KI-Hinweis: Erstellt durch Backend mit Unterstützung von Claude Code (Anthropic).*

Stand: Dezember 2026, main `b9df0bf`, Anforderungskatalog Version 1.2. **Erste Fassung.** Das Dokument wird nach Erscheinen von Katalog 1.3 abgeglichen.

Diese Dokumentation fasst die Fachlichkeit zusammen und verweist für den genauen Wortlaut auf den [Anforderungskatalog](../anforderungen/README.md). Kennungen (IDs) wie E9.1 stehen dort in [Teil A](../anforderungen/anforderungen.md). Qualitätsziele (QZ) stehen in [Teil B](../anforderungen/qualitaetsziele.md), Entwurfsentscheidungen (ENT) in [Teil C](../anforderungen/entwurfsentscheidungen.md). Die Schnittstelle (API, Application Programming Interface) beschreibt [`openapi.yaml`](../api/openapi.yaml). Die Prioritäten folgen MoSCoW (Must, Should, Could, Won't: muss, sollte, könnte, diesmal nicht).

## 1 Fachliche Begriffe

Person, Anlass, Geschenkidee, Geschenk, vergangenes Geschenk, Tag und Reaktion sind in [Begriffe und Zustände](../anforderungen/begriffe.md) festgelegt. Dazu kommen:

- **Aufgabe**: Schritt bis zum fertigen Geschenk, Standardaufgabe „Besorgen“.
- **Benachrichtigung**: in der Anwendung erzeugte Meldung vor einem Geburtstag oder vor Weihnachten.
- **Teilen-Link**: öffentlicher Link ohne Anmeldung auf einen festen Stand ausgewählter Geschenkideen.
- **Vorschlag**: automatisch erzeugte Geschenkidee aus einem mitgelieferten Katalog.

Wie Thema E gelesen wird, wo der Wortlaut Spielraum lässt, steht in [Teil D: Auslegung](../anforderungen/auslegung.md).

## 2 Fachliche Konzepte

### 2.1 Person

Eine Person hat Name und Beziehung als Pflichtangaben, dazu optional Geburtstag (auch ohne Jahr) und Notiz (E1.1). Der Geburtstag wird in Tag, Monat und Jahr getrennt gespeichert (ENT-02). Daraus berechnet das Backend bei jedem Abruf Alter und nächsten Geburtstag nach Wiener Zeit. Jeder Eintrag gehört genau einer Person. Jedes Konto sieht nur seine eigenen Personen (R.4, QZ-08).

### 2.2 Anlass

Ein Anlass ist ein Datensatz mit Datum, jährlich oder einmalig (ENT-03). Jedes Konto hat zwei feste Anlässe (E3.1):

- **Geburtstag**: Das Datum kommt je Person aus ihrem Geburtsdatum.
- **Weihnachten**: 24.12.

Eigene Anlässe haben Name, Datum und Wiederholung (E3.2). Personen werden Anlässen zugewiesen (E3.3, E3.4). Die Zuweisung bestimmt, für wen Benachrichtigungen entstehen. Sie ist keine Voraussetzung, um ein Geschenk für einen Anlass zu planen.

### 2.3 Zustände eines Geschenks

Geschenkidee, Geschenk und vergangenes Geschenk sind ein einziger Datensatz (ENT-01). Gespeichert wird nur die Phase Idee, Geschenk oder verschenkt. „In Arbeit“ und „fertig“ (mindestens eine Aufgabe, alle erledigt) leitet das Backend bei jedem Lesen aus den Aufgaben ab, damit kein zweiter, widersprüchlicher Zustand entsteht. Das Diagramm im Katalog ist [`zustaende.svg`](../anforderungen/zustaende.svg).

```mermaid
stateDiagram-v2
    state "Geschenkidee" as Idee
    state "Geschenk" as Geschenk {
        state "in Arbeit" as Arbeit
        state "fertig" as Fertig
        [*] --> Arbeit
        Arbeit --> Fertig : alle Aufgaben erledigt
        Fertig --> Arbeit : Aufgabe offen oder neu
    }
    state "vergangenes Geschenk" as Vergangen
    [*] --> Idee : Idee erfassen
    [*] --> Vergangen : direkt erfassen (E2.1)
    Idee --> Geschenk : umwandeln, Anlass festlegen (E9.1)
    Geschenk --> Idee : zurück zur Idee (E9.2)
    Idee --> Vergangen : verschenken (E2.2)
    Geschenk --> Vergangen : verschenken (E2.2)
    Vergangen --> [*]
```

An der Geschenkidee werden Aufgaben nur angelegt, abgehakt wird erst am Geschenk (E4.2). Ein vergangenes Geschenk ist abgeschlossen. Es lässt sich nicht noch einmal verschenken und nimmt keine Aufgaben mehr an.

## 3 Prozesse

| Prozess | Ablauf | Anforderungen |
| --- | --- | --- |
| Idee erfassen | Titel und Person genügen. Text, Link und Bild sind optional, „geplant für“ ebenso. Die Idee erhält die Aufgabe „Besorgen“. Bilder bis 15 MB in den Formaten JPEG (Joint Photographic Experts Group), PNG (Portable Network Graphics), dem Bildformat WebP und HEIC (High Efficiency Image Container) wandelt das Backend in WebP um. | E8.1, E8.2, E4.1, ENT-06 |
| Umwandeln | Ein Schritt: Anlass festlegen. Das Datum ergibt sich aus dem nächsten Vorkommen des Anlasses. Die Aufgaben bleiben erhalten. | E9.1, E4.2 |
| Verschenken | Aus Idee oder Geschenk mit dem tatsächlichen Datum (höchstens heute), optional mit Reaktion. Vergangene Geschenke lassen sich auch direkt erfassen. | E2.1, E2.2, E12.4 |
| Teilen | Personen wählen, das Backend speichert einen festen Stand (Snapshot) ihrer Geschenkideen. Personen erscheinen nur als „Person 1“, „Person 2“ … Der Link ist ohne Anmeldung lesbar und nicht erratbar. | E10.1, E10.2, ENT-10 |
| Benachrichtigen | Ein täglicher Lauf, der Start des Backends und jeder Abruf erzeugen fällige Meldungen (Termine in Abschnitt 4), ohne Doppelte. Ungelesene sind erkennbar und lassen sich als gelesen markieren. | E6.1, E6.2, E6.5, E6.6, E7.1, ENT-04 |
| Vorschläge erzeugen | Beim Öffnen werden die Einträge und Interessen-Tags der Person mit einem festen Stichwortkatalog abgeglichen, ohne künstliche Intelligenz (KI). Die besten zehn erscheinen mit Begründung. Ausgewählte werden in einem Schritt Geschenkideen. | E12.1, E12.2, E12.5, E12.8, E12.9, ENT-05 |

## 4 Geschäftsregeln

**Datum und Anlass**

- Kein Anlass ohne Datum (ENT-01, Invariante I1). Für den Anlass Geburtstag braucht die Person ein Geburtsdatum. Ihr Geburtstag lässt sich nicht entfernen, solange ein Geschenk für ihn geplant ist.
- Geplante Einträge speichern kein eigenes Datum, es wird aus dem Anlass berechnet (I2).
- Ein Geschenk hat immer einen Anlass (I3). Ein einmaliger Anlass in der Vergangenheit lässt sich nicht mehr für ein Geschenk wählen.
- Zurück zur Idee löst den Anlass und setzt alle Aufgaben wieder auf offen. Ohne Aufgabe erhält die Idee „Besorgen“ (E9.2).
- Ein vergangenes Geschenk hat ein Datum von höchstens heute. Einen Anlass braucht es nicht.
- „Heute“ gilt nach Wiener Zeit. Ein Geburtstag am 29.02. gilt in Jahren ohne Schalttag am 28.02. (Teil D).

**Löschregeln**

- Person löschen entfernt alle ihre Einträge samt Aufgaben, Zuweisungen, Benachrichtigungen und jeden Teilen-Link, in dem sie vorkommt (E1.2, QZ-06).
- Eigenen Anlass löschen: Geschenke werden wieder Geschenkideen, Ideen verlieren „geplant für“, vergangene Geschenke behalten den Namen des Anlasses. Feste Anlässe lassen sich nicht löschen.
- Eintrag löschen entfernt ihn auch aus allen Teilen-Links.
- Konto löschen entfernt alle Daten einschließlich Bilder und Teilen-Links und beendet alle Sitzungen (R.7, QZ-11).

**Termine der Benachrichtigungen**

- Geburtstag: ab 30 Tagen vorher bis einschließlich zum Tag selbst, nur für Personen, die dem Geburtstag zugewiesen sind (E6.2).
- Weihnachten: je eine Meldung am 01., 08., 15. und 22.12., sichtbar bis zur nächsten. Vor dem 1. Dezember gibt es keine (E7.1). Ohne zugewiesene Person entsteht keine Meldung.
- Der Lauf geschieht täglich um 00:05 Uhr Wiener Zeit. Nach dem Termin verschwindet eine Meldung, auch wenn sie ungelesen ist.
- Jede Meldung zeigt die Einträge der Person und ihren besten Stand, bei Weihnachten auch „keine Idee“ (E6.6).
- Entfällt der Grund (Person abgewählt, Geburtstag geändert), wird die Meldung beim nächsten Lauf gelöscht.

**Teilen und Vorschläge**

- Im Teilen-Link stehen nie Notizen, Beschreibungen, Aufgaben, Reaktionen oder Namen (E10.2).
- Bei Vorschlägen zählen Einträge der Person stärker als ihre Interessen-Tags. Reaktion 4–5 verstärkt, 2 schwächt ab, 1 liefert keinen Beitrag (E12.5). Bereits vorhandene Titel werden nicht vorgeschlagen (E12.9).

## 5 Umsetzungsstand

Belegt durch automatisierte Tests des Backends unter [`backend/src/test/java/geschenkemanager/`](../../backend/src/test/java/geschenkemanager/). Testnamen und Anzeigenamen nennen meist die Anforderungs-ID, die Zuordnung steht in der Tabelle. „Umgesetzt“ heißt: Die API erfüllt die Anforderung, ein Test belegt es.

**MUST**

| ID | Stand | Testklasse |
| --- | --- | --- |
| E1.1 | umgesetzt | CreatePersonTest, UpdatePersonTest |
| E1.2 | umgesetzt | DeletePersonTest, PersonGiftRulesTest, ShareDeletionTest |
| E2.1 | umgesetzt | CreateGiftTest |
| E2.2 | umgesetzt | GiveGiftTest |
| E3.1 | umgesetzt | FixedOccasionsTest |
| E3.2 | umgesetzt | CreateOccasionTest, UpdateOccasionTest, DeleteOccasionTest |
| E3.3 | umgesetzt | FixedOccasionsTest, OccasionPersonsTest |
| E4.1 | umgesetzt | CreateGiftTest, UpdateGiftTest |
| E4.2 | umgesetzt | TasksTest, ConvertGiftTest |
| E5.1 | umgesetzt | ReadGiftsTest |
| E6.1 | umgesetzt | NotificationListTest, NotificationSchedulerTest |
| E6.2 | umgesetzt | BirthdayNotificationTest, NotificationSchedulerTest |
| E7.1 | umgesetzt | ChristmasNotificationTest, NotificationSchedulerTest |
| E8.1 | Backend umgesetzt | CreateGiftTest (Pflichtfelder). Schnelligkeit (QZ-02): Nachweis Frontend/Abnahme (Testabschlussbericht) |
| E8.2 | umgesetzt | CreateGiftTest, GiftImageTest |
| E9.1 | umgesetzt | ConvertGiftTest |
| E10.1 | umgesetzt | CreateShareTest |
| E10.2 | umgesetzt | PublicShareTest, ShareImageTest |
| E11.1 | Backend umgesetzt | GiftListTest (Daten der Gesamtliste). Ansicht: Nachweis Frontend/Abnahme (Testabschlussbericht) |
| E12.1 | umgesetzt | SuggestionsTest |
| E12.2 | umgesetzt | AcceptSuggestionsTest |
| R.4 | umgesetzt | LoginTest, SessionTest, PersonDataSeparationTest |
| R.5 | umgesetzt | über QZ-06, QZ-08, QZ-09, QZ-11, z. B. DeleteAccountTest, PasswordEncoderTest, LoginLockoutTest |
| R.7 | umgesetzt | DeleteAccountTest, DeleteAccountImagesTest |
| R.1, R.2, R.6, R.11 | Nachweis Frontend/Abnahme (Testabschlussbericht) | – |

**SHOULD**

| ID | Stand | Testklasse |
| --- | --- | --- |
| E3.6 | umgesetzt (Abweichung siehe unten) | CreatePersonTest |
| E6.5 | umgesetzt | ReadNotificationTest |
| E6.6 | umgesetzt | NotificationEntriesTest |
| E12.3 | umgesetzt (Personen und Einträge) | TagsTest |
| E12.4 | umgesetzt | CreateGiftTest, GiveGiftTest, UpdateGiftTest |
| E12.5 | umgesetzt | SuggestionsTest |
| E12.8 | umgesetzt | SuggestionsTest |
| E12.9 | umgesetzt | SuggestionsTest, AcceptSuggestionsTest, AcceptSuggestionsConcurrencyTest |
| R.9 | Nachweis Frontend/Abnahme (Testabschlussbericht) | – |
| R.10 | nicht umgesetzt, Streichung beantragt (Katalog 1.3) | – |

**COULD und WON'T zusammengefasst**

Von den 20 COULD-Anforderungen sind im Backend umgesetzt: E3.4 Personen eigenen Anlässen zuweisen (OccasionPersonsTest, UpdateOccasionTest) und E9.2 Rückweg zur Geschenkidee (RevertGiftTest). Teilweise umgesetzt ist E1.3: Das Alter wird berechnet (AgeTest), Altersgruppen gibt es nicht. E4.4 lehnt das Backend ausdrücklich ab (TasksTest). Die übrigen COULD sind nicht umgesetzt. Die zwölf WON'T-Anforderungen (W.1–W.12) sind bewusst nicht umgesetzt.

## Abweichungen und offene Punkte

- **ENT-06**: Der Katalog 1.2 nennt eine maximale Breite von 1600 Pixeln. Der Code begrenzt die längste Seite auf 1600 Pixel (GiftImageTest). Die Angleichung ist für Katalog 1.3 beantragt.
- **E3.6**: Der Katalog nennt als Vorbelegung neuer Personen Weihnachten und Geburtstag ohne Bedingung. Der Code weist den Geburtstag nur mit Geburtsdatum zu, weil kein Anlass ohne Datum bestehen darf (I1).
