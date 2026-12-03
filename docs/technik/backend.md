# Technische Dokumentation: Backend

*KI-Hinweis: Erstellt durch Backend mit Unterstützung von Claude Code (Anthropic).*

Stand: Dezember 2026, main `b9df0bf`. Diese Seite gibt den Überblick. Einzelheiten stehen im Vertrag
[`openapi.yaml`](../api/openapi.yaml), in [`backend/README.md`](../../backend/README.md), im Javadoc der Klassen und im
[Anforderungskatalog](../anforderungen/README.md). Kürzel wie E6.2 oder ENT-06 verweisen auf den Katalog. Den
Frontend-Teil der technischen Dokumentation beschreibt die Rolle Frontend in einem eigenen Dokument.

## 1 Systemkontext und Bausteine

Das Backend ist eine REST-API (Representational State Transfer, Application Programming Interface: Schnittstelle aus
Adressen und Methoden des Hypertext Transfer Protocol, HTTP) mit Spring Boot 4.2 und Java 25. Es speichert alle Daten
in PostgreSQL 18 und die Bilder als Dateien. Einziger Client ist die SPA (Single-Page Application: Weboberfläche, die
im Browser läuft) des Frontends.

Am Server laufen drei Container ([`deploy/compose.yaml`](../../deploy/compose.yaml)). Nur Caddy ist von außen
erreichbar. Er beendet HTTPS (Hypertext Transfer Protocol Secure), liefert das gebaute Frontend aus und
reicht `/api/*` an das Backend weiter ([`deploy/Caddyfile`](../../deploy/Caddyfile)). Backend und Datenbank hängen an
einem internen Netz ohne Weg nach außen. Auf die Datenbank greift das Backend mit handgeschriebenem SQL (Structured
Query Language) zu.

```mermaid
flowchart LR
    B["Browser"]
    subgraph Server["Server (Docker Compose)"]
        C["Caddy<br/>HTTPS, Sicherheits-Header"]
        F["Frontend<br/>(Vue, im Caddy-Image)"]
        subgraph intern["Netz intern, ohne Internet"]
            BE["Backend<br/>Spring Boot, Port 8080"]
            X["vips<br/>(libvips, eigener Prozess)"]
            DB[("PostgreSQL<br/>Volume geschenke-db")]
            V[("Bilder-Volume<br/>/app/bilder")]
        end
    end
    B -- "HTTPS" --> C
    C -- "statische Dateien" --> F
    C -- "/api/* über HTTP" --> BE
    BE -- "SQL über JdbcClient" --> DB
    BE -- "Dateien lesen und schreiben" --> V
    BE -- "startet je Upload" --> X
    X -- "Zwischendatei, WebP" --> V
```

Sicherung und Auslieferung beschreibt die [Betriebsdokumentation](../betrieb/README.md).

## 2 Komponenten des Backends

Jeder Fachbereich der API ist ein Paket unter `geschenkemanager` mit Controller (Adressen), Service (Regeln,
Transaktion) und Repository (SQL über `JdbcClient` von Spring, auf Basis von JDBC, Java Database Connectivity). Ein
ORM (Object-Relational Mapping: Abbildung von Objekten auf Tabellen) gibt es nicht.

| Paket | Aufgabe |
| --- | --- |
| `account` | Anmeldung, Abmeldung, Sitzung, Schutz vor CSRF (Cross-Site Request Forgery: eine fremde Seite schickt Anfragen im Namen des Benutzers), Sperre bei Fehlversuchen, Konten aus den Einstellungen, Konto löschen |
| `person` | Personen mit Geburtstag, Zuweisung zu Anlässen, Interessen-Tags |
| `occasion` | feste Anlässe (Geburtstag, Weihnachten) und eigene Anlässe, nächster Termin |
| `gift` | Einträge in allen drei Phasen, Übergänge, Aufgaben, Geschenkeliste |
| `image` | Prüfen, Umwandeln (vips) und Ablegen der Bilddateien |
| `notification` | Benachrichtigungen erzeugen, lesen, als gelesen markieren |
| `share` | Teilen-Links anlegen und öffentlich ausliefern, Begrenzung der Abrufe |
| `suggestion` | Vorschläge nach festen Regeln, ohne KI (künstliche Intelligenz) |
| `tag` | die fünf festen Tags |
| `common` | Fehlerformat, Eingabeprüfung, Uhr, Größe der Anfrage, Präfix `/api/v1` |

## 3 Schnittstellen

**Vertrag.** [`openapi.yaml`](../api/openapi.yaml) (OpenAPI 3.1) beschreibt alle 40 Operationen. Er ändert sich nur
per Pull Request mit Zustimmung von Frontend und Backend. Der Test `OpenApiContractTest` prüft in der CI (Continuous
Integration: automatischer Bau und Test bei jeder Änderung), dass Methode und Pfad jedes Endpunkts im Backend mit dem
Vertrag übereinstimmen. Wie sich der Vertrag als übersichtliche Seite ansehen lässt (Swagger UI im Browser oder in
VS Code), steht in [`docs/api/README.md`](../api/README.md#ansehen).

**Konventionen** (Einzelheiten im Kopf von `openapi.yaml`, Zeitzone und gleichzeitiges Ändern in
[`docs/api/README.md`](../api/README.md)):

| Thema | Regel |
| --- | --- |
| Adressen | alle unter `/api/v1`, Kennungen als UUID (Universally Unique Identifier: zufällige 128-Bit-Kennung) |
| Format | JSON (JavaScript Object Notation), Listen als `{ "items": [...] }`, leere Felder `null` |
| Datum | `YYYY-MM-DD`, Zeitpunkte in UTC (Coordinated Universal Time), „heute“ nach Europe/Vienna |
| Ändern | `PUT` ersetzt den ganzen Datensatz, bei gleichzeitigem Ändern gilt die zuletzt gespeicherte Fassung |
| Größe | Body höchstens 64 KB, beim Bild-Upload 15 MB plus 64 KB für den Formularrahmen (`RequestSizeFilter`) |

**Fehlerformat.** Jeder Fehler kommt als `Problem` nach RFC 9457 (Request for Comments, Internet-Standard für
Fehlerantworten) mit einem festen `code`, nach dem sich das Frontend richtet. Bei Eingabefehlern (400
`VALIDATION_FAILED`) nennt `errors[]` jedes Feld mit eigenem Code. Alle Codes stehen im Schema `Problem` und in
[`ProblemCode.java`](../../backend/src/main/java/geschenkemanager/common/ProblemCode.java).

## 4 Datenbank

**Schema.** Das ER-Diagramm (Entity-Relationship: Tabellen und ihre Beziehungen) zeigt alle 13 Tabellen nach den
Migrationen V1 bis V5 mit den wichtigsten Spalten. Reine Zuordnungstabellen stehen ohne Spalten da.
PK (Primary Key) ist der Primärschlüssel, FK (Foreign Key) ein Fremdschlüssel, UK (Unique Key) ein eindeutiger Wert.

```mermaid
erDiagram
    account ||--o{ person : besitzt
    account ||--o{ occasion : besitzt
    account ||--o{ gift : besitzt
    account ||--o{ notification : besitzt
    account ||--o{ share : besitzt
    person ||--o{ person_occasion : ""
    occasion ||--o{ person_occasion : ""
    person ||--o{ gift : "ist Empfänger"
    occasion |o--o{ gift : "geplant für"
    gift ||--o{ task : hat
    person |o--o{ notification : "Geburtstag von"
    share ||--o{ share_person : "enthält"
    person ||--o{ share_person : ""
    share_person ||--o{ share_item : "Ideen der Person"
    gift ||--o{ share_item : "Kopie von"
    person ||--o{ person_tag : ""
    gift ||--o{ gift_tag : ""
    tag ||--o{ person_tag : ""
    tag ||--o{ gift_tag : ""

    account {
        uuid id PK
        varchar username UK
        text password_hash
        varchar display_name
        boolean test_account
        boolean active
    }
    person {
        uuid id PK
        uuid account_id FK
        varchar name
        varchar relation
        smallint birth_day
        smallint birth_month
        smallint birth_year
        varchar note
    }
    occasion {
        uuid id PK
        uuid account_id FK
        varchar kind
        varchar name
        date date
        varchar recurrence
    }
    gift {
        uuid id PK
        uuid account_id FK
        uuid person_id FK
        uuid occasion_id FK
        varchar phase
        varchar title
        varchar description
        varchar url
        varchar occasion_name
        date given_date
        smallint reaction
        uuid image_id
        timestamptz created_at
    }
    task {
        uuid id PK
        uuid gift_id FK
        bigint seq
        varchar text
        boolean done
    }
    notification {
        uuid id PK
        uuid account_id FK
        uuid person_id FK
        varchar type
        date occasion_date
        date issued_on
        boolean is_read
    }
    share {
        uuid id PK
        uuid account_id FK
        char token_hash UK
        timestamptz created_at
    }
    share_person {
        uuid share_id PK, FK
        uuid person_id PK, FK
        integer position
    }
    share_item {
        uuid share_id PK, FK
        uuid gift_id PK, FK
        uuid person_id FK
        integer position
        varchar title
        varchar url
        varchar occasion_name
        uuid image_id
    }
    tag {
        uuid id PK
        varchar name UK
        varchar tag_group
        integer position UK
    }
```

**Gespeichert wird nur, was sich nicht ableiten lässt.** Ein Eintrag speichert nur seine Phase `IDEA`, `GIFT` oder
`GIVEN`, „in Arbeit“ und „fertig“ folgen beim Lesen aus den Aufgaben. Eine Benachrichtigung speichert nur Art, Termin
und „gelesen“, ihren Inhalt berechnet jeder Abruf neu.

**Constraints.** Die Invarianten aus ENT-01 und QZ-06 prüfen `check`-Constraints in der Datenbank und zusätzlich der
Service (dort mit Feldfehler).

| Regel | Umsetzung |
| --- | --- |
| Geschenk immer mit Anlass (I3) | `gift_gift_has_occasion` |
| Datum, Reaktion 1 bis 5 und gemerkter Name des Anlasses nur bei vergangenem Geschenk | `gift_given_date`, `gift_reaction_*`, `gift_occasion_name_only_given`, „höchstens heute“ prüft der Service |
| Geburtstag: Tag und Monat nur zusammen, Jahr nur mit Tag, Jahr ab 1900 | `person_birthday_*`, `person_birth_*` |
| Eigener Anlass mit Name, Datum, Wiederholung, feste ohne | `occasion_custom_fields` |
| Feste Anlässe je Konto genau einmal | partieller Unique-Index `occasion_fixed_once_per_account` |
| Benachrichtigung nie doppelt | partielle Unique-Indizes `notification_birthday_once` und `notification_christmas_once`, Einfügen mit `on conflict do nothing` |

**Löschregeln.** Alles hängt über `on delete cascade` am Konto, die Einträge samt Zubehör an der Person. Ohne
Kaskade sind nur `gift.occasion_id` (der Service löst die Einträge vorher) und `tag_id` (Tags sind fest). Teilen-Links
mit einer gelöschten Person löscht der Service ganz.

**Migrationen.** Flyway legt das Schema beim Start an und führt die Migrationen der Reihe nach aus: V1 Konten, V2
Personen und feste Anlässe, V3 eigene Anlässe und Geschenke, V4 Benachrichtigungen und Teilen, V5 Bilder und Tags.
Jede Datei erklärt ihre Regeln im Kommentar. Eine schon ausgelieferte Migration wird nie mehr geändert, jede Änderung
kommt als neue Datei mit der nächsten Nummer ([`deploy/README.md`](../../deploy/README.md#ablauf-einer-auslieferung)).
Weil sich eine Migration nicht zurückdrehen lässt, sichert `deploy.sh` Datenbank und Bilder vor jedem Deploy.

## 5 Querschnittsthemen

**Anmeldung und Sitzung** (R.4, QZ-09, ENT-08, [`SecurityConfiguration`](../../backend/src/main/java/geschenkemanager/account/SecurityConfiguration.java)):

| Thema | Umsetzung |
| --- | --- |
| Konten | keine Registrierung. `AccountSeeder` überträgt die Konten beim Start aus den Einstellungen, fehlende sperrt er (`active = false`), ihre Daten bleiben |
| Passwort | mindestens 15 Zeichen, sonst startet das Backend nicht. Argon2id-Hash mit Salz |
| Sitzung | Cookie `GM_SESSION`, `HttpOnly`, `SameSite=Lax`, am Server `Secure`. Ablauf nach 30 Minuten ohne Anfrage. Neue Sitzungskennung bei jeder Anmeldung. Die Sitzungen liegen im Arbeitsspeicher des Backends, jeder Neustart oder Deploy meldet deshalb alle ab |
| CSRF | Cookie `XSRF-TOKEN`, das die SPA im Header `X-XSRF-TOKEN` zurückschickt. Gilt für jede ändernde Anfrage, auch den Login |
| Fehlversuche | je Benutzername 5, je IP-Adresse (Internet Protocol) 20 Fehlversuche in 15 Minuten. Danach ist der Name bzw. die Adresse 15 Minuten gesperrt, Anmeldungen ergeben 429. IPv6-Adressen zählen je Netz (die ersten 64 Bit). Zähler im Arbeitsspeicher (`LoginAttempts`) |
| Konto löschen | Nach `DELETE /account` endet jede andere Sitzung des Kontos bei ihrer nächsten Anfrage (`ActiveAccountFilter`) |

**Datentrennung je Konto.** Die Haupttabellen `person`, `occasion`, `gift`, `notification` und `share` tragen
`account_id`, alle übrigen hängen an ihnen. Jeder Zugriff beginnt mit einer Abfrage, die nach dem Konto filtert. Das
Konto kommt immer aus der Sitzung, nie aus der Anfrage. Eine fremde Kennung ergibt deshalb 404 `NOT_FOUND`
wie eine unbekannte.

**Bilder** (E8.2, ENT-06, [`ImageService`](../../backend/src/main/java/geschenkemanager/image/ImageService.java),
[`ImageConverter`](../../backend/src/main/java/geschenkemanager/image/ImageConverter.java)):

1. Prüfen: höchstens 15 MB (413), Format an den ersten Bytes JPEG (Joint Photographic Experts
   Group), PNG (Portable Network Graphics), WebP oder HEIC (High Efficiency Image Container), sonst 415.
2. Umwandeln mit `vips` (libvips mit libheif) als eigenem Prozess mit 30 Sekunden Zeitgrenze je Aufruf, damit ein
   Absturz nur diesen Aufruf trifft. Höchstens zwei Umwandlungen laufen gleichzeitig, weitere warten bis zu 30 Sekunden
   auf einen freien Platz, sonst 500. Über 50 Megapixel ergibt 413. Ergebnis ist WebP mit höchstens 1600 Pixeln an der längsten
   Seite, ohne Metadaten. `VIPS_BLOCK_UNTRUSTED=1` schaltet unsichere Leser ab.
3. Ablegen als `<Bildverzeichnis>/<Konto>/<image_id>.webp` im Volume, in der Datenbank nur die Kennung.

Weil Datei und Datenbank nicht in einer Transaktion liegen, entsteht
eine neue Datei vor dem Eintrag, eine alte verschwindet erst nach dem Commit (`ImageStore`). Schlimmstenfalls bleibt
eine Datei übrig.

**Zeitgesteuerte Benachrichtigungen** (E6.2, E7.1, ENT-04, QZ-17,
[`NotificationScheduler`](../../backend/src/main/java/geschenkemanager/notification/NotificationScheduler.java)): Ein
Lauf gleicht für jedes Konto die gespeicherten Meldungen mit den fälligen ab, legt Fehlendes an und löscht, was nicht
mehr gilt. Er läuft täglich, beim Start und vor jedem Abruf, mehrfaches Ausführen ändert nichts.
Termine stehen in der [fachlichen Dokumentation](../fachlich/README.md). Die eigene `Clock` (Europe/Vienna) ersetzen Tests
durch eine stellbare Uhr.

**Teilen-Links** (E10, ENT-10, QZ-10): Token mit 128 zufälligen Bit, gespeichert nur als Hash, höchstens 60 Abrufe je
Minute und IP-Adresse (`PublicShareFilter`). Regeln in der fachlichen Dokumentation.

**Vorschläge** (E12, ENT-05): Gewichtung nur in
[`SuggestionScores.java`](../../backend/src/main/java/geschenkemanager/suggestion/SuggestionScores.java), Regeln in der
fachlichen Dokumentation.

**Weitere Querschnitte.** `JsonInput` sammelt alle Eingabefehler. Ändernde Abläufe laufen in einer Transaktion
(`@Transactional`). Tests, Prüfungen und Auslieferung in der CI beschreibt die [Betriebsdokumentation](../betrieb/README.md).

## 6 Entwurfsentscheidungen

ENT-01 bis ENT-10 stehen mit Begründung in [Teil C des Katalogs](../anforderungen/entwurfsentscheidungen.md), ihre
Umsetzung oben. Dazu kommen drei Entscheidungen des Backends:

| Entscheidung | Umsetzung im Backend |
| --- | --- |
| SQL statt ORM | `JdbcClient` mit handgeschriebenem SQL. Das Schema entsteht allein über die Flyway-Migrationen, Abfragen und Sperren mit `for update` stehen ausdrücklich im Code. Bei 13 Tabellen bleibt das überschaubar |
| Keine Liste der Sitzungen | `ActiveAccountFilter` prüft das Konto bei jeder Anfrage. Kostet eine kleine Abfrage |
| Sitzungen und Zähler im Arbeitsspeicher | kein eigener Sitzungsspeicher. Ein Neustart meldet alle ab und setzt Sperren zurück |
