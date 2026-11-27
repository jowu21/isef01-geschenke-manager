# Teil A: Anforderungen

*Erstellt durch Backend mit Unterstützung von Claude Code (Anthropic); geprüft und verantwortet durch Backend.*

Gegliedert nach den Hauptanforderungen E1–E12 aus Thema E (sinngemäß wiedergegeben); Quelle jeder Anforderung ist die Hauptanforderung ihres Abschnitts.

## E1 – Personen

Es gibt eine Personenliste mit Geburtstag und weiteren Angaben zur Person.

| ID | Prio | Anforderung |
| --- | --- | --- |
| E1.1 | MUST | Personen anlegen, bearbeiten und löschen; Pflicht sind Name und Beziehung; optional Geburtstag (mit oder ohne Jahr) und eine Notiz für weitere Angaben. |
| E1.2 | MUST | Löschen einer Person entfernt alle zugehörigen Daten (Geschenkideen, Geschenke, vergangene Geschenke, Teilen-Links); keine verwaisten Datensätze. |
| E1.3 | COULD | Alter berechnen (ohne Geburtsjahr „unbekannt“) und Altersgruppe Kind (0–7), Jugendlicher (8–18), Erwachsener (19–65), Senior (ab 66), sonst von Hand. |
| E1.4 | COULD | Beim Löschen einer Person wählen, welche Geschenke mitgelöscht werden; behaltene vergangene Geschenke bewahren den Namen als Text. |
| E1.5 | COULD | Übersichtsseite mit allen Anlässen im Kalender und allen Personen. |

## E2 – Vergangene Geschenke

Vergangene Geschenke lassen sich zu Personen dokumentieren.

| ID | Prio | Anforderung |
| --- | --- | --- |
| E2.1 | MUST | Vergangene Geschenke zu einer Person direkt erfassen (Empfänger, Datum höchstens heute), auch ohne vorherige Geschenkidee. |
| E2.2 | MUST | Ein Geschenk verschenken: Mit dem tatsächlichen Datum (höchstens heute) wird es zum vergangenen Geschenk. |

## E3 – Anlässe

Geburtstag und Weihnachten sind feste Anlässe; weitere Anlässe sollen sich anlegen lassen.

| ID | Prio | Anforderung |
| --- | --- | --- |
| E3.1 | MUST | Feste Anlässe Geburtstag (Datum je Person aus ihrem Geburtstag) und Weihnachten (24.12.). |
| E3.2 | MUST | Eigene Anlässe mit Name, Datum und jährlich/einmalig anlegen, bearbeiten und löschen. |
| E3.3 | MUST | Personen lassen sich den Anlässen Geburtstag und Weihnachten zuweisen und wieder abwählen (Grundlage für E6.2 und E7.1); die Voreinstellung für neue Personen regelt E3.6. |
| E3.4 | COULD | Personen eigenen Anlässen zuweisen (standardmäßig nicht zugewiesen). |
| E3.5 | COULD | Vor dem Löschen eines Anlasses alle betroffenen Datensätze anzeigen. |
| E3.6 | SHOULD | Neue Personen sind Geburtstag und Weihnachten standardmäßig zugewiesen, beides abwählbar. |

## E4 – Anlass, Aufgaben und Zustand

Zu einer Geschenkidee werden der geplante Anlass und die Aufgaben hinterlegt; erkennbar ist, welche Aufgaben noch offen sind (Auslegung siehe Teil D).

| ID | Prio | Anforderung |
| --- | --- | --- |
| E4.1 | MUST | Zu einer Geschenkidee lässt sich optional der geplante Anlass („geplant für“) hinterlegen. |
| E4.2 | MUST | Zu Geschenkideen lassen sich Aufgaben anlegen; am Geschenk werden sie abgehakt; daraus folgt „in Arbeit“ bzw. „fertig“ (mindestens eine Aufgabe, alle erledigt). Beim Umwandeln (E9.1) gehen die Aufgaben mit (Umsetzung ENT-01). |
| E4.3 | COULD | Planungsboard je Anlass nach Zustand („Keine Idee“ für Personen ohne Geschenk, Geschenkidee, in Arbeit, fertig, verschenkt), filterbar. Wechsel nach „fertig“ hakt offene Aufgaben ab, zurück nach „in Arbeit“ öffnet „Besorgen“ wieder. |
| E4.4 | COULD | Aufgaben schon an der Geschenkidee abhaken (vor dem Umwandeln besorgen). |

## E5 – Vergangenheit und Ideen gemeinsam

Zu einer Person sind vergangene Geschenke und Geschenkideen gleichzeitig sichtbar.

| ID | Prio | Anforderung |
| --- | --- | --- |
| E5.1 | MUST | Zu einer Person sind ihre Geschenkideen, Geschenke und vergangenen Geschenke gleichzeitig sichtbar. |
| E5.2 | COULD | Globale Suche über alle Felder; Treffer nach Art (Personen, Geschenke, Ideen, Anlässe) gruppiert und filterbar. |

## E6 – Benachrichtigung zu Geburtstagen

Automatische Benachrichtigungen über Geburtstage im nächsten Monat, mit den bekannten Geschenkideen.

| ID | Prio | Anforderung |
| --- | --- | --- |
| E6.1 | MUST | Benachrichtigungen werden automatisch in der Anwendung erzeugt und dort angezeigt. |
| E6.2 | MUST | Benachrichtigung über die Geburtstage der nächsten 30 Tage der zugewiesenen Personen (E3.3) mit allen bekannten Geschenkideen der Person; automatisch (täglich) erzeugt. |
| E6.3 | COULD | Vorlaufzeit je Anlass einstellbar (Standard 30 Tage); gilt nicht für Weihnachten (E7.1). |
| E6.4 | COULD | Bis 14 Tage nach dem Datum die Erinnerung „… als verschenkt eintragen?“. |
| E6.5 | SHOULD | Ungelesene Benachrichtigungen sind erkennbar und lassen sich als gelesen markieren. |
| E6.6 | SHOULD | Benachrichtigungen zeigen zusätzlich die Geschenke der Person mit ihrem Zustand. |
| E6.7 | COULD | Benachrichtigungen auch zu eigenen Anlässen für die zugewiesenen Personen (setzt E3.4 voraus; Vorlaufzeit E6.3). |

## E7 – Benachrichtigung vor Weihnachten

Vor Weihnachten regelmäßig Benachrichtigungen mit dem Stand für die geplanten Personen.

| ID | Prio | Anforderung |
| --- | --- | --- |
| E7.1 | MUST | Ab dem 1. Dezember wird wöchentlich eine Benachrichtigung zu Weihnachten erzeugt, mit dem aktuellen Stand je zugewiesener Person (E3.3), auch „keine Idee“. Vor dem 1. Dezember gibt es keine Benachrichtigung zu Weihnachten. |

## E8 – Ideen schnell speichern

Geschenkideen lassen sich leicht und schnell zu Personen speichern, als Text, Link und Bild.

| ID | Prio | Anforderung |
| --- | --- | --- |
| E8.1 | MUST | Geschenkidee schnell zu einer Person speichern (messbar über QZ-02); Pflicht nur Titel und Person. |
| E8.2 | MUST | Inhalt als Text, Link und/oder Bild (Umsetzung ENT-06). |
| E8.3 | COULD | Ideen-Vorlagen mit Aufgaben-Vorlage verwalten, auch aus einem Geschenk erzeugen; noch nicht verwendete Vorlagen sind filterbar. |
| E8.4 | COULD | Eine Geschenkidee in einem Schritt für mehrere Personen speichern; je Person entsteht eine eigene Geschenkidee. |

## E9 – Idee zum Geschenk umwandeln

Geschenkideen lassen sich einfach in Geschenke mit Anlass und Datum umwandeln.

| ID | Prio | Anforderung |
| --- | --- | --- |
| E9.1 | MUST | Eine Geschenkidee in einem Schritt in ein Geschenk umwandeln, indem der Anlass festgelegt wird (das Datum ergibt sich aus dem Anlass); die Aufgaben bleiben erhalten und werden ab dann abgehakt (E4.2). |
| E9.2 | COULD | Rückweg: Ein Geschenk wird wieder zur Geschenkidee (Anlass lösen). |

## E10 – Teilen per Link

Die Geschenkideen ausgewählter Personen lassen sich per Link teilen.

| ID | Prio | Anforderung |
| --- | --- | --- |
| E10.1 | MUST | Die Geschenkideen einer oder mehrerer ausgewählter Personen per Link teilen; im Link werden die Personen nur neutral unterschieden („Person 1“, „Person 2“ …), ohne Namen. |
| E10.2 | MUST | Der Link ist ohne Anmeldung lesbar und nicht erratbar (Umsetzung ENT-10). Notizen, Beschreibungen, Aufgaben, Reaktionen und der Name des Kontos werden nie geteilt. |
| E10.3 | COULD | Zusätzlich Geschenke und vergangene Geschenke teilen. |
| E10.4 | COULD | *niedrigste Priorität* Geteilte Links im Überblick verwalten und widerrufen; Live-Links mit aktuellem Stand statt Snapshot. |
| E10.5 | COULD | Die zu teilenden Geschenkideen sind einzeln wählbar. |

## E11 – Vollständige Liste als HTML

Die vollständige Liste lässt sich als HTML darstellen.

| ID | Prio | Anforderung |
| --- | --- | --- |
| E11.1 | MUST | Eine eigene, schreibgeschützte und druckbare HTML-Seite „Gesamtliste“ zeigt alle Personen mit Geschenkideen, Geschenken und vergangenen Geschenken (ohne Notizen). |

## E12 – Vorschläge

Aus vergangenen Geschenken und Geschenkideen werden automatisch weitere Ideen erzeugt, die sich einfach übernehmen lassen.

| ID | Prio | Anforderung |
| --- | --- | --- |
| E12.1 | MUST | Aus den vergangenen Geschenken und Geschenkideen einer Person werden automatisch weitere Geschenkideen erzeugt; Grundlage ist eine mitgelieferte Liste von Themen und Ideen (ohne KI; Umsetzung ENT-05). |
| E12.2 | MUST | Ausgewählte Vorschläge lassen sich einfach als Geschenkidee übernehmen, ohne Ideen-Vorlage (E8.3). |
| E12.3 | SHOULD | Standard-Tags (Kochen, Lesen, Sport, Technik, Musik) an Personen, Geschenkideen und Geschenken. |
| E12.4 | SHOULD | Reaktion 1–5 bei vergangenen Geschenken (ersetzt eine Notiz am Geschenk). |
| E12.5 | SHOULD | Gewichtung: Tags und Texte der vergangenen Geschenke und Geschenkideen am stärksten, Interessen-Tags der Person schwächer. Die Reaktion eines vergangenen Geschenks verändert seinen Beitrag: 5 und 4 verstärken, 3 oder keine Reaktion ist neutral, 2 schwächt ab, und ein Geschenk mit Reaktion 1 (hat nicht gefallen) liefert keinen Beitrag. |
| E12.6 | COULD | Weitere Kriterien (Alter bzw. Altersgruppe, Ausschlüsse, Kosten-Stufe); abgelehnte Vorschläge je Person merken. |
| E12.7 | COULD | Eigene Tags (umbenennen, löschen, nur für das eigene Konto); Tag-Gruppen Kosten (€ bis 10 €, €€ bis 25 €, €€€ bis 50 €, €€€€ bis 100 €, €€€€€ darüber), Geschenkart, Ausschluss. |
| E12.8 | SHOULD | Jeder Vorschlag hat eine Begründung. |
| E12.9 | SHOULD | Bereits Geschenktes oder als Geschenkidee Vorhandenes wird nicht vorgeschlagen. |

## R – Rahmen (Aufgabenstellung und Recht)

Vorgaben der Aufgabenstellung (MS 4) und des Datenschutzrechts.

| ID | Prio | Anforderung |
| --- | --- | --- |
| R.1 | MUST | Im Browser ohne Installation nutzbar. |
| R.2 | MUST | Für den Tutor online erreichbar. |
| R.3 | – | *gestrichen* (früher Passphrase-Schutz der Website; Zugang jetzt nur per Login, siehe ENT-08). |
| R.4 | MUST | Test-Accounts (Login/Passwort): je Teammitglied eines und eines für den Tutor; jedes Konto sieht nur seine eigenen Daten, keine Rollen; keine Selbstregistrierung. |
| R.5 | MUST | Personenbezogene Daten werden geschützt, konsistent und sicher gespeichert. Abnahme über QZ-06, QZ-08, QZ-09 und QZ-11. |
| R.6 | MUST | Impressum und Datenschutzerklärung (Angaben siehe Teil D). |
| R.7 | MUST | Konto löschen entfernt alle Daten einschließlich der Teilen-Links, auch bei Testkonten (Recht auf Löschung); über eine minimale Kontoseite (Konto löschen, Abmelden). |
| R.8 | COULD | Profilseite (Name, E-Mail, Passwort ändern, Standard-Vorlaufzeit E6.3). |
| R.9 | SHOULD | Responsiv für Smartphone und Tablet (Maßstab QZ-05). |
| R.10 | SHOULD | „Testdaten zurücksetzen“ auf der Kontoseite setzt die Daten des eigenen Kontos auf die Beispieldaten zurück; nur für Testkonten. Die Beispieldaten liegen relativ zum aktuellen Datum, damit Benachrichtigungen sofort sichtbar sind. |
| R.11 | MUST | Die Liefergegenstände der Meilensteine (u. a. Dokumentation, Testabschlussbericht, Zugang zum Repository) gemäß Aufgabenstellung. |

## Nicht in dieser Version (WON'T)

| ID | Anforderung | betrifft |
| --- | --- | --- |
| W.1 | Standort bzw. Wohnort einer Person. | E1 |
| W.2 | Personen deaktivieren statt löschen. | E1 |
| W.3 | Personengruppen; gemeinsame Geschenke für mehrere Personen (stattdessen E8.4). | E1, E8 |
| W.4 | Vorrat (fertige Geschenke ohne Empfänger) und Weiterschenken erhaltener Geschenke. | E2, E9 |
| W.5 | Unterkategorien eines Anlasses (z. B. Wichteln oder Heiligabend zu Weihnachten). | E3 |
| W.6 | Benachrichtigungen per E-Mail. | E6, E7 |
| W.7 | Mehrere Artikel pro Geschenk. | E9 |
| W.8 | Gültigkeitsdauer bzw. Ablauf von Teilen-Links. | E10 |
| W.9 | Personenangaben (Name, Geburtstag, Notiz) in Teilen-Links. | E10 |
| W.10 | Kein eigener Reiter mit einer bearbeitbaren Liste aller Geschenke; Geschenke erscheinen bei den Personen (lesend auch in der Gesamtliste, E11.1). | E11 |
| W.11 | Shop-Links zu Vorschlägen (Shop oder Produktsuche). | E12 |
| W.12 | Selbstregistrierung neuer Konten; Zugang nur über vorbereitete Testkonten (ENT-08). | R |
