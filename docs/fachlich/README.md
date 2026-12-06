# Fachliche Dokumentation Geschenke-Manager

*KI-Hinweis: Erstellt durch Backend mit Unterstützung von Claude Code (Anthropic).*

Stand: Dezember 2026, main `b9df0bf`, Anforderungskatalog Version 1.3. Die Abweichungen vom Katalog 1.2 sind mit Version 1.3 übernommen (Abschnitt 6).

Den genauen Wortlaut enthält der [Anforderungskatalog](../anforderungen/README.md): IDs wie E9.1 in [Teil A](../anforderungen/anforderungen.md), QZ in [Teil B](../anforderungen/qualitaetsziele.md), ENT in [Teil C](../anforderungen/entwurfsentscheidungen.md), die Auslegung der Aufgabenstellung in [Teil D](../anforderungen/auslegung.md). Die API (Programmierschnittstelle) beschreibt [`openapi.yaml`](../api/openapi.yaml).

## 1 Fachliche Begriffe

Person, Anlass, Geschenkidee, Geschenk, vergangenes Geschenk, Tag und Reaktion sind in [Begriffe und Zustände](../anforderungen/begriffe.md) festgelegt. Dazu kommen:

- **Aufgabe**: Schritt bis zum fertigen Geschenk, Standardaufgabe „Besorgen“.
- **Benachrichtigung**: in der Anwendung erzeugte Meldung vor einem Geburtstag oder vor Weihnachten.
- **Teilen-Link**: öffentlicher Link ohne Anmeldung auf einen festen Stand ausgewählter Geschenkideen.
- **Vorschlag**: automatisch erzeugte Geschenkidee aus einem mitgelieferten Katalog.

## 2 Fachliche Konzepte

### 2.1 Person

Eine Person hat Name und Beziehung als Pflichtangaben, dazu optional Geburtstag (auch ohne Jahr) und Notiz (E1.1). Der Geburtstag wird in Tag, Monat und Jahr getrennt gespeichert (ENT-02). Daraus berechnet das Backend bei jedem Abruf Alter und nächsten Geburtstag nach Wiener Zeit. Jeder Eintrag gehört genau einer Person, die sich nicht ändern lässt. Jedes Konto sieht nur seine eigenen Personen (R.4, QZ-08).

### 2.2 Anlass

Ein Anlass ist ein Datensatz mit Datum, jährlich oder einmalig (ENT-03). Jedes Konto hat zwei feste Anlässe, die sich weder ändern noch löschen lassen (E3.1):

- **Geburtstag**: Das Datum kommt je Person aus ihrem Geburtsdatum.
- **Weihnachten**: 24.12.

Eigene Anlässe haben Name, Datum und Wiederholung (E3.2). Personen werden Anlässen zugewiesen (E3.3, E3.4). Die Zuweisung bestimmt, für wen Benachrichtigungen entstehen. Sie ist keine Voraussetzung, um ein Geschenk für einen Anlass zu planen.

### 2.3 Zustände eines Geschenks

Geschenkidee, Geschenk und vergangenes Geschenk sind ein einziger Datensatz (ENT-01). Gespeichert wird nur die Phase Idee, Geschenk oder verschenkt. „In Arbeit“ und „fertig“ (mindestens eine Aufgabe, alle erledigt) leitet das Backend bei jedem Lesen aus den Aufgaben ab, damit kein zweiter, widersprüchlicher Zustand entsteht.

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

An der Geschenkidee werden Aufgaben nur angelegt, abgehakt wird erst am Geschenk (E4.2). Ein vergangenes Geschenk nimmt keine Aufgaben mehr an und wechselt den Zustand nicht mehr. Titel, Datum und Reaktion bleiben änderbar.

## 3 Prozesse

| Prozess | Ablauf | Anforderungen |
| --- | --- | --- |
| Idee erfassen | Titel und Person genügen. Text, Link, Bild und „geplant für“ sind optional. Die Idee erhält die Aufgabe „Besorgen“. Bilder verkleinert das Backend (ENT-06). | E8.1, E8.2, E4.1, ENT-06 |
| Umwandeln | Ein Schritt: Anlass festlegen. Das Datum ergibt sich aus dem nächsten Vorkommen des Anlasses. Die Aufgaben bleiben erhalten. | E9.1, E4.2 |
| Verschenken | Aus Idee oder Geschenk mit dem tatsächlichen Datum (höchstens heute), optional mit Reaktion. Vergangene Geschenke lassen sich auch direkt erfassen. | E2.1, E2.2, E12.4 |
| Teilen | Personen wählen, das Backend speichert einen festen Stand (Snapshot) ihrer Geschenkideen. Personen ohne Idee fallen weg, ganz ohne Idee wird das Teilen abgelehnt. Personen erscheinen nur als „Person 1“, „Person 2“ … Der Link ist ohne Anmeldung lesbar und nicht erratbar. | E10.1, E10.2, ENT-10 |
| Benachrichtigen | Ein täglicher Lauf, der Start des Backends und jeder Abruf erzeugen fällige Meldungen (Termine in Abschnitt 4), ohne Doppelte. Ungelesene sind erkennbar und lassen sich als gelesen markieren. | E6.1, E6.2, E6.5, E6.6, E7.1, ENT-04 |
| Vorschläge erzeugen | Beim Öffnen werden die Einträge und Interessen-Tags der Person mit einem festen Stichwortkatalog abgeglichen, ohne KI. Höchstens zehn erscheinen mit Begründung. Ohne passende Einträge oder Tags gibt es keine. Ausgewählte werden in einem Schritt Geschenkideen. | E12.1, E12.2, E12.5, E12.8, E12.9, ENT-05 |

## 4 Geschäftsregeln

**Datum und Anlass**

- Kein Anlass ohne Datum (ENT-01, Invariante I1). Für den Anlass Geburtstag braucht die Person ein Geburtsdatum. Ihr Geburtstag lässt sich nicht entfernen, solange ein Geschenk für ihn geplant ist. Wird er entfernt, verlieren ihre Ideen für den Geburtstag „geplant für“.
- Geplante Einträge speichern kein eigenes Datum, es wird aus dem Anlass berechnet (I2).
- Ein Geschenk hat immer einen Anlass (I3). Ein einmaliger Anlass in der Vergangenheit lässt sich nicht mehr für ein Geschenk wählen. Er behält seine Geschenke, sie haben dann kein Datum mehr.
- Zurück zur Idee löst den Anlass und setzt alle Aufgaben wieder auf offen. Ohne Aufgabe erhält die Idee „Besorgen“ (E9.2).
- Ein vergangenes Geschenk hat ein Datum von höchstens heute. Einen Anlass braucht es nicht.
- „Heute“ gilt nach Wiener Zeit. Ein Geburtstag am 29.02. gilt in Jahren ohne Schalttag am 28.02. (Teil D).

**Löschregeln**

- Person löschen entfernt alle ihre Einträge samt Aufgaben, Zuweisungen, Benachrichtigungen und jeden Teilen-Link, in dem sie vorkommt (E1.2, QZ-06).
- Eigenen Anlass löschen: Geschenke werden wieder Geschenkideen, Ideen verlieren „geplant für“, vergangene Geschenke behalten den Namen des Anlasses.
- Eintrag löschen entfernt ihn auch aus allen Teilen-Links.
- Konto löschen entfernt alle Daten einschließlich Bilder und Teilen-Links und beendet alle Sitzungen (R.7, QZ-11). Ein gelöschtes Testkonto entsteht beim nächsten Neustart leer wieder.

**Benachrichtigungen**

- Geburtstag: ab 30 Tagen vorher bis einschließlich zum Tag selbst, nur für Personen, die dem Geburtstag zugewiesen sind (E6.2).
- Weihnachten: je eine Meldung am 01., 08., 15. und 22.12., sichtbar bis zur nächsten. Vor dem 1. Dezember gibt es keine (E7.1). Ohne zugewiesene Person entsteht keine Meldung.
- Der Lauf geschieht täglich um 00:05 Uhr Wiener Zeit. Nach dem Termin verschwindet eine Meldung, auch wenn sie ungelesen ist.
- Jede Meldung zeigt je Person ihren besten Stand, bei fehlender Idee „keine Idee“ (E6.6). Ideen stehen immer darin, Geschenke nur für diesen Anlass, vergangene Geschenke nur für diesen Anlass und seit dem vorherigen Termin.
- Entfällt der Grund (Person abgewählt, Geburtstag geändert), wird die Meldung beim nächsten Abruf gelöscht.

**Teilen und Vorschläge**

- Im Teilen-Link stehen je Idee nur Titel, Link, Bild und Name des Anlasses, auch eines eigenen. Namen von Personen oder Konto, Notizen, Beschreibungen, Aufgaben und Reaktionen stehen nie darin (E10.2).
- Bei Vorschlägen zählen Einträge der Person stärker als ihre Interessen-Tags. Reaktion 4–5 verstärkt, 2 schwächt ab, 1 liefert keinen Beitrag (E12.5). Bereits vorhandene Titel werden nicht vorgeschlagen (E12.9).

## 5 Umsetzungsstand

Die [Testzuordnung](../test/testzuordnung.md) ordnet jede Anforderung ihren Tests zu. Alle MUST sind belegt, fünf davon mit Nachweis außerhalb der Backend-Tests (siehe Testzuordnung). Abweichungen vom Katalog stehen unten.

## 6 Abweichungen vom Katalog

Keine offenen Abweichungen vom Katalog 1.3. Drei Abweichungen vom Katalog 1.2 hat das Team mit Version 1.3 übernommen ([Änderungshistorie](../anforderungen/README.md)):

- **ENT-06**: Der Katalog 1.2 nannte eine maximale Breite von 1600 Pixeln. Der Code begrenzt die längste Seite auf 1600 Pixel, auch im Hochformat (GiftImageTest).
- **E3.6**: Der Katalog 1.2 nannte als Vorbelegung neuer Personen Weihnachten und Geburtstag ohne Bedingung. Der Code weist den Geburtstag nur mit Geburtsdatum zu, weil kein Anlass ohne Datum bestehen darf (I1, CreatePersonTest).
- **R.10**: Der Katalog 1.2 verlangte Skripte zum Export und Import von Testdaten. Sie sind nicht umgesetzt, R.10 ist gestrichen.
