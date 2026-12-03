# Testfälle Backend

*KI-Hinweis: Erstellt durch Backend mit Unterstützung von Claude Code (Anthropic).*

Stand: 30.11.2026, Commit `b9df0bf`. Alle automatisierten Testfälle des Backends mit Anzeigenamen, je Testklasse. Vorbedingung, Eingabe und erwartetes Ergebnis stehen im Anzeigenamen (Muster „Anforderung: Situation → erwartetes Ergebnis“) und ausführlich im Testcode. Ergebnis: [Testzuordnung](testzuordnung.md).


## Grundgerüst: Start der Anwendung

[`ApplicationStartTest`](../../backend/src/test/java/geschenkemanager/ApplicationStartTest.java)

1. Testgrundlage: Anwendung startet und erreicht PostgreSQL 18 im Container

## Konten: Prüfung der Konten beim Start

[`AccountSeedTest`](../../backend/src/test/java/geschenkemanager/account/AccountSeedTest.java)

1. R.4, Gegenprobe: gültige Konten (Passwort genau 15 Zeichen) → Anwendung startet
2. R.4, QZ-09: ungültiges Konto → Anwendung startet nicht, Meldung nennt geschenke.accounts
3. R.4: doppelter Benutzername → Anwendung startet nicht
4. R.4, E3.1: zweiter Start gegen dieselbe Datenbank → kein doppeltes Konto, die festen Anlässe bleiben je einmal
5. R.4, QZ-09: geändertes Passwort in den Einstellungen → beim nächsten Start neuer Hash, das alte Passwort gilt nicht mehr
6. R.4, QZ-09: Konto steht nicht mehr in den Einstellungen → nach dem nächsten Start keine Anmeldung mehr (wie unbekannt); wieder eingetragen geht sie wieder

## CSRF-Schutz

[`CsrfTest`](../../backend/src/test/java/geschenkemanager/account/CsrfTest.java)

1. Vertrag getCsrf: 204 ohne Body, setzt XSRF-TOKEN (nicht HttpOnly, Pfad /)
2. Vertrag login, QZ-09 (Login-CSRF): Login ohne X-XSRF-TOKEN → 403 CSRF_INVALID
3. Vertrag login, QZ-09: Login mit falschem X-XSRF-TOKEN → 403 CSRF_INVALID
4. Vertrag login, QZ-09: Login ganz ohne CSRF-Cookie (nur Header) → 403 CSRF_INVALID
5. Vertrag login: Antwort setzt ein neues XSRF-TOKEN
6. Vertrag login, QZ-09: Nach dem Login passt das Token von vorher nicht mehr zum neuen Cookie → 403; mit dem neuen Token aus dem Cookie geht die Anfrage durch
7. Vertrag logout: Antwort setzt ein neues XSRF-TOKEN
8. Vertrag logout, QZ-09: Nach dem Abmelden passt das Token von vorher nicht mehr zum neuen Cookie → Login damit 403; mit dem neuen Token aus dem Cookie geht der Login durch
9. Vertrag Problem CSRF_INVALID: angemeldet, aber ändernde Anfrage ohne Token → 403
10. QZ-09: ohne Anmeldung und ohne Token → 403 CSRF_INVALID (CSRF zuerst)

## Konto: löschen mit Bildern

[`DeleteAccountImagesTest`](../../backend/src/test/java/geschenkemanager/account/DeleteAccountImagesTest.java)

1. QZ-11: Konto mit Bild am Eintrag und Kopie im Teilen-Link löschen → beide Dateien weg; das Bild von anna bleibt

## Konto: löschen

[`DeleteAccountTest`](../../backend/src/test/java/geschenkemanager/account/DeleteAccountTest.java)

1. R.7, QZ-11: 204 ohne Body; danach keine Zeile mehr mit einer Kennung des Kontos (Konto, Personen, Zuweisungen, Anlässe, Einträge, Aufgaben, Meldungen, Teilen-Links), Link → 404, Anmeldung → 401
2. R.7, Vertrag deleteAccount: beendet alle Sitzungen – die löschende und eine zweite Sitzung (anderer Browser) → 401 NOT_AUTHENTICATED
3. QZ-08, QZ-11: andere Konten bleiben unberührt (Personen, Einträge, Meldungen, Teilen-Link, Sitzung)
4. Regel Backend: nach einem Neustart legt der Kontenabgleich das gelöschte Testkonto leer wieder an (nur Geburtstag und Weihnachten, keine Personen, keine Meldungen)

## Anmeldung: Fehlversuchssperre je Client-Adresse

[`LoginAddressLockoutTest`](../../backend/src/test/java/geschenkemanager/account/LoginAddressLockoutTest.java)

1. QZ-09: 20 Fehlversuche von derselben Adresse mit verschiedenen Benutzernamen (auch aus verschiedenen Browsern) → je 401, der 21. Versuch → 429 TOO_MANY_ATTEMPTS mit Retry-After 900 s
2. QZ-09, Grenzwert: während der Sperre der Adresse auch mit richtigem Passwort eines echten Kontos 429; genau 15:00 Minuten nach dem 20. Fehlversuch wieder 200
3. QZ-09, Grenzwert: Retry-After nennt die restlichen Sekunden der Sperre der Adresse; 14:59 Minuten nach dem 20. Fehlversuch → Retry-After 1 s
4. QZ-09: eine erfolgreiche Anmeldung setzt den Zähler der Adresse NICHT zurück (kein Zurücksetzen mit eigenem Konto)
5. QZ-09: Die Sperre gilt nur für diese Adresse; von einer anderen Adresse geht es weiter
6. QZ-09: Versuche während der Sperre der Adresse verlängern sie nicht
7. QZ-09: Fehlversuche älter als 15 Minuten zählen nicht mehr; gleitendes Fenster – es zählen die Fehlversuche der letzten 15 Minuten, nicht ein fester Abschnitt ab dem ersten Fehlversuch
8. QZ-09, Grenzwert: ein Fehlversuch der Adresse, der genau 15:00 Minuten alt ist, zählt nicht mehr
9. QZ-09, Grenzwert: ein Fehlversuch der Adresse, der 14:59 Minuten alt ist, zählt noch (1 + 19 Fehlversuche → danach 429)
10. QZ-09: Nach Ablauf der Sperre der Adresse beginnt ihr Zähler bei null: wieder 20 Fehlversuche mit je 401, erst der 21. → 429
11. QZ-09: Eingabefehler (400) zählen nicht als Fehlversuch der Adresse
12. QZ-09: Abweisungen wegen der Sperre eines Benutzernamens (429) zählen nicht als Fehlversuch der Adresse
13. QZ-09: Von einer gesperrten Adresse abgewiesene Versuche (429) zählen nicht für den Benutzernamen; derselbe Name meldet sich danach von einer anderen Adresse mit richtigem Passwort an (200)
14. QZ-09: Sind Adresse und Benutzername gesperrt, nennt Retry-After die längere Restzeit – hier die des Benutzernamens (900 s statt 600 s)
15. QZ-09: Sind Adresse und Benutzername gesperrt, nennt Retry-After die längere Restzeit – hier die der Adresse (900 s statt 600 s)
16. QZ-09: Mehrere Adressen in X-Forwarded-For: es zählt die rechteste (von Caddy angehängt); 20 Fehlversuche mit wechselnder linker Adresse → der 21. → 429
17. QZ-09, Gegenprobe: Mehrere Adressen in X-Forwarded-For mit gleicher linker und jeweils neuer rechter Adresse → auch der 21. Versuch → 401 (die linke zählt nicht)
18. QZ-09: Ohne X-Forwarded-For gilt die Adresse der Verbindung; 20 Fehlversuche ohne den Header → der 21. → 429, Clients mit eigener Adresse im Header sind nicht betroffen
19. QZ-09: IPv6 zählt je /64-Präfix; 20 Fehlversuche von wechselnden Adressen desselben /64 → der 21. von einer weiteren Adresse daraus → 429
20. QZ-09: IPv6 – Adressen desselben /64 zählen in jeder Schreibweise gemeinsam (gekürzt, ausgeschrieben mit Nullen, Großbuchstaben)
21. QZ-09: IPv6 – die Sperre eines /64 betrifft das benachbarte /64 nicht (401, Anmeldung 200)

## Anmeldung: Fehlversuchssperre je Benutzername

[`LoginLockoutTest`](../../backend/src/test/java/geschenkemanager/account/LoginLockoutTest.java)

1. QZ-09: 5 Fehlversuche → je 401, der 6. Versuch → 429 TOO_MANY_ATTEMPTS mit Retry-After 1–900 s; gilt auch für einen unbekannten Benutzernamen (Sperre verrät keine Namen)
2. QZ-09, Grenzwert: während der Sperre auch mit richtigem Passwort 429; genau 15:00 Minuten nach dem 5. Fehlversuch wieder 200
3. QZ-09: Retry-After nennt die restlichen Sekunden bis zum Ende der Sperre
4. QZ-09: erfolgreiche Anmeldung setzt den Zähler zurück
5. QZ-09: Fehlversuche älter als 15 Minuten zählen nicht mehr (gleitendes Fenster)
6. QZ-09: Die Sperre gilt nur für diesen Benutzernamen; ein anderes Konto kommt hinein
7. QZ-09, Grenzwert: ein Fehlversuch, der genau 15:00 Minuten alt ist, zählt nicht mehr
8. QZ-09: gleitendes Fenster – es zählen die Fehlversuche der letzten 15 Minuten, nicht ein fester Abschnitt ab dem ersten Fehlversuch
9. QZ-09: Versuche während der Sperre verlängern sie nicht
10. QZ-09: Eingabefehler (400) zählen nicht als Fehlversuch

## Anmeldung: Login

[`LoginTest`](../../backend/src/test/java/geschenkemanager/account/LoginTest.java)

1. R.4, Vertrag login: richtiges Passwort → 200 application/json mit Konto (username, displayName, testAccount)
2. R.4, Vertrag Account: testAccount ist false bei einem Konto, das kein Testkonto ist
3. R.4, QZ-09, Vertrag login BAD_CREDENTIALS: unbekannter Benutzer und falsches Passwort → beide 401, gleicher Status, Content-Type und Body
4. QZ-09: Benutzername mit anderer Groß-/Kleinschreibung → 401 BAD_CREDENTIALS
5. QZ-09: Benutzername mit Leerzeichen am Ende ("emil ") → 401, wird nicht getrimmt
6. QZ-09: leeres Passwort → 401 BAD_CREDENTIALS, kein Eingabefehler
7. Vertrag LoginRequest, Grenzwert: falsches Passwort mit genau 128 Zeichen → 401, kein Eingabefehler
8. Vertrag LoginRequest, Grenzwert: Benutzername mit genau 64 Zeichen → 401, kein Eingabefehler
9. R.4: Nach einem fehlgeschlagenen Login ist man nicht angemeldet
10. Vertrag Problem REQUIRED: username fehlt, ist null, leer oder nur Leerzeichen → 400
11. Vertrag Problem REQUIRED: password fehlt oder ist null → 400
12. Vertrag Problem MALFORMED: username als Zahl (123) → 400 an username
13. Vertrag Problem MALFORMED_REQUEST: kaputtes JSON am Login → 400
14. Vertrag LoginRequest maxLength 64: username mit 65 Zeichen → 400 TOO_LONG
15. Vertrag LoginRequest maxLength 128: password mit 129 Zeichen → 400 TOO_LONG
16. QZ-09: Steuerzeichen (Nullzeichen) im Benutzernamen → 400 MALFORMED, kein Fehler im Server
17. Vertrag Problem MALFORMED_REQUEST: Body über 64 KB am Login (Passwort mit 70 000 Zeichen) → 400, nicht VALIDATION_FAILED

## Konten: Passwort-Hash Argon2id

[`PasswordEncoderTest`](../../backend/src/test/java/geschenkemanager/account/PasswordEncoderTest.java)

1. QZ-09: Hash im Format Argon2id ($argon2id$…)

## Anmeldung: Secure-Cookies hinter dem Reverse-Proxy

[`ProxyCookieTest`](../../backend/src/test/java/geschenkemanager/account/ProxyCookieTest.java)

1. QZ-09: GET /auth/csrf über HTTPS hinter dem Proxy → XSRF-TOKEN mit Secure
2. QZ-09: Login über HTTPS hinter dem Proxy → GM_SESSION und neues XSRF-TOKEN mit Secure
3. Testwerkzeug (Rauchtest): ApiClient.viaHttps() schickt die Secure-Cookies zurück; die Sitzung trägt (GET /account → 200, Logout → 204)
4. Lokale Entwicklung: GET /auth/csrf über http (ohne X-Forwarded-Proto) → XSRF-TOKEN ohne Secure
5. Lokale Entwicklung: Login über http (ohne X-Forwarded-Proto) → GM_SESSION und XSRF-TOKEN ohne Secure

## Anmeldung: Sitzung, Konto, Abmelden

[`SessionTest`](../../backend/src/test/java/geschenkemanager/account/SessionTest.java)

1. Vertrag getAccount: ohne Anmeldung → 401 NOT_AUTHENTICATED
2. R.4: ohne Anmeldung auch bei unbekannter Adresse 401, nicht 404 (verrät keine Adressen)
3. Vertrag getAccount, R.4, QZ-08: zwei Konten gleichzeitig – jedes bekommt 200 mit dem eigenen Konto
4. Vertrag securitySchemes, QZ-09: Login setzt GM_SESSION mit HttpOnly und SameSite=Lax
5. Vertrag securitySchemes: Die Sitzung heißt GM_SESSION, kein JSESSIONID
6. QZ-09, Gegenprobe: das Sitzungs-Cookie gilt auch in einem zweiten Client
7. Vertrag login, QZ-09: Login wechselt die Session-ID; die alte Sitzung ist danach ungültig
8. Vertrag logout, R.7, QZ-09: 204, danach nicht mehr angemeldet, auch nicht mit einer kopierten Session-ID
9. R.7, Vertrag logout: Abmelden betrifft nur diese Sitzung, nicht die Sitzung desselben Kontos anderswo
10. R.4, Vertrag logout: ohne Anmeldung (mit gültigem Token) → 401 NOT_AUTHENTICATED

## Anmeldung: Proxy-Header von einer nicht vertrauten Verbindung werden übergangen

[`UntrustedConnectionTest`](../../backend/src/test/java/geschenkemanager/account/UntrustedConnectionTest.java)

1. QZ-09: X-Forwarded-Proto: https von einer nicht vertrauten Verbindung → XSRF-TOKEN ohne Secure
2. QZ-09: 20 Fehlversuche mit 20 verschiedenen X-Forwarded-For von einer nicht vertrauten Verbindung → der 21. → 429, weil die Adresse der Verbindung zählt

## Grundgerüst: Uhr und Zeitzone Europe/Vienna

[`ClockTest`](../../backend/src/test/java/geschenkemanager/common/ClockTest.java)

1. QZ-17: Die Anwendung hat eine eigene Clock-Bean mit Zone Europe/Vienna

## Textfelder: Steuerzeichen am Rand und in der Mitte

[`ControlCharacterTest`](../../backend/src/test/java/geschenkemanager/common/ControlCharacterTest.java)

1. Regel Backend: Steuerzeichen U+001F am Anfang, am Ende oder in der Mitte → 400 MALFORMED am Feld, nichts angelegt
2. Regel Backend: Tabulator oder Zeilenumbruch am Rand eines einzeiligen Feldes → 400 MALFORMED (nicht getrimmt)
3. Regel Backend: Notiz und Beschreibung dürfen Tabulator und Zeilenumbruch enthalten; am Rand werden sie getrimmt

## Fehlerformat: Anfrage nicht lesbar (MALFORMED_REQUEST)

[`MalformedRequestTest`](../../backend/src/test/java/geschenkemanager/common/MalformedRequestTest.java)

1. Vertrag Problem MALFORMED_REQUEST: kein gültiges JSON → 400
2. Vertrag Problem MALFORMED_REQUEST: leerer Body, obwohl der Endpunkt einen verlangt → 400
3. Vertrag Problem MALFORMED_REQUEST: gültiges JSON, aber eine Liste statt eines Objekts → 400
4. Vertrag Problem MALFORMED_REQUEST: falscher Content-Type (text/plain) → 400 (für 415 kennt der Vertrag nur UNSUPPORTED_IMAGE)
5. Vertrag Problem MALFORMED_REQUEST: Body ganz ohne Content-Type → 400

## Fehlerformat: Adresse, Methode, unerwarteter Fehler

[`NotFoundAndMethodTest`](../../backend/src/test/java/geschenkemanager/common/NotFoundAndMethodTest.java)

1. Vertrag Problem NOT_FOUND: angemeldet ist eine unbekannte Adresse 404
2. Vertrag Problem METHOD_NOT_ALLOWED: Methode für diese Adresse nicht vorgesehen → 405
3. Vertrag Problem INTERNAL_ERROR, QZ-09: unerwarteter Fehler → 500 ohne technische Einzelheiten

## Fehlerformat: Eingabefehler je Feld (VALIDATION_FAILED)

[`ValidationErrorTest`](../../backend/src/test/java/geschenkemanager/common/ValidationErrorTest.java)

1. Vertrag Problem REQUIRED: Pflichtfeld nur Leerzeichen
2. Vertrag Problem TOO_LONG: Text länger als erlaubt (@Size max)
3. Vertrag Problem, Grenzwert: genau maximale Länge ist erlaubt
4. Vertrag Problem MALFORMED: Datum nicht als YYYY-MM-DD
5. Vertrag Problem MALFORMED, streng: Zahl als Text ("5") wird nicht umgewandelt
6. Vertrag Problem MALFORMED, streng: Kommazahl (3.7) für ein Ganzzahlfeld wird nicht abgeschnitten
7. Vertrag Problem MALFORMED, streng: Zahl (123) für ein Textfeld wird nicht umgewandelt
8. Vertrag Problem MALFORMED: keine gültige UUID im Body
9. Vertrag Problem MALFORMED, Liste: ungültiger Eintrag heißt refs[1]

## Vertrag OpenAPI: openapi.yaml ↔ Endpunkte der Anwendung

[`OpenApiContractTest`](../../backend/src/test/java/geschenkemanager/contract/OpenApiContractTest.java)

1. Vertrag OpenAPI: Jeder Endpunkt der Anwendung steht im Vertrag (außer /error und Test-Endpunkten)
2. Vertrag OpenAPI: Jeder Vertragsendpunkt ist umgesetzt oder steht auf der Liste „noch nicht umgesetzt“
3. Vertrag OpenAPI: Umgesetzte Endpunkte stehen nicht mehr auf der Liste „noch nicht umgesetzt“
4. Vertrag OpenAPI: Die Liste „noch nicht umgesetzt“ enthält nur operationIds aus dem Vertrag
5. Vertrag OpenAPI, Gegenprobe: Der Vertrag wurde gelesen (40 Operationen in Fassung 1.1.0)
6. Vertrag OpenAPI, Gegenprobe: Endpunkte werden ausgelesen, mit Präfix /api/v1 aus Spring MVC und Pfadvariablen als {}

## Einträge: Idee umwandeln

[`ConvertGiftTest`](../../backend/src/test/java/geschenkemanager/gift/ConvertGiftTest.java)

1. E9.1, E4.2: Idee mit eigenen Aufgaben → IN_PROGRESS mit dem neuen Anlass (ersetzt „geplant für“); Aufgaben bleiben mit IDs und Reihenfolge, offen
2. Regel Backend: Person muss dem Anlass nicht zugewiesen sein – Geburtstag mit Geburtsdatum genügt
3. Vertrag convertGift INVALID_TRANSITION: nur aus IDEA – sonst 409, unverändert
4. Vertrag convertGift NO_BIRTHDAY: Geburtstag bei Person ohne Geburtstag → 409, bleibt Idee
5. Vertrag convertGift OCCASION_IN_PAST: einmaliger Anlass gestern → 409; heute → 200 (Grenzwert)
6. QZ-17: 21.11. 23:30 UTC ist in Wien schon der 22.11. → einmaliger Anlass am 21.11. vorbei (409)
7. Vertrag ConvertRequest (occasionId Pflicht): fehlt oder null → 400 REQUIRED
8. QZ-08, Vertrag Problem UNKNOWN_REFERENCE: Anlass unbekannt oder von bert → 400 an occasionId
9. Regel Backend Prüfreihenfolge: vergangenes Geschenk ohne occasionId → 400 vor 409; mit vorbeigegangenem Anlass → INVALID_TRANSITION vor OCCASION_IN_PAST
10. QZ-08, Vertrag convertGift NOT_FOUND: Eintrag eines anderen Kontos → 404, auch ohne occasionId (404 vor 400); unbekannte ID → 404

## Einträge: anlegen

[`CreateGiftTest`](../../backend/src/test/java/geschenkemanager/gift/CreateGiftTest.java)

1. E8.1, ENT-01: nur Person und Titel → 201 IDEA mit offener Aufgabe „Besorgen“, ohne Anlass; createdAt aus der Uhr in UTC; beim erneuten Laden gleich
2. E8.2, E4.1: Idee mit Beschreibung, Link und „geplant für“ Weihnachten → plannedDate 24.12.2026, occasionName Weihnachten
3. E4.1, Regel Backend: „geplant für“ Geburtstag ohne Zuweisung der Person → plannedDate = nächster Geburtstag; 29.02.2000 → 28.02.2027
4. Vertrag createGift NO_BIRTHDAY: „geplant für“ Geburtstag bei Person ohne Geburtstag → 409, kein Eintrag
5. Regel Backend: Idee für vorbeigegangenen einmaligen Anlass ist erlaubt → plannedDate null
6. Vertrag Konventionen: Felder, die nur der Server setzt (id, status, tasks, plannedDate, imageUrl, createdAt, occasionName), werden ignoriert
7. E2.1, E12.4: givenDate heute mit Reaktion → 201 GIVEN ohne Aufgaben, plannedDate null
8. Vertrag createOccasion: vergangenes Geschenk zu einem vorbeigegangenen einmaligen Anlass → 201
9. QZ-17 Silvester: 31.12. 23:30 UTC ist in Wien schon der 01.01.2027 → givenDate 01.01.2027 erlaubt
10. QZ-17 Sommerzeit (UTC+2): 14.07. 21:30 UTC = 23:30 Wien → givenDate 15.07. noch Zukunft; 22:30 UTC = 15.07. 00:30 Wien → erlaubt
11. Regel Backend: vergangenes Geschenk zum Geburtstag braucht kein Geburtsdatum → 201, kein NO_BIRTHDAY
12. Vertrag createGift: reaction ohne givenDate → 400 NOT_ALLOWED an reaction, kein Eintrag
13. Vertrag GiftCreate reaction 1–5: außerhalb → 400 OUT_OF_RANGE an reaction
14. Vertrag GiftCreate reaction, Grenzwerte: 1 und 5 erlaubt
15. E8.1 (Pflicht Titel und Person): fehlt, null oder leer → 400 REQUIRED, kein Eintrag
16. Vertrag GiftCreate maxLength: Titel 201 und Beschreibung 2001 → TOO_LONG
17. Vertrag GiftCreate maxLength, Grenzwerte: Titel 200, Beschreibung 2000, Link 2000 Zeichen erlaubt
18. Vertrag GiftCreate url (nur http/https, höchstens 2000): sonst 400 INVALID_URL bzw. TOO_LONG
19. QZ-08, Vertrag Problem UNKNOWN_REFERENCE: Person unbekannt oder von bert → 400 an personId
20. QZ-08, Vertrag Problem UNKNOWN_REFERENCE: Anlass unbekannt oder von bert → 400 an occasionId
21. Vertrag Problem UNKNOWN_REFERENCE: Tag-ID, die es nicht gibt → 400 an tagIds[0], kein Eintrag
22. Vertrag Problem: falsches Format → MALFORMED, Datum, das es nicht gibt → INVALID_DATE; kein Eintrag
23. Regel Backend Prüfreihenfolge: Titel leer und Geburtstag ohne Geburtsdatum → 400 vor 409
24. Vertrag Problem: mehrere Fehler zugleich stehen alle in errors[]

## Datumsfelder: Jahr vor 1900

[`DateBefore1900Test`](../../backend/src/test/java/geschenkemanager/gift/DateBefore1900Test.java)

1. Regel Backend: POST /occasions mit Jahr vor 1900 → 400 OUT_OF_RANGE an date; 01.01.1900 erlaubt
2. Regel Backend: PUT /occasions/{id} mit Jahr vor 1900 → 400 OUT_OF_RANGE an date, unverändert; 01.01.1900 erlaubt
3. Regel Backend: POST /gifts mit givenDate vor 1900 → 400 OUT_OF_RANGE an givenDate; 01.01.1900 erlaubt
4. Regel Backend: PUT /gifts an GIVEN mit givenDate vor 1900 → 400 OUT_OF_RANGE, unverändert; 01.01.1900 erlaubt
5. Regel Backend: give mit givenDate vor 1900 → 400 OUT_OF_RANGE, Status unverändert; 01.01.1900 erlaubt

## Einträge: löschen

[`DeleteGiftTest`](../../backend/src/test/java/geschenkemanager/gift/DeleteGiftTest.java)

1. Vertrag deleteGift, QZ-06: jeder Status → 204 ohne Body, danach 404, nicht in der Liste, keine Aufgaben übrig; zweites Löschen → 404
2. E1.2: andere Einträge derselben Person bleiben
3. QZ-08, Vertrag deleteGift NOT_FOUND: Eintrag eines anderen Kontos → 404, bleibt bei bert

## Gesamtliste

[`GiftListTest`](../../backend/src/test/java/geschenkemanager/gift/GiftListTest.java)

1. E11.1: Personen alphabetisch (auch ohne Einträge), je Person genau name, relation, birthday, ideas, gifts, given – keine Notiz; Einträge vollständig mit Beschreibung, je Gruppe wie GET /gifts sortiert
2. QZ-08: nur Personen des eigenen Kontos; ohne Personen → persons []

## Einträge: verschenken

[`GiveGiftTest`](../../backend/src/test/java/geschenkemanager/gift/GiveGiftTest.java)

1. E2.2: aus IDEA, IN_PROGRESS und READY → GIVEN mit givenDate heute und Reaktion; plannedDate null
2. Vertrag giveGift: Idee ohne occasionId im Request behält ihr „geplant für“ als Anlass
3. Vertrag giveGift: Idee mit occasionId im Request → dieser Anlass ersetzt „geplant für“, auch ein vorbeigegangener einmaliger
4. Vertrag giveGift: Idee ohne „geplant für“ und ohne occasionId → vergangenes Geschenk ohne Anlass
5. Vertrag giveGift: bei IN_PROGRESS wird occasionId im Request ignoriert, der Anlass bleibt
6. Regel Backend: bei IN_PROGRESS/READY wird auch eine unbekannte occasionId (gültige UUID) ignoriert → 200, Anlass bleibt
7. Regel Backend: Idee mit Anlass Geburtstag verschenken, Person ohne Geburtsdatum → 200, kein NO_BIRTHDAY
8. Vertrag giveGift: Geschenk, dessen einmaliger Anlass inzwischen vorbei ist, lässt sich verschenken
9. Vertrag giveGift INVALID_TRANSITION: aus GIVEN → 409, unverändert (kein zweites Verschenken)
10. QZ-17 Silvester: 31.12. 23:30 UTC ist in Wien schon der 01.01.2027 → givenDate 01.01.2027 erlaubt
11. Vertrag GiveRequest (givenDate Pflicht): fehlt oder null → 400 REQUIRED
12. Vertrag GiveRequest reaction 1–5: außerhalb → 400 OUT_OF_RANGE
13. QZ-08: Idee mit occasionId eines anderen Kontos → 400 UNKNOWN_REFERENCE an occasionId
14. Regel Backend Prüfreihenfolge: vergangenes Geschenk mit givenDate in der Zukunft → 400 vor 409
15. QZ-08, Vertrag giveGift NOT_FOUND: Eintrag eines anderen Kontos → 404, auch mit ungültigem Body (404 vor 400)

## Einträge und Anlässe: Randfälle der Eingabe

[`InputEdgeCasesTest`](../../backend/src/test/java/geschenkemanager/gift/InputEdgeCasesTest.java)

1. Vertrag Problem MALFORMED_REQUEST: Body ist kein JSON-Objekt → 400 an POST /gifts und POST /occasions
2. Vertrag Problem MALFORMED: reaction außerhalb einer Ganzzahl oder mit Nachkommastelle → 400 MALFORMED (nicht OUT_OF_RANGE)
3. Vertrag listGifts personId (format uuid): leerer Wert → 400 MALFORMED, keine ungefilterte Liste
4. Vertrag Gift occasionName: vergangenes Geschenk nach Löschen des Anlasses ändern (occasionId null) → occasionName bleibt

## Einträge und Anlässe: keine UUID im Pfad

[`MalformedIdPathTest`](../../backend/src/test/java/geschenkemanager/gift/MalformedIdPathTest.java)

1. Regel Backend: keine gültige UUID im Pfad → 404 NOT_FOUND, auch mit gültigem Body (PUT /gifts/{id})

## Einträge: lesen und Liste

[`ReadGiftsTest`](../../backend/src/test/java/geschenkemanager/gift/ReadGiftsTest.java)

1. Vertrag getGift NOT_FOUND: unbekannte ID, keine UUID, Eintrag eines anderen Kontos → 404
2. QZ-17, Vertrag Gift plannedDate: Weihnachten am 24.12. heute, am 25.12. im nächsten Jahr
3. QZ-17, Regel Backend 29.02.: Geburtstag 29.02. → 28.02.2027, ab 01.03.2027 der 29.02.2028; eigener Anlass jährlich am 29.02. ebenso
4. Vertrag Gift plannedDate: einmaliger Anlass heute → heute; ab morgen null (Eintrag bleibt IN_PROGRESS mit Anlass)
5. Vertrag listGifts: offene Einträge nach plannedDate aufsteigend, gleiches Datum nach Titel, ohne Datum zuletzt (untereinander nach Titel)
6. Vertrag listGifts: vergangene Geschenke nach givenDate absteigend, gleiches Datum nach Titel
7. Regel Backend Sortierung gemischt: offene mit plannedDate, dann offene ohne Datum, dann vergangene nach givenDate absteigend (Titel trennt nicht die Gruppen)
8. E5.1: ?personId liefert alle Einträge jedes Status nur dieser Person; ohne Filter alle des Kontos
9. Vertrag listGifts: Person ohne Einträge → items []
10. QZ-08, Regel Backend: ?personId unbekannt oder Person eines anderen Kontos → 400 UNKNOWN_REFERENCE an personId
11. Vertrag listGifts personId (format uuid): keine UUID → 400 MALFORMED an personId

## Einträge: zurück zur Idee

[`RevertGiftTest`](../../backend/src/test/java/geschenkemanager/gift/RevertGiftTest.java)

1. E9.2: READY → IDEA ohne Anlass und plannedDate; Aufgaben bleiben (IDs, Reihenfolge), alle wieder offen
2. Vertrag revertGift, ENT-01: IN_PROGRESS ohne Aufgaben → Idee mit neuer Aufgabe „Besorgen“
3. Vertrag revertGift: auch wenn der einmalige Anlass inzwischen vorbei ist → 200
4. Vertrag revertGift INVALID_TRANSITION: aus IDEA und GIVEN → 409, unverändert
5. QZ-08, Vertrag revertGift NOT_FOUND: Eintrag eines anderen Kontos oder unbekannt → 404

## Aufgaben: anlegen, ändern, abhaken, löschen

[`TasksTest`](../../backend/src/test/java/geschenkemanager/gift/TasksTest.java)

1. E4.2: Aufgaben an einer Idee anlegen → neue Aufgabe offen, hinten angehängt; Antwort ist der ganze Eintrag
2. Regel Backend: Text einer Aufgabe ändern verschiebt sie nicht (Reihenfolge = Anlegen)
3. E4.2, ENT-01: alle Aufgaben abgehakt → READY; eine wieder offen → IN_PROGRESS
4. ENT-01: READY und neue Aufgabe → IN_PROGRESS
5. ENT-01: einzige offene Aufgabe löschen, die übrigen erledigt → READY
6. Vertrag deleteTask, ENT-01: letzte Aufgabe eines Geschenks löschen → leere Liste, IN_PROGRESS (nicht READY: mindestens eine Aufgabe nötig)
7. Vertrag deleteTask, ENT-01: letzte Aufgabe einer Idee löschen → „Besorgen“ neu angelegt (neue ID)
8. ENT-01: eine von zwei Aufgaben einer Idee löschen → kein „Besorgen“ dazu
9. Vertrag updateTask TASK_NOT_CHECKABLE: done=true an einer Idee → 409, unverändert; done=false mit neuem Text geht
10. Vertrag GIFT_GIVEN: Aufgaben an einem vergangenen Geschenk anlegen, ändern, löschen → 409, unverändert
11. Regel Backend Prüfreihenfolge: leerer Text an GIVEN bzw. an Idee mit done=true → 400 vor 409
12. Vertrag updateTask: done=true an GIVEN → 409 GIFT_GIVEN (nicht TASK_NOT_CHECKABLE, das gilt nur für Ideen)
13. Vertrag TaskCreate (text Pflicht): fehlt, null oder leer → 400 REQUIRED, keine Aufgabe
14. Vertrag TaskUpdate (text und done Pflicht): fehlt oder null → REQUIRED, falscher Typ → MALFORMED
15. Vertrag TaskCreate maxLength: Text 201 → TOO_LONG; 200 erlaubt; getrimmt wie andere Texte
16. Vertrag NOT_FOUND: Aufgabe eines anderen Eintrags (desselben Kontos) → 404 bei ändern und löschen; beide Einträge unverändert
17. QZ-08, Vertrag NOT_FOUND: Eintrag eines anderen Kontos → 404 für alle drei Aktionen, auch mit ungültigem Body (404 vor 400)
18. Regel Backend Prüfreihenfolge: unbekannte taskId an einem vergangenen Geschenk → 404 vor 409 GIFT_GIVEN
19. Vertrag deleteTask: zweimal löschen → beim zweiten Mal 404

## Einträge: ändern

[`UpdateGiftTest`](../../backend/src/test/java/geschenkemanager/gift/UpdateGiftTest.java)

1. E8.2, E4.1: Idee – Titel, Beschreibung, Link und „geplant für“ ändern → 200, beim Laden gleich; Aufgaben, personId und createdAt bleiben
2. E4.1: Idee – „geplant für“ mit null wieder lösen, Beschreibung und Link mit null leeren
3. Vertrag updateGift IDEA: givenDate und reaction müssen null sein → sonst 400 NOT_ALLOWED, unverändert
4. Regel Backend: Idee für vorbeigegangenen einmaligen Anlass planen ist erlaubt → plannedDate null
5. Vertrag updateGift NO_BIRTHDAY: Idee auf Geburtstag bei Person ohne Geburtstag → 409, unverändert
6. E9.1: Geschenk – Anlass wechseln (Weihnachten → eigener jährlicher) → 200, Status bleibt, plannedDate neu
7. ENT-01: PUT ändert den abgeleiteten Status nicht – READY bleibt READY
8. Vertrag updateGift IN_PROGRESS/READY: occasionId null (zurück zur Idee nur über revert) → 400 NOT_ALLOWED, unverändert
9. Vertrag updateGift OCCASION_IN_PAST: Geschenk auf vorbeigegangenen einmaligen Anlass (gestern) → 409, unverändert
10. Vertrag updateGift, Grenzwert: einmaliger Anlass heute ist nicht vorbei → 200
11. QZ-17: 21.11. 23:30 UTC ist in Wien der 22.11. → einmaliger Anlass am 21.11. ist vorbei (409)
12. Regel Backend Prüfreihenfolge: Titel leer und vorbeigegangener Anlass → 400 vor 409
13. E12.4: vergangenes Geschenk – givenDate und Reaktion ändern, Reaktion mit null leeren → 200
14. Vertrag updateGift GIVEN: givenDate Pflicht und höchstens heute → morgen DATE_IN_FUTURE, null NOT_ALLOWED; unverändert
15. Vertrag GiftUpdate reaction 1–5: 6 → 400 OUT_OF_RANGE
16. Regel Backend: bisheriger einmaliger Anlass inzwischen vorbei, occasionId unverändert – Titel ändern → 200 (OCCASION_IN_PAST nur beim Wechsel auf einen vorbeigegangenen Anlass)
17. Vertrag updateGift GIVEN (Anlass nicht eingeschränkt): occasionId wechseln, auf einen vorbeigegangenen einmaligen Anlass legen und mit null lösen → jeweils 200
18. Regel Backend: GIVEN auf Geburtstag legen, Person ohne Geburtsdatum → 200, kein NO_BIRTHDAY
19. Vertrag GiftUpdate (alle Felder Pflicht): fehlender Schlüssel → 400 REQUIRED, unverändert
20. Vertrag GiftUpdate: tagIds null statt [] → 400 REQUIRED
21. Vertrag updateGift NOT_CHANGEABLE: andere personId → 400 an personId; dieselbe personId ist erlaubt
22. QZ-08: Anlass eines anderen Kontos → 400 UNKNOWN_REFERENCE an occasionId
23. QZ-08, Vertrag updateGift NOT_FOUND: Eintrag eines anderen Kontos → 404, auch mit ungültigem Body (404 vor 400); bei bert unverändert

## Bilder: hochladen, abrufen, entfernen

[`GiftImageTest`](../../backend/src/test/java/geschenkemanager/image/GiftImageTest.java)

1. Regel Backend: 15 MiB + 1 Byte → 413 FILE_TOO_LARGE, Eintrag ohne Bild
2. Regel Backend: genau 15 MiB sind erlaubt – eine Textdatei dieser Größe scheitert erst am Format (415, nicht 413)
3. Regel Backend (Magic Bytes): GIF, umbenannte Textdatei, leere Datei → 415 UNSUPPORTED_IMAGE, Eintrag ohne Bild
4. Vertrag putGiftImage (file Pflicht): Teil heißt nicht „file“ → 400 REQUIRED an file
5. QZ-08, Regel Backend: Eintrag von bert oder unbekannt → 404 bei PUT, GET und DELETE; berts Eintrag bleibt ohne Bild
6. Vertrag getGiftImage: Eintrag ohne Bild → GET 404; DELETE ohne Bild → 200 mit dem Eintrag, imageUrl null (Annahme: wiederholbar)
7. Regel Backend: genau 15 MiB (JPEG, hinten mit Nullen aufgefüllt) → 200
8. Regel Backend: JPEG nach der Hälfte abgeschnitten → 415 UNSUPPORTED_IMAGE (kein 500); PNG mit 8000 × 7000 Pixeln (über ca. 50 MP, Vertrag putGiftImage) → 413 FILE_TOO_LARGE; Eintrag ohne Bild, keine Datei angelegt
9. E8.2, ENT-06: JPEG, PNG, WebP, HEIC → 200 mit dem ganzen Eintrag, imageUrl …/image?v={imageId}; GET liefert image/webp in Originalgröße (kleine Bilder nicht vergrößert); eine Datei gespeichert; GET /gifts/{id} mit derselben imageUrl
10. ENT-06 (ohne Metadaten): JPEG mit EXIF-Drehung, GPS, Kamera und XMP → WebP ohne EXIF- und XMP-Abschnitt, ohne Reste davon; Drehung übernommen (64 × 32 gespeichert, 32 × 64 angezeigt)
11. ENT-06: PNG 3200 × 200 → höchstens 1600 px breit, Seitenverhältnis bleibt (16 : 1)
12. Regel Backend: PNG 200 × 3200 → längste Seite höchstens 1600 px, auch im Hochformat
13. Regel Backend (Magic Bytes): ein PNG mit Namen foto.heic und Content-Type image/heic → 200
14. E8.2, Regel Backend: Bild ersetzen → neue imageId in imageUrl (kein altes Bild aus dem Cache), GET liefert das neue, die alte Datei ist weg; DELETE → 200 mit imageUrl null, GET 404, Datei weg
15. QZ-08: bert kann annas Bild nicht abrufen (404), auch nicht über annas imageUrl

## Vorversuch Bilder: HEIC nach WebP mit libvips

[`HeicConversionTest`](../../backend/src/test/java/geschenkemanager/image/HeicConversionTest.java)

1. ENT-06: vips wandelt die HEIC-Beispieldatei in eine WebP-Datei um (Qualität 80, ohne Metadaten)

## Benachrichtigungen: Geburtstag

[`BirthdayNotificationTest`](../../backend/src/test/java/geschenkemanager/notification/BirthdayNotificationTest.java)

1. E6.2, QZ-17: Geburtstag in 30 Tagen → Meldung, in 31 Tagen nicht, am nächsten Tag schon (Monat mit 30 Tagen, Jahreswechsel, Februar); nicht zugewiesene Person nie
2. QZ-17: „heute“ nach Wiener Zeit, nicht UTC: kurz nach Mitternacht in Wien ist der Geburtstag in 30 Tagen schon fällig (nach UTC wären es 31)
3. Vertrag listNotifications: sichtbar bis einschließlich zum Geburtstag (23:59 Wien), ab 00:00 des Folgetags nicht mehr; Person mit Geburtstag gestern bekommt keine Meldung
4. QZ-17, Regel Backend 29.02.: Geburtstag 29.02. gilt 2027 am 28.02. (Meldung ab 29.01.2027), im Schaltjahr 2028 am 29.02. (Meldung ab 30.01.2028, am 29.01.2028 noch nicht)
5. Vertrag listNotifications, Regel Backend: Person vom Geburtstag abgewählt → Meldung gelöscht (nicht nur ausgeblendet); wieder zugewiesen → neue, ungelesene Meldung
6. Vertrag listNotifications, Regel Backend: Geburtstag geändert → alte Meldung gelöscht, neue für das neue Datum, ungelesen; Geburtstag entfernt → keine Meldung, nichts mehr gespeichert
7. Vertrag deletePerson: Person löschen löscht ihre Meldungen

## Benachrichtigungen: Weihnachten

[`ChristmasNotificationTest`](../../backend/src/test/java/geschenkemanager/notification/ChristmasNotificationTest.java)

1. E7.1, QZ-17: 30.11. 23:59:59 Wien → keine Meldung; 01.12. 00:00 Wien (30.11. 23:00 UTC) → Meldung CHRISTMAS_WEEKLY vom 01.12. für den 24.12., ungelesen, je zugewiesener Person eine Zeile
2. E7.1, BK-8: gelesene Meldung vom 01.12. bleibt bis 07.12.; am 08.12. ersetzt eine neue sie (neue ID, ungelesen, Zähler 1); die alte ist nicht mehr sichtbar → read 404
3. Vertrag listNotifications Nachholregel: erster Abruf am 10.12. → nur die Meldung vom 08.12. (issuedOn = Stichtag), die vom 01.12. entsteht gar nicht; nach Pause bis 22.12. die vom 22.12.
4. Vertrag listNotifications, QZ-17: Meldung vom 22.12. bis 24.12. 23:59 Wien; 25.12. 00:30 Wien (24.12. 23:30 UTC) keine; 30.11.2027 keine; 01.12.2027 neue für den 24.12.2027
5. Regel Backend: ohne zugewiesene Person keine Weihnachtsmeldung; Zuweisung am 03.12. → Meldung mit issuedOn 01.12.; alle abgewählt → keine Meldung mehr

## Benachrichtigungen: Inhalt und bester Stand

[`NotificationEntriesTest`](../../backend/src/test/java/geschenkemanager/notification/NotificationEntriesTest.java)

1. BestState, Weihnachten 2026 (vorheriges Vorkommen 24.12.2025): je Stufe eine Person; Ideen für andere Anlässe nur in gifts; am 24.12.2025 verschenkt zählt zum Vorjahr, am 25.12.2025 schon; Inhalt beim Abruf neu berechnet (gleiche Meldung)
2. BestState Geburtstag: zählt nur nach dem letzten Geburtstag (10.12.2025); am Geburtstag verschenkt → NONE, einen Tag danach → GIVEN; Geschenk für Weihnachten zählt nicht

## Benachrichtigungen: Liste

[`NotificationListTest`](../../backend/src/test/java/geschenkemanager/notification/NotificationListTest.java)

1. ENT-04: wiederholter Abruf und Zähler erzeugen nichts doppelt (gleiche ID, eine gespeicherte Zeile); issuedOn bleibt der erste Tag, auch Tage später
2. Vertrag listNotifications: sortiert nach occasionDate aufsteigend, bei gleichem Termin nach issuedOn absteigend; Geburtstag heute zuerst, Weihnachten zuletzt

## Benachrichtigungen: täglicher Lauf

[`NotificationSchedulerTest`](../../backend/src/test/java/geschenkemanager/notification/NotificationSchedulerTest.java)

1. ENT-04, QZ-17: genau ein Cron-Lauf der Anwendung; nächste Ausführung um 00:05 Wiener Zeit
2. E6.2, E7.1: der Lauf erzeugt ohne Abruf die fälligen Meldungen aller Konten; zweiter Lauf und Abruf danach erzeugen nichts doppelt, issuedOn ist der Lauftag
3. E7.1, Nachholregel: Lauf am 15.12. ohne vorherigen Lauf erzeugt nur die Weihnachtsmeldung vom 15.12.

## Benachrichtigungen: gelesen und Zähler

[`ReadNotificationTest`](../../backend/src/test/java/geschenkemanager/notification/ReadNotificationTest.java)

1. E6.5: Zähler als erster Aufruf erzeugt die Meldung (1); read → 204 ohne Body, read true, Zähler 0; zweites read → 204, bleibt gelesen
2. QZ-08, Vertrag markNotificationRead NOT_FOUND: Meldung eines anderen Kontos → 404, bleibt dort ungelesen und erscheint nicht in der eigenen Liste; unbekannte ID → 404
3. Regel Backend: nach dem Termin ist die Meldung nicht mehr sichtbar → nicht im Zähler (obwohl ungelesen), read → 404

## Anlässe: eigenen Anlass anlegen

[`CreateOccasionTest`](../../backend/src/test/java/geschenkemanager/occasion/CreateOccasionTest.java)

1. E3.2: jährlicher Anlass → 201 CUSTOM mit allen Feldern, ohne Personen; beim erneuten Laden gleich
2. E3.2, Vertrag Occasion nextDate (heute 21.11.2026): ONCE heute/morgen = Datum, gestern → null; YEARLY nach Tag und Monat ab heute, auch bei Jahr in der Zukunft; 29.02. → 28.02.2027
3. QZ-17, Regel Backend 29.02.: jährlich am 29.02. → am 28.02.2027 ist nextDate heute, ab 01.03.2027 der 29.02.2028 (wird bei jedem Abruf neu berechnet)
4. Regel Backend 29.02. im Schaltjahr: am 28.02.2028 ist nextDate der 29.02.2028, ab 01.03.2028 der 28.02.2029
5. QZ-17 Zeitzone: 21.11. 23:30 UTC ist in Wien schon der 22.11. → ONCE am 21.11. vorbei (null), ONCE am 22.11. heute
6. QZ-17 Silvester: 31.12. 23:30 UTC ist in Wien schon 2027 → YEARLY am 31.12. hat nextDate 31.12.2027
7. Vertrag Konventionen: Felder, die nur der Server setzt (id, kind, nextDate, personIds), werden ignoriert – kein zweiter Geburtstag über kind
8. Vertrag OccasionInput (name, date, recurrence Pflicht): fehlt, null oder leer → 400 REQUIRED, kein Anlass
9. Vertrag Problem: leeres Objekt → alle drei Pflichtfelder in errors[]
10. Vertrag OccasionInput maxLength: Name 201 → TOO_LONG; 200 erlaubt
11. Vertrag OccasionInput: Datum, das es nicht gibt → INVALID_DATE; falsches Format, unbekannte Wiederholung oder falscher Typ → MALFORMED; kein Anlass
12. QZ-08: ein Anlass von anna erscheint nicht bei bert und ist für ihn nicht lesbar (404)

## Anlässe: löschen

[`DeleteOccasionTest`](../../backend/src/test/java/geschenkemanager/occasion/DeleteOccasionTest.java)

1. E3.2, Vertrag deleteOccasion: 204 ohne Body, danach 404 und nicht mehr in der Liste; zweites Löschen → 404
2. Vertrag deleteOccasion FIXED_OCCASION: fester Anlass → 409, bleibt mit Zuweisungen erhalten
3. QZ-08, Vertrag deleteOccasion NOT_FOUND: Anlass eines anderen Kontos → 404, bleibt bei bert
4. Vertrag deleteOccasion: IN_PROGRESS und READY werden Ideen ohne Anlass; Aufgaben bleiben in Reihenfolge und sind wieder offen
5. Vertrag deleteOccasion (wie revert), ENT-01: Geschenk ohne Aufgaben wird Idee mit genau einer offenen Aufgabe „Besorgen“
6. Vertrag deleteOccasion: Ideen verlieren „geplant für“; Ideen für einen anderen Anlass bleiben
7. Vertrag Gift occasionName: vergangenes Geschenk behält nach dem Löschen den (zuletzt umbenannten) Namen des Anlasses; occasionId wird null, givenDate und Reaktion bleiben
8. E3.4, QZ-06: Zuweisungen von Personen verschwinden mit dem Anlass

## Anlässe: feste Anlässe Geburtstag und Weihnachten

[`FixedOccasionsTest`](../../backend/src/test/java/geschenkemanager/occasion/FixedOccasionsTest.java)

1. E3.1, Vertrag listOccasions: genau Geburtstag und Weihnachten, in dieser Reihenfolge
2. E3.1, Vertrag Occasion: Geburtstag ohne date und nextDate (Datum je Person), jährlich
3. E3.1, QZ-17: am 24.12. ist nextDate heute; date null, jährlich
4. E3.1, QZ-17: am 25.12. ist nextDate der 24.12. des nächsten Jahres
5. E3.1, QZ-17 Zeitzone: 24.12. 23:30 UTC ist in Wien schon der 25.12. → nextDate im nächsten Jahr
6. E3.3: personIds zeigen die zugewiesenen Personen je Anlass
7. QZ-08: jedes Konto hat eigene Anlässe (eigene IDs)
8. R.4: ohne Anmeldung → 401 NOT_AUTHENTICATED

## Anlässe: Liste mit eigenen Anlässen

[`ListOccasionsTest`](../../backend/src/test/java/geschenkemanager/occasion/ListOccasionsTest.java)

1. Vertrag listOccasions: feste zuerst (auch wenn ein eigener früher ist), dann eigene nach nextDate, jährliche nach ihrem nächsten Vorkommen, vorbeigegangene einmalige zuletzt
2. QZ-17: Reihenfolge folgt der Uhr – nach dem Termin rutscht ein einmaliger Anlass ans Ende

## Anlässe: Personen zuweisen

[`OccasionPersonsTest`](../../backend/src/test/java/geschenkemanager/occasion/OccasionPersonsTest.java)

1. E3.3, E3.4: ersetzt die Zuweisungen; [] wählt alle ab; occasionIds der Personen folgen
2. Vertrag setOccasionPersons NO_BIRTHDAY: eine Person ohne Geburtstag → 409, atomar: bisherige Zuweisungen unverändert, auch die gültige Person nicht zugewiesen
3. Regel Backend Prüfreihenfolge: unbekannte Person und Person ohne Geburtstag zugleich → 400 vor 409
4. QZ-08, Vertrag Problem UNKNOWN_REFERENCE: Person eines anderen Kontos → 400 an personIds[0]
5. Vertrag uniqueItems, Regel Backend: dieselbe Person zweimal → 400 DUPLICATE an personIds[1]
6. Vertrag Problem MALFORMED: null und keine UUID als Eintrag → 400 an personIds[n]
7. Vertrag setOccasionPersons (personIds Pflicht): fehlt oder null → 400 REQUIRED
8. Vertrag setOccasionPersons NOT_FOUND: Anlass eines anderen Kontos oder unbekannt → 404, auch mit ungültigem Body (404 vor 400)

## Anlässe: lesen und ändern

[`UpdateOccasionTest`](../../backend/src/test/java/geschenkemanager/occasion/UpdateOccasionTest.java)

1. Vertrag getOccasion NOT_FOUND: unbekannte ID, keine UUID, Anlass eines anderen Kontos (fest und eigen) → 404
2. E3.2: alle Felder ändern (jährlich → einmalig) → 200, nextDate neu berechnet, beim Laden gleich
3. E3.4: PUT ändert die zugewiesenen Personen nicht (personIds im Body wird ignoriert)
4. Vertrag updateOccasion FIXED_OCCASION: fester Anlass → 409, unverändert
5. Regel Backend Prüfreihenfolge: fester Anlass mit ungültigem Body → 400 vor 409 FIXED_OCCASION
6. Vertrag updateOccasion NOT_FOUND: Anlass eines anderen Kontos → 404, auch mit ungültigem Body (404 vor 400); bei bert unverändert
7. Regel Backend: einmaligen Anlass in die Vergangenheit verlegen, obwohl Idee und Geschenk (IN_PROGRESS) daran hängen → 200; nextDate und plannedDate null, Geschenk bleibt IN_PROGRESS
8. Vertrag Gift: Umbenennen und neues Datum wirken sofort auf occasionName und plannedDate der Einträge (plannedDate nie gespeichert)

## Personen: Alter

[`AgeTest`](../../backend/src/test/java/geschenkemanager/person/AgeTest.java)

1. Vertrag Person: Geburtstag ohne Jahr → age null (nextBirthday trotzdem gesetzt)
2. Vertrag Person, Grenzwert: Geburtstag heute → neues Alter; Geburtstag morgen → noch das alte
3. Vertrag Person, Grenzwert: heute geboren → age 0
4. QZ-17 Jahreswechsel: geboren am 01.01. – am 31.12. noch das alte Alter, am 01.01. das neue
5. Katalog Teil D, QZ-17: geboren 29.02. – im Jahr ohne Schaltjahr älter ab dem 28.02., im Schaltjahr erst am 29.02.
6. QZ-17 Zeitzone: 20.11. 23:30 UTC ist in Wien schon der 21.11. → Geburtstag 21.11. zählt schon

## Personen: anlegen

[`CreatePersonTest`](../../backend/src/test/java/geschenkemanager/person/CreatePersonTest.java)

1. E1.1: nur Name und Beziehung → 201 mit allen Feldern der Person
2. E1.1: alle Felder → gespeichert und beim erneuten Laden gleich
3. E1.1: Gleicher Name zweimal ist erlaubt (zwei verschiedene Personen)
4. E1.1: Name und Beziehung werden getrimmt, leere Notiz wird null
5. E1.1: Notiz wird getrimmt
6. Vertrag Konventionen: Felder, die nur der Server setzt (id, age, nextBirthday), werden ignoriert; Regel Backend: ein unbekanntes Feld ebenso (kein Fehler, nicht in der Antwort)
7. Vertrag PersonCreate tagIds, Problem UNKNOWN_REFERENCE: Tag-ID, die es nicht gibt → 400 an tagIds[0], kein Datensatz
8. E3.6, Vertrag createPerson: occasionIds fehlt oder null → Vorbelegung: Weihnachten immer, Geburtstag nur mit Geburtstag (auch ohne Jahr)
9. E3.3, E3.6: occasionIds [] → keine Zuweisung, auch mit Geburtstag (keine Vorbelegung)
10. Vertrag createPerson BIRTHDAY_REQUIRED: Anlass Geburtstag ohne Geburtstag → 400 an Feld birthday
11. Vertrag Problem UNKNOWN_REFERENCE: unbekannte Anlass-ID → 400 an occasionIds[0]
12. E3.3: dieselbe Anlass-ID zweimal → DUPLICATE → 400 an occasionIds[1]
13. Vertrag Problem MALFORMED: null als Eintrag in occasionIds → 400 an occasionIds[0]
14. E3.3: Geburtstag zweimal ohne Geburtsdatum → DUPLICATE an occasionIds[1] und BIRTHDAY_REQUIRED an birthday
15. E1.1: Name fehlt, ist null oder nur Leerzeichen → 400 REQUIRED, kein Datensatz
16. E1.1: Beziehung fehlt, ist null oder nur Leerzeichen → 400 REQUIRED, kein Datensatz
17. Vertrag Problem: mehrere Fehler zugleich stehen alle in errors[], kein Datensatz
18. Vertrag Problem: birthday {} → je Feld nur der erste Fehler: drei REQUIRED, kein INVALID_DATE
19. Vertrag PersonCreate maxLength: Name 201 → TOO_LONG; 200 erlaubt
20. Vertrag PersonCreate maxLength: Länge zählt nach dem Trimmen (200 Zeichen mit Leerzeichen am Rand erlaubt)
21. Vertrag PersonCreate maxLength: Länge in Zeichen wie die Datenbank – 200 Emoji erlaubt, 201 TOO_LONG
22. Vertrag PersonCreate maxLength: Beziehung 101 → TOO_LONG; 100 erlaubt
23. Vertrag PersonCreate maxLength: Notiz 2001 → TOO_LONG; 2000 erlaubt
24. E1.1, QZ-06: Steuerzeichen in einem Textfeld → 400 MALFORMED, kein Datensatz (Zeilenumbruch und Tabulator auch in Name und Beziehung)
25. E1.1: Zeilenumbruch (LF und CR LF) und Tabulator in der Notiz sind erlaubt
26. Vertrag Birthday: Tag 0 → OUT_OF_RANGE an birthday.day
27. Vertrag Birthday: Tag 32 → OUT_OF_RANGE an birthday.day
28. Vertrag Birthday: Monat 13 → OUT_OF_RANGE an birthday.month
29. Vertrag Birthday: Monat 0 → OUT_OF_RANGE an birthday.month
30. Vertrag Birthday: Monat fehlt → REQUIRED an birthday.month
31. Vertrag Birthday (year Pflicht, null erlaubt): Schlüssel year fehlt → REQUIRED an birthday.year
32. Vertrag Birthday: Tag fehlt → REQUIRED an birthday.day
33. E1.1: 31.02. → INVALID_DATE an birthday
34. E1.1: 29.02.2023 (kein Schaltjahr) → INVALID_DATE an birthday
35. E1.1: 29.02.1900 (durch 100 teilbar, kein Schaltjahr) → INVALID_DATE
36. E1.1, Vertrag Birthday: 29.02. ohne Jahr (year null) und mit Schaltjahr (2024) ist erlaubt
37. Vertrag Birthday minimum 1900: Jahr 1899 → OUT_OF_RANGE an birthday.year; 1900 erlaubt
38. E1.1: Jahr 2027 (heute 21.11.2026) → DATE_IN_FUTURE an birthday.year
39. E1.1: 24.12.2026 (heute 21.11.2026) → DATE_IN_FUTURE an birthday
40. Vertrag Birthday, Grenzwert: heute geboren (21.11.2026) ist erlaubt
41. E1.1, Grenzwert: morgen geboren (22.11.2026) → DATE_IN_FUTURE an birthday
42. QZ-17: 21.11. 23:30 UTC ist in Wien schon der 22.11. → am 22.11.2026 geboren ist erlaubt
43. Vertrag Problem MALFORMED_REQUEST: Body ist kein Objekt → 400, kein Datensatz
44. Vertrag Problem MALFORMED_REQUEST: Body über 64 KB (Notiz mit 70 000 Zeichen) → 400, nicht VALIDATION_FAILED, kein Datensatz
45. Vertrag Problem MALFORMED: falscher Typ eines Feldes → 400 mit Feldpfad, kein Datensatz
46. R.4: ohne Anmeldung → 401 NOT_AUTHENTICATED
47. QZ-09, Vertrag Problem CSRF_INVALID: anlegen ohne Token → 403, kein Datensatz

## Personen: löschen

[`DeletePersonTest`](../../backend/src/test/java/geschenkemanager/person/DeletePersonTest.java)

1. E1.2, QZ-06: Zuweisungen zu Geburtstag und Weihnachten verschwinden mit der Person
2. E1.2: andere Personen bleiben unverändert
3. E1.2, Vertrag deletePerson: 204 ohne Body, danach GET 404, nicht mehr in der Liste; zweites Löschen (ID nicht mehr vorhanden) → 404 NOT_FOUND
4. R.4: löschen ohne Anmeldung (mit gültigem Token) → 401, Person bleibt
5. Vertrag Problem CSRF_INVALID: löschen ohne Token → 403, Person bleibt

## Personen: nächster Geburtstag

[`NextBirthdayTest`](../../backend/src/test/java/geschenkemanager/person/NextBirthdayTest.java)

1. Vertrag Person: ohne Geburtstag → nextBirthday null
2. Vertrag Person „ab heute“: Geburtstag heute → nextBirthday heute
3. Vertrag Person: Geburtstag gestern → im nächsten Jahr
4. QZ-17 Jahreswechsel: am 31.12. ist der nächste Geburtstag 01.01. im neuen Jahr
5. Katalog Teil D, QZ-17: 29.02. im Jahr ohne Schaltjahr → 28.02. (am 27.02. und am 28.02.)
6. QZ-17 Jahreswechsel: geboren am 31.12., heute 01.01. → 31.12. desselben Jahres
7. Katalog Teil D, QZ-17: 29.02.-Geburtstag am 01.03. eines Schaltjahrs → 28.02. des Folgejahrs
8. QZ-17: 29.02. im Schaltjahr → 29.02.
9. QZ-17: am 29.02. eines Schaltjahrs ist der Geburtstag 29.02. heute
10. QZ-17: 29.02. ohne Jahr am 21.11.2026 → 28.02.2027
11. QZ-17 Zeitzone: 20.11. 23:30 UTC ist in Wien schon der 21.11. → Geburtstag 21.11. ist heute

## Personen: Datentrennung zwischen zwei Konten (QZ-08)

[`PersonDataSeparationTest`](../../backend/src/test/java/geschenkemanager/person/PersonDataSeparationTest.java)

1. QZ-08: GET /persons zeigt nur die eigenen Personen
2. QZ-08: fremde Person lesen → 404 NOT_FOUND, kein Inhalt
3. QZ-08: fremde Person ändern → 404 NOT_FOUND, bei Konto A unverändert
4. QZ-08: fremde Person mit ungültigem Body ändern → 404 NOT_FOUND, nicht 400 (404 vor 400)
5. QZ-08: fremde Person löschen → 404 NOT_FOUND, bei Konto A noch vorhanden
6. QZ-08: fremde Anlass-ID beim Anlegen → 400 UNKNOWN_REFERENCE an occasionIds[0]
7. QZ-08: fremde Anlass-ID beim Ändern → 400 UNKNOWN_REFERENCE an occasionIds[0]
8. QZ-08: fremde Personen erscheinen nicht in den eigenen Anlässen

## Personen: Regeln mit Einträgen

[`PersonGiftRulesTest`](../../backend/src/test/java/geschenkemanager/person/PersonGiftRulesTest.java)

1. Vertrag updatePerson BIRTHDAY_IN_USE: Geburtstag entfernen, während ein Geschenk für den Geburtstag geplant ist → 409; Person und Geschenk unverändert
2. Regel Backend Prüfreihenfolge: Name leer und Geburtstag in Verwendung → 400 vor 409
3. Vertrag updatePerson, I1: Geburtstag entfernen → Ideen für den Geburtstag verlieren „geplant für“; Ideen für Weihnachten bleiben
4. Vertrag updatePerson: Geburtstag nur ändern (nicht entfernen) bei Geschenk für den Geburtstag → 200, plannedDate folgt dem neuen Datum
5. Vertrag updatePerson: vergangenes Geschenk zum Geburtstag hindert das Entfernen nicht → 200, Eintrag bleibt GIVEN mit occasionId und occasionName (Regel Backend: GIVEN braucht kein Geburtsdatum)
6. E1.2, QZ-06: Person löschen löscht Einträge jedes Status samt Aufgaben; andere Personen und bert unberührt

## Personen: lesen

[`ReadPersonTest`](../../backend/src/test/java/geschenkemanager/person/ReadPersonTest.java)

1. Vertrag listPersons: leere Liste als { items: [] }
2. E1: sortiert nach Name ohne Groß-/Kleinschreibung, Ä wie A
3. E1: ß wie ss (Maß vor Masse vor Mast)
4. E1: gleiche Namen und Namen, die sich nur in Groß-/Kleinschreibung unterscheiden, stehen alle an ihrer Stelle in der Liste
5. Vertrag Person: jede Person in der Liste hat die Form des Schemas
6. Vertrag getPerson: eine Person → 200, gleich wie in der Liste
7. Vertrag getPerson NOT_FOUND: unbekannte ID → 404
8. Vertrag getPerson NOT_FOUND: keine gültige UUID im Pfad → 404 NOT_FOUND
9. R.4: ohne Anmeldung → 401 NOT_AUTHENTICATED

## Personen: ändern

[`UpdatePersonTest`](../../backend/src/test/java/geschenkemanager/person/UpdatePersonTest.java)

1. E1.1: alle Felder ändern → 200, beim erneuten Laden gleich
2. E3.3: occasionIds ersetzt die Zuweisungen; [] wählt alle ab
3. E3.3: von [Geburtstag, Weihnachten] auf [Weihnachten] – Geburtstag abgewählt, Weihnachten bleibt
4. E1.1, E3.3: Geburtstag entfernen und zugleich den Anlass Geburtstag abwählen → 200
5. E1.1: Geburtstag und Notiz mit null leeren (ohne Zuweisung zum Geburtstag)
6. Vertrag updatePerson BIRTHDAY_REQUIRED: Geburtstag entfernen, aber Anlass Geburtstag behalten → 400
7. Vertrag PersonUpdate (alle Felder Pflicht): fehlender Schlüssel → 400 REQUIRED, Person unverändert
8. Vertrag PersonUpdate: Liste null statt [] beim Ändern → 400 REQUIRED
9. Vertrag PersonUpdate tagIds: Tag-ID, die es nicht gibt, oder null als Eintrag → 400 an tagIds[0], Person unverändert
10. E1.1 beim Ändern: Name leer → 400 REQUIRED, Person unverändert
11. R.4: ändern ohne Anmeldung (mit gültigem Token) → 401, Person unverändert
12. Vertrag updatePerson NOT_FOUND: unbekannte ID → 404, auch mit ungültigem Body (404 vor 400)
13. Vertrag Problem CSRF_INVALID: ändern ohne Token → 403, Person unverändert

## Teilen: Link anlegen

[`CreateShareTest`](../../backend/src/test/java/geschenkemanager/share/CreateShareTest.java)

1. E10.1, QZ-10: 201 mit path und createdAt; Ansicht nur mit Ideen (nicht Geschenke, nicht vergangene), Personen in gesendeter Reihenfolge, Ideen wie GET /gifts sortiert, genau die Felder title, url, imageUrl, occasionName; keine Namen, Beschreibungen, Notizen, Aufgaben, Kontonamen, Daten
2. ENT-10: Snapshot – spätere Änderungen (Titel, Link, Anlass umbenannt, neue Idee, Idee umgewandelt) erscheinen im Link nicht
3. Regel Backend: Person ohne Ideen fällt weg, Labels lückenlos („Person 1“ ist die zweite gewählte)
4. Vertrag createShare NOTHING_TO_SHARE: keine einzige Idee bei den Personen (nur Geschenk, vergangenes Geschenk, nichts) → 409, kein Link gespeichert
5. Vertrag createShare: leere Liste oder null → 400 REQUIRED an personIds
6. Vertrag createShare: doppelte Person → 400 DUPLICATE an personIds[1], auch wenn sie keine Ideen hat (400 vor 409)
7. QZ-08: unbekannte oder fremde Person → 400 UNKNOWN_REFERENCE an personIds[n]; Ideen von bert werden nie geteilt
8. Regel Backend: Token nur als SHA-256-Hash gespeichert – das Token selbst steht in keiner Zeile von share, der Hash (hex oder Base64) schon

## Teilen: öffentliche Ansicht mit kodierter Adresse

[`PublicShareEncodedPathTest`](../../backend/src/test/java/geschenkemanager/share/PublicShareEncodedPathTest.java)

1. QZ-10: Abruf mit kodiertem Buchstaben in der Adresse → 200 mit no-store, no-referrer, noindex
2. Begrenzung: 60 Abrufe über publi%63 von einer Adresse → der 61. → 429 RATE_LIMITED mit Retry-After und den drei Headern; kodierte und unkodierte Adresse zählen zusammen

## Teilen: Begrenzung der Abrufe

[`PublicShareRateLimitTest`](../../backend/src/test/java/geschenkemanager/share/PublicShareRateLimitTest.java)

1. Regel Backend: 30 Abrufe mit falschem Token (404) und 30 mit richtigem (200) von einer Adresse → der 61. → 429 RATE_LIMITED, Retry-After 60, mit den Datenschutz-Headern; andere Adresse → 200
2. Regel Backend, gleitendes Fenster: 30 Abrufe bei t, 30 bei t+30 s; t+59 s → 429, Retry-After 1; t+60 s → die ersten 30 sind verfallen, 30 Abrufe gehen, der 31. → 429, Retry-After 30
3. Regel Backend: IPv6 zählt je /64 – 60 Abrufe von wechselnden Adressen eines /64, der 61. von einer weiteren daraus → 429; das benachbarte /64 → 200

## Teilen: öffentliche Ansicht

[`PublicShareTest`](../../backend/src/test/java/geschenkemanager/share/PublicShareTest.java)

1. E10.2, ENT-10: frischer Browser ohne Cookies → 200 mit no-store, no-referrer, noindex; zwei Links derselben Person haben verschiedene Tokens aus 22 Zeichen
2. Regel Backend, Vertrag getPublicShare: ohne Anmeldung falsches Token oder unbekannte Adresse unter /public → 404 NOT_FOUND (nicht 401), mit denselben Headern

## Teilen: Löschen von Personen und Einträgen

[`ShareDeletionTest`](../../backend/src/test/java/geschenkemanager/share/ShareDeletionTest.java)

1. Vertrag deletePerson: jeder Link mit der Person ganz gelöscht (→ 404), auch mit anderen Personen; Links ohne sie bleiben unverändert
2. Vertrag deleteGift, Regel Backend: Eintrag verschwindet aus allen Links; Person ohne verbliebene Idee fällt weg, Labels lückenlos; leer gewordener Link → 404
3. ENT-10: Idee umwandeln (später kein IDEA mehr) und dann löschen entfernt sie trotzdem aus dem Link

## Teilen: Bilder

[`ShareImageTest`](../../backend/src/test/java/geschenkemanager/share/ShareImageTest.java)

1. Vertrag getPublicShareImage: unbekannte imageId, unbekanntes Token → 404 ohne Anmeldung (nicht 401), mit no-store, no-referrer, noindex
2. E10.2, Regel Backend: Snapshot mit eigener Kopie – imageUrl /api/v1/public/shares/{token}/images/{imageId} mit anderer imageId als am Eintrag, eigene Datei; ohne Anmeldung 200 image/webp mit den Datenschutz-Headern und denselben Bytes; Idee ohne Bild → imageUrl null
3. Vertrag getPublicShareImage (imageId gegen Token geprüft): Bild aus Link A über Token B → 404; die imageId des Eintrags selbst über das Token → 404
4. Regel Backend: Bild am Eintrag ersetzen und dann entfernen → Kopie im Link bleibt (200, gleiche Bytes, Datei vorhanden), die Dateien am Eintrag sind weg
5. Regel Backend: Eintrag löschen → aus dem Link entfernt, Kopie weg (Datei und 404); Person löschen → Link weg, Kopien in jedem Link mit ihr weg

## Vorschläge: gleichzeitig übernehmen

[`AcceptSuggestionsConcurrencyTest`](../../backend/src/test/java/geschenkemanager/suggestion/AcceptSuggestionsConcurrencyTest.java)

1. E12.9, Regel Backend: dieselben drei Schlüssel viermal gleichzeitig → jede Anfrage 200, jede Idee genau einmal angelegt (zusammen drei), in jeder von fünf Runden

## Vorschläge: übernehmen

[`AcceptSuggestionsTest`](../../backend/src/test/java/geschenkemanager/suggestion/AcceptSuggestionsTest.java)

1. QZ-08, Regel Backend 404 vor 400: Person von bert oder unbekannt → 404, auch mit unbekanntem Schlüssel; bei bert nichts angelegt
2. Vertrag acceptSuggestions (minItems 1, uniqueItems), Regel Backend: keys leer oder null → REQUIRED; unbekannter Schlüssel (genau wie im Katalog) → UNKNOWN_REFERENCE, doppelt → DUPLICATE, je mit Index; nichts angelegt
3. E12.2, ENT-01: zwei vorgeschlagene Schlüssel → 200 mit zwei neuen Ideen (Titel aus dem Katalog, offene Aufgabe „Besorgen“, ohne Anlass); in GET /gifts sichtbar; danach nicht mehr vorgeschlagen
4. E12.9, Regel Backend: Titel schon vorhanden (andere Schreibweise, auch als vergangenes Geschenk mit Reaktion 1) → übersprungen, nur der neue angelegt; dasselbe noch einmal → 200 mit leerer Liste; derselbe Titel bei einer anderen Person zählt nicht
5. Regel Backend: jeder Schlüssel aus dem Katalog geht, auch ohne Vorschlag (Person ohne Einträge und Tags) → 200 mit der Idee „Powerbank“

## Vorschläge: erzeugen

[`SuggestionsTest`](../../backend/src/test/java/geschenkemanager/suggestion/SuggestionsTest.java)

1. QZ-08, Vertrag NotFound: Person von bert oder unbekannte Person → 404 NOT_FOUND
2. ENT-05: Person ohne Einträge und ohne Interessen-Tag → 200 mit leerer Liste; ebenso mit einer Idee ohne Treffer (kein Stichwort, kein Tag)
3. E12.5 (Katalog 1.2): ein vergangenes Geschenk mit Reaktion 1 trägt nichts bei – allein → leere Liste; mit Interessen-Tag Lesen → nur Vorschläge zu Lesen
4. E12.1, E12.8: nur Interessen-Tag Musik → Vorschläge nur zu Musik, je mit key, title und nicht leerer reason; höchstens 10
5. ENT-05, Regel Backend: ein Treffer ist ein Stichwort in Titel oder Beschreibung (ohne Groß-/Kleinschreibung) oder der passende Tag am Eintrag → Vorschläge nur zu diesem Thema
6. E12.5: Eintrag vor Interessen-Tag der Person; Reaktion 5 vor 3 vor 2 – das Thema des stärkeren Beitrags steht vorne, keiner seiner Vorschläge nach einem des schwächeren
7. E12.5: vergangenes Geschenk ohne Reaktion wie mit Reaktion 3 (neutral) – Beiträge vertauscht → genau dieselben Vorschläge in derselben Reihenfolge
8. Regel Backend: Treffer in allen fünf Themen → genau 10 Vorschläge, ohne Doppelte
9. E12.9, Regel Backend: kein Vorschlag mit dem Titel eines Eintrags der Person – ohne Groß-/Kleinschreibung, als Idee, Geschenk und vergangenes Geschenk; derselbe Titel bei einer anderen Person schließt nichts aus
10. Regel Backend: gleiche Daten → gleiche Vorschläge – dreimal abgerufen identisch, eine zweite Person mit denselben Einträgen bekommt dieselben Schlüssel in derselben Reihenfolge

## Tags

[`TagsTest`](../../backend/src/test/java/geschenkemanager/tag/TagsTest.java)

1. E12.3, Regel Backend: GET /tags → genau die 5 Interessen-Tags mit Gruppe „interesse“, UUIDs; für beide Konten und bei jedem Abruf dieselben IDs (global, fest)
2. E12.3: Person mit Tags anlegen → 201 mit tagIds; PUT ersetzt; PUT mit [] leert; GET liefert jeweils den gespeicherten Stand
3. E12.3: Idee mit Tag → 201 mit tagIds; PUT mit unveränderten Werten behält ihn, PUT mit [] leert; auch ein vergangenes Geschenk trägt Tags
4. Regel Backend (wie occasionIds): zweiter Tag doppelt → 400 DUPLICATE an tagIds[1], unbekannt → 400 UNKNOWN_REFERENCE an tagIds[1]; nichts angelegt bzw. unverändert
5. QZ-06: Person mit Tags und Eintrag mit Tag löschen → keine Zeile nennt Person oder Eintrag mehr (auch nicht die Zuordnung zu Tags); die Tags selbst bleiben
