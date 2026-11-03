# Teil D: Auslegung der Hauptanforderungen

*Erstellt durch Backend mit Unterstützung von Claude Code (Anthropic); geprüft und verantwortet durch Backend.*

Wie Thema E gelesen wird, wo der Wortlaut Spielraum lässt.

| Hauptanforderung | Auslegung | Begründung |
| --- | --- | --- |
| E3: weitere Anlässe „sollten“ erstellbar sein | MUST (E3.2) | geringer Aufwand; für Benachrichtigungen und Planung nötig |
| E4/E9: Geschenkidee und Geschenk | drei Zustände in einem Datensatz (siehe Diagramm); die Geschenkidee trägt die geplanten Aufgaben, abgehakt wird am Geschenk; „bereits besorgt“ (E4) = Zustand fertig des daraus entstandenen Geschenks; Umwandeln legt nur den Anlass fest; „inkl. Anlass und Datum“ (E9): das Datum ergibt sich aus dem Anlass (E4.2, E9.1) | Wortlaut nennt Aufgaben schon bei der Geschenkidee; abgehakt wird, wenn der Anlass (und damit das Datum) feststeht; eine Planung bis zum Verschenken (ENT-01) |
| E6: „im nächsten Monat“ | die nächsten 30 Tage | gleiche Vorlaufzeit, unabhängig vom Monatswechsel |
| E6/E7: Benachrichtigungen werden „versendet“ | zeitgesteuert erzeugte Benachrichtigungen in der Anwendung (E6.1); keine E-Mail (W.6) | kein Mailversand nötig (Zustellbarkeit, Datenschutz, Aufwand); vom Professor bestätigt (02.11.2026) |
| E7: „regelmäßig“ vor Weihnachten | regelmäßig = wöchentlich ab 1.12., für die Weihnachten zugewiesenen Personen (E7.1, E3.3); davor keine Benachrichtigung zu Weihnachten | fester, nachvollziehbarer Rhythmus in der Hauptphase der Weihnachtsplanung |
| E10: Geschenkideen ausgewählter Personen teilen | MUST für Geschenkideen einer oder mehrerer Personen in einem Link, Personen nur neutral unterschieden („Person 1“, „Person 2“ …) (E10.1); Geschenke und vergangene Geschenke COULD (E10.3); keine Personenangaben (W.9) | Wortlaut nennt ausgewählte Personen (Mehrzahl) und nur Geschenkideen; Datenschutz der geteilten Ansicht |
| E11: vollständige Liste als HTML | eigene schreibgeschützte, druckbare Seite „Gesamtliste“ in der Anwendung, ohne Notizen; kein Datei-Export (E11.1) | „vollständige Liste“ als eigene Darstellung zum Lesen und Drucken; die Anwendung ist bereits HTML (Einstieg BK-1) |
| E12: automatisch erzeugte Ideen | regelbasiert aus einer mitgelieferten Themen- und Ideenliste, ohne KI (E12.1, ENT-05) | nachvollziehbar; keine Daten an Dritte |
| R.2: Abgabetermine | R.2 verlangt nur die Erreichbarkeit; Termine stehen im Projektplan | Termine sind Planung, keine Anforderung |
| R.6: Impressum | Angaben des Backend-Verantwortlichen | er betreibt den Server (Teammeeting 02.11.2026) |
| E6: Geburtstag am 29.02. | in Jahren ohne Schaltjahr gilt der 28.02. | bleibt im Februar; Benachrichtigungen kommen nicht zu spät |
