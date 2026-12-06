# QZ-11: Datensparsamkeit und Rechtskonformität

*KI-Hinweis: Erstellt durch Backend mit Unterstützung von Claude Code (Anthropic).*

Stand: 03.12.2026, main `b9df0bf`; Rechtsseiten nachgeprüft am 06.12.2026

Prüfer: Rolle Backend

## Gegenstand

Qualitätsziel QZ-11 aus [qualitaetsziele.md](../anforderungen/qualitaetsziele.md): datensparsam und rechtskonform.
Zielwerte: kein Feld ohne Zweck, Rechtsseiten vor MS 4 online, nach der Löschung eines Kontos 0 Datensätze und 0 Links
des Kontos. Bezug: R.5, R.6, R.7 in [anforderungen.md](../anforderungen/anforderungen.md).

Grundlage sind die Flyway-Migrationen V1 bis V5 unter
[backend/src/main/resources/db/migration](../../backend/src/main/resources/db/migration), der Code unter
`backend/src/main/java`, die Tests unter `backend/src/test/java` und eine Prüfung von außen. Tests sind mit Testklasse
und Anzeigename (`@DisplayName`) genannt. Sie laufen bei jedem Pull Request und nach jedem Merge auf `main` in der CI (Continuous Integration), Workflow
[backend.yml](../../.github/workflows/backend.yml).

## Gespeicherte Felder

Spalte „Anforderung“ nennt die ID aus [anforderungen.md](../anforderungen/anforderungen.md) bzw. die
Entwurfsentscheidung aus [entwurfsentscheidungen.md](../anforderungen/entwurfsentscheidungen.md). Markierung
**prüfen**: Zweck nur schwach erkennbar.

### account (V1)

| Feld | Zweck | Anforderung |
|---|---|---|
| `id` | Kennung des Kontos, Zuordnung aller Daten | R.4 |
| `username` | Anmeldung | R.4 |
| `password_hash` | Prüfung des Passworts, nur Argon2id-Hash | R.4, ENT-08, QZ-09 |
| `display_name` | Anzeige im Kopf der Seite und auf der Kontoseite | R.4, R.7 |
| `test_account` | Kennzeichen „Testkonto“, im Vertrag `Account.testAccount` | R.4. **prüfen:** Das Feld wird nur ausgegeben. Weder Backend noch Frontend verhalten sich danach anders. Es enthält keine personenbezogenen Daten. |
| `active` | Sperre für Konten, die nicht mehr in den Einstellungen stehen | R.4 |

### person (V2)

| Feld | Zweck | Anforderung |
|---|---|---|
| `id` | Kennung | E1.1 |
| `account_id` | Zuordnung zum Konto, Trennung der Konten, Löschen mit dem Konto | R.4, R.7 |
| `name` | Name der Person (Pflicht) | E1.1 |
| `relation` | Beziehung (Pflicht) | E1.1 |
| `birth_day`, `birth_month`, `birth_year` | Geburtstag, Jahr optional, Grundlage für Anlass und Benachrichtigung | E1.1, ENT-02, E3.1, E6.2 |
| `note` | Notiz für weitere Angaben (optional) | E1.1 |

### occasion (V2, V3)

| Feld | Zweck | Anforderung |
|---|---|---|
| `id` | Kennung | E3.1, E3.2 |
| `account_id` | Zuordnung zum Konto | R.4, R.7 |
| `kind` | fester Anlass (Geburtstag, Weihnachten) oder eigener | E3.1, E3.2 |
| `name`, `date`, `recurrence` | Name, Datum und Wiederholung eines eigenen Anlasses | E3.2, ENT-03 |

### person_occasion (V2)

| Feld | Zweck | Anforderung |
|---|---|---|
| `person_id`, `occasion_id` | Zuweisung einer Person zu einem Anlass | E3.3, E3.4 |

### gift (V3, V5)

| Feld | Zweck | Anforderung |
|---|---|---|
| `id` | Kennung | ENT-01 |
| `account_id` | Zuordnung zum Konto | R.4, R.7 |
| `person_id` | Person, für die der Eintrag ist | E5.1, E8.1 |
| `phase` | Idee, Geschenk oder vergangenes Geschenk | ENT-01 |
| `title` | Titel (Pflicht) | E8.1 |
| `description` | Text zur Idee | E8.2 |
| `url` | Link zur Idee | E8.2 |
| `occasion_id` | geplanter bzw. festgelegter Anlass | E4.1, E9.1 |
| `occasion_name` | Name eines gelöschten Anlasses bei einem vergangenen Geschenk | Vertrag `Gift.occasionName` in [openapi.yaml](../api/openapi.yaml). Zweck erkennbar, ohne eigene Anforderungs-ID. |
| `given_date` | Datum des Verschenkens | E2.1, E2.2 |
| `reaction` | Reaktion 1 bis 5 | E12.4 |
| `created_at` | Reihenfolge bei den Vorschlägen ([SuggestionService](../../backend/src/main/java/geschenkemanager/suggestion/SuggestionService.java)), im Vertrag `Gift.createdAt` | E12.1 |
| `image_id` | Kennung des Bildes, Datei im Bildverzeichnis | E8.2, ENT-06 |

### task (V3)

| Feld | Zweck | Anforderung |
|---|---|---|
| `id`, `gift_id` | Kennung, Zuordnung zum Eintrag | E4.2 |
| `seq` | Reihenfolge des Anlegens | E4.2 |
| `text`, `done` | Aufgabe und Stand | E4.2 |

### notification (V4)

| Feld | Zweck | Anforderung |
|---|---|---|
| `id`, `account_id` | Kennung, Zuordnung zum Konto | E6.1, R.7 |
| `type`, `person_id` | Art (Geburtstag oder Weihnachten), Person beim Geburtstag | E6.2, E7.1, ENT-04 |
| `occasion_date`, `issued_on` | Termin und Tag der Erzeugung, verhindert doppelte Meldungen | E6.2, E7.1 |
| `is_read` | gelesen oder ungelesen | E6.5 |

Der Inhalt einer Meldung wird nicht gespeichert, sondern bei jedem Abruf neu berechnet.

### share, share_person, share_item (V4)

| Feld | Zweck | Anforderung |
|---|---|---|
| `share.id`, `share.account_id` | Kennung, Zuordnung zum Konto, Löschen mit dem Konto | E10.1, R.7 |
| `share.token_hash` | SHA-256-Hash des Tokens, kein Klartext | E10.2, ENT-10 |
| `share.created_at` | Zeitpunkt des Anlegens, nur in der Antwort auf das Anlegen (`Share.createdAt`) | E10.1. **prüfen:** Nach dem Anlegen liest ihn kein Code mehr. Ein Nutzen ergäbe sich erst mit E10.4 (COULD, nicht umgesetzt). |
| `share_person.share_id`, `person_id`, `position` | Personen eines Links in der gewählten Reihenfolge, Löschen mit der Person. Kein Name. | E10.1, E1.2 |
| `share_item.share_id`, `person_id`, `gift_id`, `position` | Zuordnung und Reihenfolge, Löschen mit dem Eintrag | E10.1 |
| `share_item.title`, `url`, `occasion_name`, `image_id` | Snapshot der freigegebenen Felder | E10.2, ENT-10, QZ-10 |

### tag, person_tag, gift_tag (V5)

| Feld | Zweck | Anforderung |
|---|---|---|
| `tag.id`, `name`, `tag_group`, `position` | fünf feste Interessen-Tags für alle Konten, Gruppe für die Auswahl im Frontend, Reihenfolge | E12.3 |
| `person_tag.person_id`, `tag_id` | Interessen einer Person | E12.3, E12.5 |
| `gift_tag.gift_id`, `tag_id` | Tags eines Eintrags | E12.3, E12.5 |

### Daten außerhalb der Datenbank

| Ort | Inhalt | Zweck, Anmerkung |
|---|---|---|
| Bildverzeichnis (Docker-Volume), je Konto ein Ordner | Bilder als WebP, ohne EXIF- und XMP-Metadaten | E8.2, ENT-06. Nachweis: `GiftImageTest` „ENT-06 (ohne Metadaten): JPEG mit EXIF-Drehung, GPS, Kamera und XMP → WebP ohne EXIF- und XMP-Abschnitt, ohne Reste davon; Drehung übernommen (64 × 32 gespeichert, 32 × 64 angezeigt)“ |
| Arbeitsspeicher des Backends | IP-Adressen (Internet Protocol) für die Sperre der Anmeldung (15 Minuten) und die Begrenzung der Teilen-Links (1 Minute) | QZ-09, QZ-10. Nach Ablauf vergessen, nach einem Neustart leer ([LoginAttempts](../../backend/src/main/java/geschenkemanager/account/LoginAttempts.java), [PublicRateLimit](../../backend/src/main/java/geschenkemanager/share/PublicRateLimit.java)) |
| Sicherungen am Server und beim Anbieter | Datenbank und Bilder | Vor jedem Deploy, je die jüngsten 10, dazu die tägliche Sicherung des Servers (7 Tage), siehe [deploy/README.md](../../deploy/README.md). Die jüngsten 10 sind eine Anzahl, keine Frist: Gelöschte Konten bleiben dort, bis zehn weitere Deploys gelaufen sind, längstens bis zur Abschaltung Ende Februar 2027. Die Datenschutzerklärung nennt das (Abschnitt „Speicherdauer, Löschen und Sicherungen“). |

Ergebnis Felder: Jedes Feld hat einen erkennbaren Zweck. Zwei Felder sind zum Prüfen markiert (`account.test_account`,
`share.created_at`). Beide enthalten keine personenbezogenen Angaben über die Beschenkten.

Entscheidung zu den markierten Feldern (Rolle Backend, 06.12.2026): Beide bleiben unverändert. Ihr Zweck ist vom
Vertrag vorgegeben (`Account.testAccount` nach R.4, `Share.createdAt` in der Antwort auf das Anlegen), wird derzeit aber
kaum genutzt. Kurz vor der Abgabe wird am Datenmodell nichts mehr geändert. Empfehlung für eine spätere Version:
`share.created_at` mit E10.4 nutzen oder streichen, `account.test_account` streichen, wenn es weiter kein Verhalten
steuert. Der Zielwert „kein Feld ohne Zweck“ gilt damit als erfüllt, mit diesen zwei Feldern als dokumentiertem Befund.

## Kontolöschung

Umsetzung: `DELETE /api/v1/account` → [AccountService](../../backend/src/main/java/geschenkemanager/account/AccountService.java)
löscht die Zeile in `account`. Alle anderen Tabellen hängen über `on delete cascade` daran (V1 bis V5). Die Bilddateien
des Kontos (auch die Kopien in Teilen-Links) löscht `ImageStore` nach dem Abschluss der Transaktion.

| Prüfpunkt | Ergebnis | Test |
|---|---|---|
| 0 Datensätze des Kontos | erfüllt | `DeleteAccountTest` „R.7, QZ-11: 204 ohne Body; danach keine Zeile mehr mit einer Kennung des Kontos (Konto, Personen, Zuweisungen, Anlässe, Einträge, Aufgaben, Meldungen, Teilen-Links), Link → 404, Anmeldung → 401“. Der Test durchsucht jede Tabelle der Datenbank (außer `flyway_schema_history`) nach jeder gesammelten Kennung (`tablesMentioning` in [GiftApiTestBase](../../backend/src/test/java/geschenkemanager/testsupport/GiftApiTestBase.java)). |
| 0 Links des Kontos | erfüllt | derselbe Test: Der vorher abrufbare Teilen-Link ergibt danach 404 |
| 0 Bilder des Kontos | erfüllt | `DeleteAccountImagesTest` „QZ-11: Konto mit Bild am Eintrag und Kopie im Teilen-Link löschen → beide Dateien weg; das Bild von anna bleibt“ |
| Zuordnungen zu Tags | erfüllt, indirekt | Der Test der Kontolöschung legt keine Tags an. Die Zuordnungen hängen an Person und Eintrag. Belegt durch `TagsTest` „QZ-06: Person mit Tags und Eintrag mit Tag löschen → keine Zeile nennt Person oder Eintrag mehr (auch nicht die Zuordnung zu Tags); die Tags selbst bleiben“ |
| Sitzungen enden | erfüllt | `DeleteAccountTest` „R.7, Vertrag deleteAccount: beendet alle Sitzungen – die löschende und eine zweite Sitzung (anderer Browser) → 401 NOT_AUTHENTICATED“ |
| Andere Konten unberührt | erfüllt | `DeleteAccountTest` „QZ-08, QZ-11: andere Konten bleiben unberührt (Personen, Einträge, Meldungen, Teilen-Link, Sitzung)“ |
| Testkonto nach Neustart | Hinweis | `DeleteAccountTest` „Regel Backend: nach einem Neustart legt der Kontenabgleich das gelöschte Testkonto leer wieder an (nur Geburtstag und Weihnachten, keine Personen, keine Meldungen)“. Die gelöschten Daten kommen nicht zurück. |
| Sicherungen | erfüllt | Nicht Teil der Löschung (siehe oben). Die Datenschutzerklärung nennt, wie lange gelöschte Daten dort bleiben. |

## Rechtsseiten

| Seite | Ergebnis | Fundstelle |
|---|---|---|
| `/impressum` | online, 200 | Das [Caddyfile](../../deploy/Caddyfile) liefert die Seiten aus dem Ordner `seiten/` am Server aus ([compose.yaml](../../deploy/compose.yaml), Volume `./seiten:/srv/seiten:ro`). Betreiber und Kontakt nach § 25 Mediengesetz. |
| `/datenschutz` | online, 200 | wie oben. Verantwortlicher, Hosting (Hetzner, Falkenstein), gespeicherte Daten, Teilen-Links, Löschen und Sicherungen, Rechtsgrundlagen, Rechte |
| `/cookies` | online, 200 | wie oben. Die zwei Cookies aus dem Abschnitt „Cookies“, keine Einwilligung nötig, kein Banner |

Gemessen am 03.12.2026, 15:05 UTC (16:05 Uhr Wiener Zeit), nur lesend:

```sh
H=geschenke-manager.2-31-31-144.sslip.io
for p in impressum datenschutz cookies
do
  curl -sS -o /dev/null -w "%{http_code}\n" https://$H/$p
done
```

Ergebnis: dreimal 404. Erneut gemessen am 06.12.2026, 00:07 Uhr Wiener Zeit, mit denselben Befehlen: dreimal 200.
Der Zielwert „Seiten vor MS 4 online“ ist damit vor der Abgabe von MS 4 (06.12.2026) erreicht.

## Cookies

Das System setzt genau zwei Cookies. Beide kommen vom Backend. Das Frontend liest `XSRF-TOKEN`, setzt aber selbst
kein Cookie und nutzt weder `localStorage` noch `sessionStorage`.

| Cookie | Zweck | Laufzeit | Attribute | Nachweis |
|---|---|---|---|---|
| `GM_SESSION` | Kennung der Sitzung nach der Anmeldung | Sitzungs-Cookie ohne Ablaufdatum. Die Sitzung am Server endet nach 30 Minuten ohne Anfrage, beim Abmelden und beim Löschen des Kontos. | `HttpOnly`, `SameSite=Lax`, `Secure` über HTTPS (Hypertext Transfer Protocol Secure), nur als Cookie, nie in der Adresse ([application.properties](../../backend/src/main/resources/application.properties)) | `SessionTest` „Vertrag securitySchemes, QZ-09: Login setzt GM_SESSION mit HttpOnly und SameSite=Lax“. `ProxyCookieTest` „QZ-09: Login über HTTPS hinter dem Proxy → GM_SESSION und neues XSRF-TOKEN mit Secure“. Von außen nicht geprüft (dafür wäre eine Anmeldung nötig). Die 30 Minuten sind konfiguriert, nicht getestet. |
| `XSRF-TOKEN` | Schutz vor CSRF (Cross-Site Request Forgery): Die Seite schickt den Wert im Header `X-XSRF-TOKEN` zurück | Sitzungs-Cookie ohne Ablaufdatum, neu bei Anmeldung und Abmeldung | `Path=/`, `Secure` über HTTPS, absichtlich ohne `HttpOnly` (die Seite muss den Wert lesen), ohne `SameSite` ([SecurityConfiguration](../../backend/src/main/java/geschenkemanager/account/SecurityConfiguration.java)) | `CsrfTest` „Vertrag getCsrf: 204 ohne Body, setzt XSRF-TOKEN (nicht HttpOnly, Pfad /)“. Von außen am 03.12.2026 gemessen: `curl -sS -D - -o /dev/null https://geschenke-manager.2-31-31-144.sslip.io/api/v1/auth/csrf` → 204, `XSRF-TOKEN` mit `Path=/` und `Secure`, ohne `HttpOnly` |

Beide Cookies dienen nur der Anmeldung und dem Schutz der Sitzung. Es gibt keine Cookies für Statistik oder Werbung und
keine Inhalte von fremden Adressen. Die rechtliche Einordnung steht auf der Seite `/cookies`.

## Ergebnis

| Zielwert | Ergebnis |
|---|---|
| Kein Feld ohne Zweck | erfüllt, zwei Felder zum Prüfen markiert (`account.test_account`, `share.created_at`) |
| Rechtsseiten vor MS 4 online | erfüllt am 06.12.2026: `/impressum`, `/datenschutz`, `/cookies` liefern 200 (am 03.12. noch 404) |
| Nach Löschung 0 Datensätze und 0 Links des Kontos | erfüllt, belegt durch `DeleteAccountTest` und `DeleteAccountImagesTest`. Sicherungen enthalten gelöschte Daten, bis zehn weitere Deploys gelaufen sind, längstens bis Ende Februar 2027 (in der Datenschutzerklärung genannt). |
