-- KI-Hinweis: Erstellt durch Backend mit Unterstützung von Claude Code (Anthropic)
--
-- Benachrichtigungen (E6, E7, ENT-04) und Teilen-Links (E10, ENT-10).
-- Alles hängt am Konto: Mit dem Konto verschwinden seine Benachrichtigungen und Teilen-Links (R.7, QZ-11).

-- ---------------------------------------------------------------- Benachrichtigungen
-- Gespeichert wird nur, dass es die Meldung gibt und ob sie gelesen ist. Ihr Inhalt (Personen, Einträge, bester Stand)
-- wird bei jedem Abruf neu berechnet.
--
-- BIRTHDAY: eine Meldung je Person und Termin (occasion_date = ihr nächster Geburtstag). issued_on ist der Tag, an dem
-- sie entstanden ist. Mit der Person verschwindet die Meldung.
-- CHRISTMAS_WEEKLY: ohne Person. issued_on ist der Stichtag (01., 08., 15. oder 22.12.), occasion_date der 24.12.
--
-- Die beiden Unique-Indizes gelten je nur für eine Art (partiell). Der Erzeugungslauf fügt mit
-- "on conflict do nothing" ein: Läuft er zweimal oder gleichzeitig, entsteht trotzdem nichts doppelt.

create table notification (
    id            uuid primary key,
    account_id    uuid        not null references account (id) on delete cascade,
    type          varchar(20) not null,
    person_id     uuid references person (id) on delete cascade,
    occasion_date date        not null,
    issued_on     date        not null,
    is_read       boolean     not null,
    constraint notification_type check (type in ('BIRTHDAY', 'CHRISTMAS_WEEKLY')),
    constraint notification_person_only_birthday check ((type = 'BIRTHDAY') = (person_id is not null))
);

create unique index notification_birthday_once
    on notification (account_id, person_id, occasion_date) where type = 'BIRTHDAY';
create unique index notification_christmas_once
    on notification (account_id, occasion_date, issued_on) where type = 'CHRISTMAS_WEEKLY';
create index notification_account on notification (account_id);
create index notification_person on notification (person_id);

-- ---------------------------------------------------------------- Teilen-Links
-- Ein Teilen-Link ist eine Kopie (Snapshot) der Ideen einiger Personen zum Zeitpunkt des Anlegens. Vom Token steht
-- hier nur der SHA-256-Hash (64 Hex-Zeichen): Wer die Datenbank lesen kann, kann daraus keinen Link bauen.

create table share (
    id         uuid primary key,
    account_id uuid        not null references account (id) on delete cascade,
    token_hash char(64)    not null unique,
    created_at timestamptz not null
);

create index share_account on share (account_id);

-- Die Personen eines Links in der gesendeten Reihenfolge (position), nur solche mit mindestens einer Idee. Namen
-- stehen hier nicht: Die öffentliche Ansicht zeigt „Person 1“, „Person 2“ … Wird eine Person gelöscht, löscht die
-- Anwendung vorher jeden Link, in dem sie vorkommt.

create table share_person (
    share_id  uuid    not null references share (id) on delete cascade,
    person_id uuid    not null references person (id) on delete cascade,
    position  integer not null,
    primary key (share_id, person_id)
);

create index share_person_person on share_person (person_id);

-- Die kopierten Ideen je Person in der Reihenfolge von GET /gifts (position). Kopiert werden nur Titel, Link und Name
-- des Anlasses (QZ-10). gift_id zeigt auf den Eintrag, damit dessen Löschen ihn auch hier entfernt.
-- image_id: Kopie des Bildes. Bilder gibt es noch nicht, die Spalte bleibt bis dahin leer.

create table share_item (
    share_id      uuid         not null,
    person_id     uuid         not null,
    gift_id       uuid         not null references gift (id) on delete cascade,
    position      integer      not null,
    title         varchar(200) not null,
    url           varchar(2000),
    occasion_name varchar(200),
    image_id      uuid,
    primary key (share_id, gift_id),
    constraint share_item_person foreign key (share_id, person_id)
        references share_person (share_id, person_id) on delete cascade
);

create index share_item_gift on share_item (gift_id);
create index share_item_person_index on share_item (share_id, person_id);
