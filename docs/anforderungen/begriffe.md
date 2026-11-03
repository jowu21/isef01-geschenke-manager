# Begriffe und Zustände

*Erstellt durch Backend mit Unterstützung von Claude Code (Anthropic); geprüft und verantwortet durch Backend.*

## Begriffe

| Begriff | Bedeutung |
| --- | --- |
| Person | Jemand, der beschenkt wird: Name, Beziehung, optional Geburtstag und Notiz. |
| Anlass | Geburtstag oder Weihnachten (fest) oder eigener Anlass (z. B. Wichteln) mit Name und Datum, jährlich oder einmalig; ein Anlass hat immer sein Datum (Geburtstag: aus dem Geburtsdatum der Person). |
| Geschenkidee | Idee für eine Person (Text, Link, Bild) mit geplanten Aufgaben (anlegen, nicht abhaken), Anlass optional als „geplant für“ (Datum daraus abgeleitet). |
| Geschenk | Umgewandelte Geschenkidee mit festem Anlass (Pflicht); das Datum ergibt sich aus dem nächsten Vorkommen des Anlasses; Aufgaben bleiben erhalten und werden hier abgehakt; „fertig“, wenn mindestens eine Aufgabe existiert und alle erledigt sind, sonst „in Arbeit“. |
| vergangenes Geschenk | Verschenktes Geschenk mit eigenem, tatsächlichem Datum (höchstens heute). |
| Ideen-Vorlage | Idee ohne Person in einem Katalog, mehrfach als Geschenkidee verwendbar. |
| Tag | Schlagwort (z. B. Kochen, Sport); verbessert die Vorschläge (SHOULD); Vorschläge funktionieren auch ohne Tags. |
| Reaktion | Bewertung 1–5, wie ein vergangenes Geschenk angekommen ist. |

## Zustände eines Geschenks

![Zustände: Geschenkidee (Aufgaben anlegen), Geschenk (Aufgaben abhaken: in Arbeit, fertig), vergangenes Geschenk; die Aufgabenliste geht beim Umwandeln mit](zustaende.svg)

Verschenken ist auch direkt aus einer Geschenkidee möglich; dabei wird das tatsächliche Datum eingetragen. Rückweg Geschenk → Geschenkidee als COULD (E9.2).

**Begründung:** Thema E spricht von Geschenkideen, die zu Geschenken „inkl. Anlass und Datum“ umgewandelt werden, und von vergangenen Geschenken; daraus folgen drei Zustände. Die Geschenkidee trägt die geplanten Aufgaben; abgehakt werden sie erst am Geschenk, daraus folgen „in Arbeit“ und „fertig“. Beide werden aus den Aufgaben abgeleitet (Standardaufgabe „Besorgen“), damit kein zweiter, widersprüchlicher Status entsteht. Geschenkidee und Geschenk unterscheiden sich nur darin, dass Anlass und Datum feststehen; Umwandeln legt beides fest. Die Aufgaben gehören zum Eintrag und bleiben beim Umwandeln erhalten. Benachrichtigungen brauchen diesen Termin. Erst beim Verschenken stehen das tatsächliche Datum und die Reaktion fest.
