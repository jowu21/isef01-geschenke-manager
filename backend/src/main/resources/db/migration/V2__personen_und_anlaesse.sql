-- KI-Hinweis: Erstellt durch Backend mit Unterstützung von Claude Code (Anthropic)
--
-- Personen (E1.1), feste Anlässe Geburtstag und Weihnachten je Konto (E3.1) und die Zuweisung von Personen zu
-- Anlässen (E3.3). Alles hängt am Konto: Mit dem Konto verschwinden seine Personen und Anlässe, mit der Person ihre
-- Zuweisungen (on delete cascade; E1.2, R.7, QZ-06: keine verwaisten Datensätze).

create table person (
    id          uuid primary key,
    account_id  uuid         not null references account (id) on delete cascade,
    name        varchar(200) not null,
    relation    varchar(100) not null,
    -- Geburtstag in getrennten Feldern, das Jahr darf fehlen (ENT-02)
    birth_day   smallint,
    birth_month smallint,
    birth_year  smallint,
    note        varchar(2000),
    constraint person_name_not_blank check (length(btrim(name)) > 0),
    constraint person_relation_not_blank check (length(btrim(relation)) > 0),
    constraint person_birthday_day_with_month check ((birth_day is null) = (birth_month is null)),
    constraint person_birthday_year_only_with_day check (birth_year is null or birth_day is not null),
    constraint person_birth_day_range check (birth_day between 1 and 31),
    constraint person_birth_month_range check (birth_month between 1 and 12),
    constraint person_birth_year_minimum check (birth_year >= 1900)
);

create index person_account on person (account_id);

create table occasion (
    id         uuid primary key,
    account_id uuid        not null references account (id) on delete cascade,
    kind       varchar(20) not null,
    constraint occasion_kind check (kind in ('BIRTHDAY', 'CHRISTMAS')),
    -- jedes Konto hat jeden festen Anlass genau einmal
    constraint occasion_once_per_account unique (account_id, kind)
);

create table person_occasion (
    person_id   uuid not null references person (id) on delete cascade,
    occasion_id uuid not null references occasion (id) on delete cascade,
    primary key (person_id, occasion_id)
);

create index person_occasion_occasion on person_occasion (occasion_id);
