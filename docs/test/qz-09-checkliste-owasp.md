# QZ-09: Zugangsdaten und Sitzungen – Checkliste OWASP Top 10

*KI-Hinweis: Erstellt durch Backend mit Unterstützung von Claude Code (Anthropic).*

Stand: 03.12.2026, main `b9df0bf`; Rechtsseiten nachgeprüft am 06.12.2026

Prüfer: Rolle Backend

## Gegenstand

Qualitätsziel QZ-09 aus [qualitaetsziele.md](../anforderungen/qualitaetsziele.md): Zugangsdaten und Sitzungen sind
geschützt. Geprüft wird gegen die OWASP (Open Worldwide Application Security Project) Top 10 in der Ausgabe 2021.
Grundlage sind der Code im Repository, die automatischen Tests unter `backend/src/test/java`, die Prüfungen der CI
(Continuous Integration) unter [.github/workflows](../../.github/workflows) und eine Prüfung der Header von außen.

Bewertungen: **erfüllt**, **teilweise**, **nicht zutreffend**, **offen**. Ein Test ist mit Testklasse und Anzeigename
(`@DisplayName`) genannt. Alle genannten Tests laufen bei jedem Pull Request und nach jedem Merge auf `main` im Workflow
[backend.yml](../../.github/workflows/backend.yml) (Schritt „Maven verify“).

## Prüfung von außen

Datum: 03.12.2026, 15:05 UTC (16:05 Uhr Wiener Zeit). Nur lesende Anfragen, keine Anmeldung, keine Last. Das Token
`AAAAAAAAAAAAAAAAAAAAAA` ist erfunden.

```sh
H=geschenke-manager.2-31-31-144.sslip.io
curl -sS -I http://$H/
curl -sS -I https://$H/
curl -sS -D - -o /dev/null https://$H/api/v1/auth/csrf
curl -sS -D - https://$H/api/v1/public/shares/AAAAAAAAAAAAAAAAAAAAAA
curl -sS -I https://$H/geteilt/AAAAAAAAAAAAAAAAAAAAAA
curl -sS -o /dev/null -w "%{http_code}\n" https://$H/impressum
```

| Anfrage | Ergebnis |
|---|---|
| `http://…/` | 308 Permanent Redirect auf `https://…/` |
| `https://…/` | 200, `Strict-Transport-Security: max-age=31536000`, `Content-Security-Policy` mit `default-src 'self'` und `frame-ancestors 'none'`, `X-Content-Type-Options: nosniff`, kein Header `Server` |
| `https://…/api/v1/auth/csrf` | 204, Cookie `XSRF-TOKEN` mit `Path=/` und `Secure`, ohne `HttpOnly` (gewollt). Dazu `X-Frame-Options: DENY` und `Cache-Control: no-cache, no-store, max-age=0, must-revalidate` |
| `https://…/api/v1/public/shares/<erfunden>` | 404 `NOT_FOUND` im Fehlerformat, `Cache-Control: no-store`, `Referrer-Policy: no-referrer`, `X-Robots-Tag: noindex` |
| `https://…/geteilt/<erfunden>` | 200 (Seite der SPA (Single-Page Application)), `Referrer-Policy: no-referrer`, `X-Robots-Tag: noindex, nofollow` |
| `https://…/impressum`, `/datenschutz`, `/cookies` | am 03.12. je **404**, am 06.12.2026 (00:07 Uhr Wiener Zeit) je 200 mit `Content-Security-Policy` |

Nebenbefund: Die Umleitung auf Port 80 nennt `Server: Caddy`. Über HTTPS (Hypertext Transfer Protocol Secure) fehlt
der Header wie vorgesehen. Das ist ohne Folgen für die Sicherheit, aber uneinheitlich.

## Zielwerte von QZ-09

| Zielwert | Ergebnis | Maßnahme | Nachweis |
|---|---|---|---|
| Passwörter mindestens 15 Zeichen, keine Komplexitätsregeln | erfüllt | [AccountSeeder](../../backend/src/main/java/geschenkemanager/account/AccountSeeder.java) prüft beim Start nur die Länge (15 bis 128 Zeichen). Es gibt keine Regel zu Ziffern oder Sonderzeichen. Konten kommen nur aus den Einstellungen am Server (keine Selbstregistrierung, kein Passwortwechsel in der Anwendung). | `AccountSeedTest` „R.4, Gegenprobe: gültige Konten (Passwort genau 15 Zeichen) → Anwendung startet“ und „R.4, QZ-09: ungültiges Konto → Anwendung startet nicht, Meldung nennt geschenke.accounts“ (Fall „Passwort mit 14 Zeichen“) |
| Gesalzener Hash mit Argon2id | erfüllt | [SecurityConfiguration](../../backend/src/main/java/geschenkemanager/account/SecurityConfiguration.java), Bean `passwordEncoder`: `Argon2PasswordEncoder.defaultsForSpringSecurity_v5_8()`. Das Salz erzeugt Spring Security je Hash zufällig. Spalte `password_hash` in [V1__konten.sql](../../backend/src/main/resources/db/migration/V1__konten.sql), kein Klartext. | `PasswordEncoderTest` „QZ-09: Hash im Format Argon2id ($argon2id$…)“. `AccountSeedTest` „R.4, QZ-09: geändertes Passwort in den Einstellungen → beim nächsten Start neuer Hash, das alte Passwort gilt nicht mehr“. Das Salz selbst prüft kein Test (Voreinstellung der Bibliothek). |
| Begrenzung der Anmeldeversuche | erfüllt | [LoginAttempts](../../backend/src/main/java/geschenkemanager/account/LoginAttempts.java): je Benutzername 5 Fehlversuche in 15 Minuten, je Adresse 20. Danach 429 `TOO_MANY_ATTEMPTS` mit `Retry-After`. IPv6 zählt je /64-Netz ([ClientAddress](../../backend/src/main/java/geschenkemanager/common/ClientAddress.java)). | `LoginLockoutTest`, z. B. „QZ-09: 5 Fehlversuche → je 401, der 6. Versuch → 429 TOO_MANY_ATTEMPTS mit Retry-After 1–900 s; gilt auch für einen unbekannten Benutzernamen (Sperre verrät keine Namen)“. `LoginAddressLockoutTest`, z. B. „QZ-09: 20 Fehlversuche von derselben Adresse mit verschiedenen Benutzernamen (auch aus verschiedenen Browsern) → je 401, der 21. Versuch → 429 TOO_MANY_ATTEMPTS mit Retry-After 900 s“. `UntrustedConnectionTest` „QZ-09: 20 Fehlversuche mit 20 verschiedenen X-Forwarded-For von einer nicht vertrauten Verbindung → der 21. → 429, weil die Adresse der Verbindung zählt“ |
| Nur HTTPS: Umleitung HTTP → HTTPS | erfüllt | [Caddyfile](../../deploy/Caddyfile): Caddy holt das Zertifikat selbst und leitet `http` auf `https` um. | Prüfung von außen: 308 auf `https://…/` |
| Nur HTTPS: HSTS (HTTP Strict Transport Security) | erfüllt | [Caddyfile](../../deploy/Caddyfile), Block `kopfzeilen`: `Strict-Transport-Security "max-age={$GM_HSTS_SEKUNDEN}"` | Prüfung von außen: `max-age=31536000` (ein Jahr) auf `/`, `/api/v1/auth/csrf` und `/api/v1/public/…` |
| Nur HTTPS: Cookies mit `Secure` | erfüllt | `server.forward-headers-strategy=native` in [application.properties](../../backend/src/main/resources/application.properties): Hinter Caddy erkennt das Backend HTTPS und setzt `Secure`. | `ProxyCookieTest` „QZ-09: Login über HTTPS hinter dem Proxy → GM_SESSION und neues XSRF-TOKEN mit Secure“. Prüfung von außen: `XSRF-TOKEN` mit `Secure`. `GM_SESSION` ist von außen nicht geprüft (dafür wäre eine Anmeldung nötig). |
| CSRF-Schutz (Cross-Site Request Forgery) | erfüllt | [SecurityConfiguration](../../backend/src/main/java/geschenkemanager/account/SecurityConfiguration.java): Token im Cookie `XSRF-TOKEN`, Rückgabe im Header `X-XSRF-TOKEN`, Prüfung vor der Anmeldung. Auch der Login braucht das Token. Sitzungs-Cookie mit `SameSite=Lax`. | `CsrfTest`, z. B. „Vertrag login, QZ-09 (Login-CSRF): Login ohne X-XSRF-TOKEN → 403 CSRF_INVALID“, „Vertrag Problem CSRF_INVALID: angemeldet, aber ändernde Anfrage ohne Token → 403“, „QZ-09: ohne Anmeldung und ohne Token → 403 CSRF_INVALID (CSRF zuerst)“. `SessionTest` „Vertrag securitySchemes, QZ-09: Login setzt GM_SESSION mit HttpOnly und SameSite=Lax“ |
| Seiten ohne Anmeldung geprüft: Teilen-Links | erfüllt | Freigabe nur für `/api/v1/auth/csrf`, `/api/v1/auth/login` und `/api/v1/public/**` ([SecurityConfiguration](../../backend/src/main/java/geschenkemanager/account/SecurityConfiguration.java)). Review der Teilen-Ansicht in [qz-10-review-teilen-ansicht.md](qz-10-review-teilen-ansicht.md). | `PublicShareTest`, `ShareImageTest`, `PublicShareRateLimitTest`, `PublicShareEncodedPathTest`. Prüfung von außen: falsches Token → 404 mit den drei Datenschutz-Headern |
| Seiten ohne Anmeldung geprüft: Rechtsseiten (Impressum, Datenschutz, Cookies) | erfüllt | Das [Caddyfile](../../deploy/Caddyfile) liefert `/impressum`, `/datenschutz` und `/cookies` aus dem Ordner `seiten/` am Server aus. Statische Seiten ohne Skripte und ohne Inhalte von fremden Adressen. | Prüfung von außen am 06.12.2026: alle drei Adressen 200 (am 03.12. noch 404) |
| Checkliste abgearbeitet | teilweise | Diese Datei | Zwei Kategorien teilweise (A06, A09, siehe unten) |

## Checkliste OWASP Top 10 (2021)

| Kategorie | Bewertung | Maßnahme im System | Nachweis |
|---|---|---|---|
| A01 Broken Access Control (fehlerhafte Zugriffskontrolle) | erfüllt | Alles außer Login, CSRF-Token und `/public` nur angemeldet, auch unbekannte Adressen ([SecurityConfiguration](../../backend/src/main/java/geschenkemanager/account/SecurityConfiguration.java)). Jede Abfrage enthält die Konto-ID, fremde Daten ergeben 404 (z. B. [GiftRepository](../../backend/src/main/java/geschenkemanager/gift/GiftRepository.java)). Sitzungen gelöschter oder gesperrter Konten enden im [ActiveAccountFilter](../../backend/src/main/java/geschenkemanager/account/ActiveAccountFilter.java). Keine Rollen (R.4). | `SessionTest` „R.4: ohne Anmeldung auch bei unbekannter Adresse 401, nicht 404 (verrät keine Adressen)“. `PersonDataSeparationTest`, z. B. „QZ-08: fremde Person ändern → 404 NOT_FOUND, bei Konto A unverändert“. `GiftImageTest` „QZ-08: bert kann annas Bild nicht abrufen (404), auch nicht über annas imageUrl“. `DeleteAccountTest` „R.7, Vertrag deleteAccount: beendet alle Sitzungen – die löschende und eine zweite Sitzung (anderer Browser) → 401 NOT_AUTHENTICATED“ |
| A02 Cryptographic Failures (Schwächen der Kryptografie) | erfüllt | HTTPS mit HSTS über Caddy. Passwörter als Argon2id-Hash. Teilen-Token mit 128 Bit aus `SecureRandom`, gespeichert nur als SHA-256-Hash ([ShareService](../../backend/src/main/java/geschenkemanager/share/ShareService.java)). Datenbank nur im internen Docker-Netz ([compose.yaml](../../deploy/compose.yaml)). | Zielwerte oben. `CreateShareTest` „Regel Backend: Token nur als SHA-256-Hash gespeichert – das Token selbst steht in keiner Zeile von share, der Hash (hex oder Base64) schon“. Nicht geprüft: Verschlüsselung der Sicherungen auf der Platte. |
| A03 Injection (Einschleusen von Code, auch XSS (Cross-Site Scripting)) | erfüllt | Alle SQL-Abfragen (Structured Query Language) über `JdbcClient` mit benannten Parametern. Nur feste Textteile werden verkettet (Filter in [GiftRepository](../../backend/src/main/java/geschenkemanager/gift/GiftRepository.java)). Bildumwandlung mit `ProcessBuilder` und Argumentliste, ohne Shell ([ImageConverter](../../backend/src/main/java/geschenkemanager/image/ImageConverter.java)). Links nur `http://` oder `https://` ([GiftService](../../backend/src/main/java/geschenkemanager/gift/GiftService.java)). CSP (Content Security Policy) `script-src 'self'` im [Caddyfile](../../deploy/Caddyfile). | `CreateGiftTest` „Vertrag GiftCreate url (nur http/https, höchstens 2000): sonst 400 INVALID_URL bzw. TOO_LONG“ (Fall `javascript:alert(1)`). `LoginTest` „QZ-09: Steuerzeichen (Nullzeichen) im Benutzernamen → 400 MALFORMED, kein Fehler im Server“. Gegen SQL-Injection gibt es keinen eigenen Test, Nachweis ist das Code-Review dieser Prüfung. CSP von außen gemessen. |
| A04 Insecure Design (unsicherer Entwurf) | erfüllt | Begrenzung der Anmeldeversuche und der öffentlichen Abrufe ([PublicRateLimit](../../backend/src/main/java/geschenkemanager/share/PublicRateLimit.java)). Größe jeder Anfrage begrenzt ([RequestSizeFilter](../../backend/src/main/java/geschenkemanager/common/RequestSizeFilter.java), 64 KiB, Bilder 15 MiB). Teilen-Link als Snapshot mit eigenem DTO (Data Transfer Object) [PublicShare](../../backend/src/main/java/geschenkemanager/share/PublicShare.java). Gleiche Antwort für unbekannten Benutzer und falsches Passwort. | `LoginTest` „R.4, QZ-09, Vertrag login BAD_CREDENTIALS: unbekannter Benutzer und falsches Passwort → beide 401, gleicher Status, Content-Type und Body“. `LoginTest` „Vertrag Problem MALFORMED_REQUEST: Body über 64 KB am Login (Passwort mit 70 000 Zeichen) → 400, nicht VALIDATION_FAILED“. `PublicShareRateLimitTest`. Ein schriftliches Bedrohungsmodell gibt es nicht. |
| A05 Security Misconfiguration (Fehlkonfiguration) | erfüllt | Header `Content-Security-Policy`, `X-Content-Type-Options`, `Strict-Transport-Security`, Header `Server` entfernt ([Caddyfile](../../deploy/Caddyfile)). Spring Security setzt `X-Frame-Options: DENY`. Keine statischen Dateien aus dem Backend (`spring.web.resources.add-mappings=false`). Kein Actuator im [pom.xml](../../backend/pom.xml). Fehler ohne technische Einzelheiten ([ApiExceptionHandler](../../backend/src/main/java/geschenkemanager/common/ApiExceptionHandler.java)). | `NotFoundAndMethodTest` „Vertrag Problem INTERNAL_ERROR, QZ-09: unerwarteter Fehler → 500 ohne technische Einzelheiten“. Prüfung von außen (Header). Nebenbefund `Server: Caddy` auf Port 80, siehe oben. |
| A06 Vulnerable and Outdated Components (Bestandteile mit bekannten Lücken) | **teilweise** | [dependabot.yml](../../.github/dependabot.yml): wöchentlich Maven, GitHub Actions, Dockerfiles und Compose-Dateien. Trivy prüft die Images `backend` und `web` vor jeder Auslieferung ([deploy.yml](../../.github/workflows/deploy.yml)) und das Image `web` bei jeder Änderung an Frontend, `Caddyfile` oder `web.Dockerfile` ([frontend.yml](../../.github/workflows/frontend.yml)), Abbruch bei Lücken HIGH und CRITICAL mit vorhandener Korrektur. | CI-Läufe dieser Workflows. **Lücke:** Die npm-Pakete des Frontends stehen nicht in Dependabot, und es läuft kein `npm audit`. Das Image `web` enthält nur das gebaute Frontend, Trivy sieht diese Pakete deshalb nicht. |
| A07 Identification and Authentication Failures (Anmeldung und Sitzung) | erfüllt | Passwortregeln, Argon2id und Sperre (Zielwerte oben). Neue Sitzungs-ID beim Login, Sitzung beendet beim Abmelden ([AuthController](../../backend/src/main/java/geschenkemanager/account/AuthController.java)). Sitzung läuft nach 30 Minuten ohne Anfrage ab, Cookie `GM_SESSION` mit `HttpOnly`, nur als Cookie, nie in der Adresse ([application.properties](../../backend/src/main/resources/application.properties)). | `SessionTest` „Vertrag login, QZ-09: Login wechselt die Session-ID; die alte Sitzung ist danach ungültig“ und „Vertrag logout, R.7, QZ-09: 204, danach nicht mehr angemeldet, auch nicht mit einer kopierten Session-ID“. `AccountSeedTest` „R.4, QZ-09: Konto steht nicht mehr in den Einstellungen → nach dem nächsten Start keine Anmeldung mehr (wie unbekannt); wieder eingetragen geht sie wieder“. Der Ablauf nach 30 Minuten ist nur konfiguriert, nicht getestet. |
| A08 Software and Data Integrity Failures (Integrität von Software und Daten) | erfüllt | Fremde Actions auf Commit-Hash festgelegt, Images von gitleaks und Trivy über Prüfwert (`@sha256:…`) in [backend.yml](../../.github/workflows/backend.yml), [deploy.yml](../../.github/workflows/deploy.yml) und [frontend.yml](../../.github/workflows/frontend.yml). gitleaks durchsucht die ganze Historie nach Zugangsdaten. Auslieferung nur nach grünem Workflow „Backend“ auf `main`. Konten und Passwörter stehen nur in der Datei `secrets/konten.properties` am Server ([AccountProperties](../../backend/src/main/java/geschenkemanager/account/AccountProperties.java)). | CI-Job „Zugangsdaten (gitleaks)“ in [backend.yml](../../.github/workflows/backend.yml). SpotBugs im Schritt „Maven verify“ (Schwelle Medium, [pom.xml](../../backend/pom.xml)). SpotBugs läuft ohne die Sicherheitsregeln von FindSecBugs. |
| A09 Security Logging and Monitoring Failures (Protokollierung und Überwachung) | **teilweise** | Unerwartete Fehler werden mit Adresse und Stacktrace protokolliert ([ApiExceptionHandler](../../backend/src/main/java/geschenkemanager/common/ApiExceptionHandler.java)). Container-Protokolle sind in der Größe begrenzt ([compose.yaml](../../deploy/compose.yaml)). | **Lücke:** Fehlversuche bei der Anmeldung und Sperren werden nicht protokolliert ([AuthController](../../backend/src/main/java/geschenkemanager/account/AuthController.java) schreibt kein Log). Der [Caddyfile](../../deploy/Caddyfile) hat kein Zugriffsprotokoll. Eine Alarmierung gibt es nicht. Für den Umfang des Projekts vertretbar, aber nicht erfüllt. |
| A10 Server-Side Request Forgery (SSRF, Anfragen des Servers an fremde Adressen) | nicht zutreffend | Der Server ruft keine Adressen ab. Links an Einträgen werden nur gespeichert und angezeigt. Im Code unter `backend/src/main/java` gibt es keinen HTTP-Client (Suche nach `HttpClient`, `RestClient`, `RestTemplate`, `WebClient`, `URLConnection` ohne Treffer). | Code-Review |

## Ergebnis

QZ-09 ist für Passwörter, Hash, Begrenzung der Anmeldeversuche, HTTPS, CSRF-Schutz, Teilen-Links und Rechtsseiten
erfüllt und belegt. Die Rechtsseiten lieferten am 03.12.2026 noch 404 und sind seit 06.12.2026 online. Teilweise
erfüllt bzw. nicht eigens getestet sind:

1. **A06 teilweise:** npm-Pakete des Frontends ohne Dependabot und ohne `npm audit`.
2. **A09 teilweise:** keine Protokollierung von Fehlversuchen und Sperren, kein Zugriffsprotokoll.
3. Nicht eigens getestet: das Salz des Hashes (Voreinstellung der Bibliothek) und der Ablauf der Sitzung nach 30 Minuten.
   `GM_SESSION` mit `Secure` ist nur im Test belegt, nicht von außen.
