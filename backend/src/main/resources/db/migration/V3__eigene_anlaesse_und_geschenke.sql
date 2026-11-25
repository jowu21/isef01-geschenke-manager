-- KI-Hinweis: Erstellt durch Backend mit Unterstützung von Claude Code (Anthropic)
--
-- Eigene Anlässe (E3.2), Einträge (Ideen, Geschenke, vergangene Geschenke; ENT-01) und ihre Aufgaben (E4.2).

-- ---------------------------------------------------------------- eigene Anlässe
-- Ein eigener Anlass (CUSTOM) hat Name, Datum und Wiederholung; die festen Anlässe haben nichts davon, ihr Name und
-- ihr Datum stehen im Code. Ein Konto hat beliebig viele eigene Anlässe, die festen aber weiterhin je genau einmal.

alter table occasion drop constraint occasion_kind;
alter table occasion drop constraint occasion_once_per_account;

alter table occasion
    add column name       varchar(200),
    add column date       date,
    add column recurrence varchar(10);

alter table occasion
    add constraint occasion_kind check (kind in ('BIRTHDAY', 'CHRISTMAS', 'CUSTOM')),
    add constraint occasion_recurrence check (recurrence in ('YEARLY', 'ONCE')),
    add constraint occasion_custom_fields check (
        (kind = 'CUSTOM' and name is not null and date is not null and recurrence is not null)
        or (kind <> 'CUSTOM' and name is null and date is null and recurrence is null)),
    add constraint occasion_name_not_blank check (length(btrim(name)) > 0);

create unique index occasion_fixed_once_per_account on occasion (account_id, kind) where kind <> 'CUSTOM';

-- ---------------------------------------------------------------- Einträge
-- Gespeichert wird nur die Phase: IDEA (Idee), GIFT (Geschenk) oder GIVEN (vergangenes Geschenk). Ob ein Geschenk
-- noch in Arbeit (IN_PROGRESS) oder fertig (READY) ist, folgt beim Lesen aus seinen Aufgaben; so kann der Status nie
-- den Aufgaben widersprechen.
--
-- occasion_id: bei IDEA „geplant für“ (optional), bei GIFT Pflicht, bei GIVEN optional. Ein Anlass lässt sich nur
-- löschen, wenn kein Eintrag mehr auf ihn zeigt (keine Löschregel); die Anwendung löst die Einträge vorher.
-- occasion_name: nur bei GIVEN, und nur wenn der Anlass gelöscht wurde; dann bleibt sein letzter Name sichtbar.

create table gift (
    id            uuid primary key,
    account_id    uuid          not null references account (id) on delete cascade,
    person_id     uuid          not null references person (id) on delete cascade,
    phase         varchar(10)   not null,
    title         varchar(200)  not null,
    description   varchar(2000),
    url           varchar(2000),
    occasion_id   uuid references occasion (id),
    occasion_name varchar(200),
    given_date    date,
    reaction      smallint,
    created_at    timestamptz   not null,
    constraint gift_phase check (phase in ('IDEA', 'GIFT', 'GIVEN')),
    constraint gift_title_not_blank check (length(btrim(title)) > 0),
    -- ein Geschenk ist immer für einen Anlass (Invariante I1)
    constraint gift_gift_has_occasion check (phase <> 'GIFT' or occasion_id is not null),
    -- verschenkt heißt: mit Datum; Ideen und Geschenke haben keines
    constraint gift_given_date check ((phase = 'GIVEN') = (given_date is not null)),
    constraint gift_reaction_range check (reaction between 1 and 5),
    constraint gift_reaction_only_given check (reaction is null or phase = 'GIVEN'),
    constraint gift_occasion_name_only_given check (occasion_name is null or phase = 'GIVEN')
);

create index gift_account on gift (account_id);
create index gift_person on gift (person_id);
create index gift_occasion on gift (occasion_id);

-- ---------------------------------------------------------------- Aufgaben
-- Reihenfolge = Reihenfolge des Anlegens; dafür zählt die Datenbank in seq hoch (eine Uhrzeit könnte gleich sein).

create table task (
    id      uuid primary key,
    gift_id uuid         not null references gift (id) on delete cascade,
    seq     bigint       generated always as identity,
    text    varchar(200) not null,
    done    boolean      not null,
    constraint task_text_not_blank check (length(btrim(text)) > 0)
);

create index task_gift on task (gift_id, seq);
