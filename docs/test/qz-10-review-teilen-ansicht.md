# QZ-10: Review der öffentlichen Teilen-Ansicht

*KI-Hinweis: Erstellt durch Backend mit Unterstützung von Claude Code (Anthropic).*

Stand: 03.12.2026, main `b9df0bf`

Prüfer: Rolle Backend

## Gegenstand

Qualitätsziel QZ-10 aus [qualitaetsziele.md](../anforderungen/qualitaetsziele.md): Teilen-Links zeigen nur die
gewählten Einträge (Titel, Link, Bild, Anlass) und sind nicht erratbar. Zielwert: Token mit mindestens 128 Bit.
Bezug: E10.1, E10.2 und ENT-10 in [anforderungen.md](../anforderungen/anforderungen.md) und
[entwurfsentscheidungen.md](../anforderungen/entwurfsentscheidungen.md).

Geprüft wurden:

- Backend, Paket `share`: [ShareController](../../backend/src/main/java/geschenkemanager/share/ShareController.java),
  [ShareService](../../backend/src/main/java/geschenkemanager/share/ShareService.java),
  [ShareRepository](../../backend/src/main/java/geschenkemanager/share/ShareRepository.java),
  [PublicShare](../../backend/src/main/java/geschenkemanager/share/PublicShare.java),
  [PublicShareFilter](../../backend/src/main/java/geschenkemanager/share/PublicShareFilter.java),
  [PublicRateLimit](../../backend/src/main/java/geschenkemanager/share/PublicRateLimit.java)
- Freigabe ohne Anmeldung in [SecurityConfiguration](../../backend/src/main/java/geschenkemanager/account/SecurityConfiguration.java)
- Tabellen `share`, `share_person`, `share_item` in
  [V4__benachrichtigungen_und_teilen.sql](../../backend/src/main/resources/db/migration/V4__benachrichtigungen_und_teilen.sql)
- Vertrag [openapi.yaml](../api/openapi.yaml): Operationen `createShare`, `getPublicShare`, `getPublicShareImage`,
  Schemas `Share` und `PublicShare`
- Frontend (nur gelesen): [GeteilteGeschenkideenSeite.vue](../../frontend/src/components/GeteilteGeschenkideenSeite.vue),
  [App.vue](../../frontend/src/App.vue), [api.js](../../frontend/src/api.js)
- Auslieferung der Seite `/geteilt/…` im [Caddyfile](../../deploy/Caddyfile)

Tests sind mit Testklasse und Anzeigename (`@DisplayName`) aus `backend/src/test/java/geschenkemanager/share` genannt.
Sie laufen bei jedem Pull Request und nach jedem Merge auf `main` in der CI (Continuous Integration), Workflow [backend.yml](../../.github/workflows/backend.yml).

## Ablauf im Backend

1. `POST /api/v1/shares` (angemeldet): Der `ShareService` kopiert von allen Ideen (Phase `IDEA`) der gewählten Personen
   nur Titel, Link, Name des Anlasses und eine Kopie des Bildes in `share_item` (Snapshot). Personen ohne Idee fallen weg.
2. Das Token sind 16 Byte aus `SecureRandom`, als 22 Zeichen Base64 für URLs (Uniform Resource Locator). In der Tabelle
   `share` steht nur der SHA-256-Hash (`token_hash char(64)`). Das Token selbst verlässt den Server nur einmal, im Feld
   `path` der Antwort.
3. `GET /api/v1/public/shares/{token}` (ohne Anmeldung): Prüfung der Form, dann Suche über den Hash. Die Abfrage
   `findItems` liest nur `person_id`, `title`, `url`, `occasion_name` und `image_id`. Die Personen werden bei jedem
   Abruf neu als „Person 1“, „Person 2“ … durchgezählt. `person_id` verlässt den Server nicht.
4. `GET /api/v1/public/shares/{token}/images/{imageId}`: Das Bild wird nur geliefert, wenn die Kennung zu einer Zeile
   dieses Links gehört (`findAccountOfImage`).
5. Für alles unter `/api/v1/public` setzt der `PublicShareFilter` vor Spring Security die Header und zählt die Abrufe.

## Prüfpunkte

| Prüfpunkt | Ergebnis | Fundstelle | Test |
|---|---|---|---|
| Antwort enthält je Idee nur Titel, Link, Bild und Anlass | erfüllt | Record `PublicShare.Item(title, url, imageUrl, occasionName)` in [PublicShare](../../backend/src/main/java/geschenkemanager/share/PublicShare.java). Eigenes DTO (Data Transfer Object), nicht die Typen der angemeldeten API. Schema `PublicShare` in [openapi.yaml](../api/openapi.yaml) mit genau diesen vier Feldern. | `CreateShareTest` „E10.1, QZ-10: 201 mit path und createdAt; Ansicht nur mit Ideen (nicht Geschenke, nicht vergangene), Personen in gesendeter Reihenfolge, Ideen wie GET /gifts sortiert, genau die Felder title, url, imageUrl, occasionName; keine Namen, Beschreibungen, Notizen, Aufgaben, Kontonamen, Daten“ |
| Personen nur als „Person 1“, „Person 2“ …, keine Namen | erfüllt | `ShareService.find` bildet das Label aus der Reihenfolge. `share_person` hat keine Spalte für den Namen. | `CreateShareTest` „Regel Backend: Person ohne Ideen fällt weg, Labels lückenlos („Person 1“ ist die zweite gewählte)“. `ShareDeletionTest` „Vertrag deleteGift, Regel Backend: Eintrag verschwindet aus allen Links; Person ohne verbliebene Idee fällt weg, Labels lückenlos; leer gewordener Link → 404“ |
| Keine Notizen, Beschreibungen, Aufgaben, Reaktionen, Kontonamen, Daten | erfüllt | `share_item` hat nur `title`, `url`, `occasion_name`, `image_id` (V4). Beschreibung, Aufgaben, Reaktion, Datum und Notiz der Person werden nicht kopiert. | `CreateShareTest` „E10.1, QZ-10: …“ (siehe oben) |
| Nur Ideen, keine Geschenke und vergangenen Geschenke | erfüllt | `ShareService.create` nimmt nur Einträge mit Phase `IDEA` | `CreateShareTest` „E10.1, QZ-10: …“ und „Vertrag createShare NOTHING_TO_SHARE: keine einzige Idee bei den Personen (nur Geschenk, vergangenes Geschenk, nichts) → 409, kein Link gespeichert“ |
| Keine Kennungen anderer Daten | erfüllt | Die Antwort enthält keine ID von Person, Eintrag, Anlass oder Konto. `imageUrl` enthält nur das Token und die Kennung der Bildkopie. Die Kopie hat eine eigene Kennung, nicht die des Bildes am Eintrag. | `ShareImageTest` „E10.2, Regel Backend: Snapshot mit eigener Kopie – imageUrl /api/v1/public/shares/{token}/images/{imageId} mit anderer imageId als am Eintrag, eigene Datei; ohne Anmeldung 200 image/webp mit den Datenschutz-Headern und denselben Bytes; Idee ohne Bild → imageUrl null“ |
| Snapshot: spätere Änderungen erscheinen nicht | erfüllt | Kopie in `share_item`, Bildkopie als eigene Datei (`ShareService.copyImage`) | `CreateShareTest` „ENT-10: Snapshot – spätere Änderungen (Titel, Link, Anlass umbenannt, neue Idee, Idee umgewandelt) erscheinen im Link nicht“. `ShareImageTest` „Regel Backend: Bild am Eintrag ersetzen und dann entfernen → Kopie im Link bleibt (200, gleiche Bytes, Datei vorhanden), die Dateien am Eintrag sind weg“ |
| Löschen wirkt nach | erfüllt | Fremdschlüssel mit `on delete cascade` (V4), [ShareReferences](../../backend/src/main/java/geschenkemanager/share/ShareReferences.java) | `ShareDeletionTest` „Vertrag deletePerson: jeder Link mit der Person ganz gelöscht (→ 404), auch mit anderen Personen; Links ohne sie bleiben unverändert“. `ShareImageTest` „Regel Backend: Eintrag löschen → aus dem Link entfernt, Kopie weg (Datei und 404); Person löschen → Link weg, Kopien in jedem Link mit ihr weg“ |
| Token mindestens 128 Bit | erfüllt | `TOKEN_BYTES = 16` und `SecureRandom` in [ShareService](../../backend/src/main/java/geschenkemanager/share/ShareService.java), Form `[A-Za-z0-9_-]{22}` (Parameter `ShareToken` im Vertrag) | `PublicShareTest` „E10.2, ENT-10: frischer Browser ohne Cookies → 200 mit no-store, no-referrer, noindex; zwei Links derselben Person haben verschiedene Tokens aus 22 Zeichen“. Der Test prüft Länge und Verschiedenheit. Die Zufallsquelle ist durch Code-Review belegt. |
| Token nur als Hash gespeichert | erfüllt | Spalte `token_hash char(64) not null unique` in V4, `ShareService.hash` (SHA-256) | `CreateShareTest` „Regel Backend: Token nur als SHA-256-Hash gespeichert – das Token selbst steht in keiner Zeile von share, der Hash (hex oder Base64) schon“ |
| Begrenzung der Abrufe | erfüllt | [PublicRateLimit](../../backend/src/main/java/geschenkemanager/share/PublicRateLimit.java): höchstens 60 Abrufe je Minute und Adresse, gleitendes Fenster, IPv6 je /64. Auch Abrufe mit falschem Token zählen. Darüber 429 `RATE_LIMITED` mit `Retry-After`. Der Abgleich der Adresse läuft am dekodierten Pfad ([PublicShareFilter](../../backend/src/main/java/geschenkemanager/share/PublicShareFilter.java)). | `PublicShareRateLimitTest` „Regel Backend: 30 Abrufe mit falschem Token (404) und 30 mit richtigem (200) von einer Adresse → der 61. → 429 RATE_LIMITED, Retry-After 60, mit den Datenschutz-Headern; andere Adresse → 200“. `PublicShareEncodedPathTest` „Begrenzung: 60 Abrufe über publi%63 von einer Adresse → der 61. → 429 RATE_LIMITED mit Retry-After und den drei Headern; kodierte und unkodierte Adresse zählen zusammen“ |
| Falsches Token → 404 (nicht 401) | erfüllt | `ShareService.find` und `ShareService.imageFile`: falsche Form und unbekanntes Token ergeben beide 404 `NOT_FOUND` | `PublicShareTest` „Regel Backend, Vertrag getPublicShare: ohne Anmeldung falsches Token oder unbekannte Adresse unter /public → 404 NOT_FOUND (nicht 401), mit denselben Headern“. `ShareImageTest` „Vertrag getPublicShareImage: unbekannte imageId, unbekanntes Token → 404 ohne Anmeldung (nicht 401), mit no-store, no-referrer, noindex“. Prüfung von außen (siehe unten) |
| Bild nur zum eigenen Token | erfüllt | `ShareRepository.findAccountOfImage` sucht Token-Hash und Bildkennung zusammen | `ShareImageTest` „Vertrag getPublicShareImage (imageId gegen Token geprüft): Bild aus Link A über Token B → 404; die imageId des Eintrags selbst über das Token → 404“ |
| Bild ohne Metadaten | erfüllt | Jedes Bild wird beim Hochladen nach WebP umgewandelt. Die Kopie im Link ist eine Kopie dieser Datei. | `GiftImageTest` „ENT-06 (ohne Metadaten): JPEG mit EXIF-Drehung, GPS, Kamera und XMP → WebP ohne EXIF- und XMP-Abschnitt, ohne Reste davon; Drehung übernommen (64 × 32 gespeichert, 32 × 64 angezeigt)“ |
| Header `Cache-Control: no-store`, `Referrer-Policy: no-referrer`, `X-Robots-Tag: noindex` | erfüllt | [PublicShareFilter](../../backend/src/main/java/geschenkemanager/share/PublicShareFilter.java), auch bei 404 und 429. Für die Seite `/geteilt/…` setzt Caddy `Referrer-Policy: no-referrer` und `X-Robots-Tag: noindex, nofollow` ([Caddyfile](../../deploy/Caddyfile)). | `PublicShareEncodedPathTest` „QZ-10: Abruf mit kodiertem Buchstaben in der Adresse → 200 mit no-store, no-referrer, noindex“. Prüfung von außen |
| Vertrag passt zum Code | erfüllt | `getPublicShare` in [openapi.yaml](../api/openapi.yaml): ohne Anmeldung, drei Header, 404 bei unbekanntem Token, 429 bei zu vielen Abrufen. Schema `PublicShare` mit Hinweis auf QZ-10 und E10.2. | `OpenApiContractTest` „Vertrag OpenAPI: Jeder Endpunkt der Anwendung steht im Vertrag (außer /error und Test-Endpunkten)“. Die Felder der Antwort prüft der `CreateShareTest` (siehe oben). |
| Frontend zeigt nichts zusätzlich | erfüllt | [GeteilteGeschenkideenSeite.vue](../../frontend/src/components/GeteilteGeschenkideenSeite.vue) zeigt je Person nur das Label und je Idee Bild, Titel, „Geplant für: …“ und den Link. Andere Felder der Antwort werden verworfen. | Review, kein automatischer Test im Frontend |
| Frontend lädt nichts zusätzlich | erfüllt | Die Seite ruft nur `GET /api/v1/public/shares/{token}` mit `credentials: 'omit'`, `cache: 'no-store'` und `referrerPolicy: 'no-referrer'` auf. [App.vue](../../frontend/src/App.vue) überspringt auf `/geteilt/…` die Prüfung der Anmeldung (`kontoAbrufen`), es gibt also keinen Abruf von `/account` und kein CSRF-Token (Cross-Site Request Forgery). Bilder nur von derselben Adresse und nur unter dem eigenen Token (`sichererBildlink`). Links nur `http:` und `https:`, mit `rel="noopener noreferrer"`. Kein `localStorage`, kein `sessionStorage`. Die CSP (Content Security Policy) im Caddyfile erlaubt Bilder und Daten nur von `'self'`. | Review, kein automatischer Test im Frontend |

## Prüfung von außen

Datum: 03.12.2026, 15:05 UTC (16:05 Uhr Wiener Zeit). Nur lesend, das Token `AAAAAAAAAAAAAAAAAAAAAA` ist erfunden.

```sh
H=geschenke-manager.2-31-31-144.sslip.io
curl -sS -D - https://$H/api/v1/public/shares/AAAAAAAAAAAAAAAAAAAAAA
curl -sS -I https://$H/geteilt/AAAAAAAAAAAAAAAAAAAAAA
```

| Anfrage | Ergebnis |
|---|---|
| `/api/v1/public/shares/<erfunden>` | 404, Body mit `code` `NOT_FOUND`, Header `Cache-Control: no-store`, `Referrer-Policy: no-referrer`, `X-Robots-Tag: noindex` |
| `/geteilt/<erfunden>` | 200 (Seite der SPA (Single-Page Application)), `Referrer-Policy: no-referrer`, `X-Robots-Tag: noindex, nofollow`, `Cache-Control: no-cache` |

Ein echter Link wurde von außen nicht abgerufen (dafür wäre eine Anmeldung nötig).

## Ergebnis

QZ-10 ist erfüllt. Die öffentliche Antwort enthält nur Labels „Person 1“ … und je Idee Titel, Link, Bild und Anlass.
Das Token hat 128 Bit, steht nur als Hash in der Datenbank, die Abrufe sind begrenzt, und ein falsches Token ergibt 404.
Das Frontend zeigt und lädt nichts darüber hinaus.

Hinweise ohne Mangel gegenüber QZ-10:

- Ein Link läuft nicht ab und lässt sich nicht einzeln widerrufen. Er verschwindet nur mit seinen Ideen, seinen Personen
  oder dem Konto. Verwalten und Widerrufen ist E10.4 (COULD) und nicht umgesetzt.
- Die Zähler der Begrenzung liegen im Arbeitsspeicher und beginnen nach einem Neustart von vorn.
- Für die Ansicht im Frontend gibt es keinen automatischen Test. Das Ergebnis beruht auf dem Review des Codes.
