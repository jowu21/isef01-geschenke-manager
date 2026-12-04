-- KI-Hinweis: Erstellt durch Backend mit Unterstützung von Claude Code (Anthropic)
--
-- Bilder an Einträgen (E8.2, ENT-06) und Tags an Personen und Einträgen (E12.3).

-- ---------------------------------------------------------------- Bilder
-- Ein Eintrag hat höchstens ein Bild. Die Datei liegt nicht in der Datenbank, sondern im Bildverzeichnis unter
-- {Konto}/{image_id}.webp. Hier steht nur die Kennung. Ein neues Bild bekommt eine neue Kennung, die Datei des alten
-- löscht die Anwendung nach dem Speichern.
-- Die Kopie eines Bildes in einem Teilen-Link steht seit V4 in share_item.image_id, mit eigener Kennung und Datei.

alter table gift add column image_id uuid;

-- ---------------------------------------------------------------- Tags
-- Die Tags sind für alle Konten gleich und stehen fest: die fünf Interessen (E12.3). Ihre Kennungen sind hier
-- festgelegt, damit sie auf jedem Rechner und nach jedem Neuaufsetzen dieselben sind. Das Frontend und gespeicherte
-- Zuordnungen können sich darauf verlassen.
-- tag_group: Gruppe des Tags (im Vertrag „group“, in SQL ein reserviertes Wort). position: Reihenfolge in GET /tags.

create table tag (
    id        uuid primary key,
    name      varchar(100) not null unique,
    tag_group varchar(50),
    position  integer      not null unique
);

insert into tag (id, name, tag_group, position) values
    ('6e92aa14-b0cf-4106-ac55-f2f838143728', 'Kochen', 'interesse', 1),
    ('c16918f4-97f1-44cb-946c-df68863d40c7', 'Lesen', 'interesse', 2),
    ('6530e3ad-7450-4c3d-9842-00fdb3d57964', 'Sport', 'interesse', 3),
    ('cd9bebc7-ea91-4ce9-b82b-b351645e17cc', 'Technik', 'interesse', 4),
    ('35a3fdde-5fcf-4132-a096-f305a0c502ba', 'Musik', 'interesse', 5);

-- Tags einer Person (ihre Interessen) und Tags eines Eintrags. Mit der Person bzw. dem Eintrag verschwindet die
-- Zuordnung (QZ-06), die Tags selbst bleiben. Ein Tag lässt sich nicht löschen, solange er zugeordnet ist.

create table person_tag (
    person_id uuid not null references person (id) on delete cascade,
    tag_id    uuid not null references tag (id),
    primary key (person_id, tag_id)
);

create table gift_tag (
    gift_id uuid not null references gift (id) on delete cascade,
    tag_id  uuid not null references tag (id),
    primary key (gift_id, tag_id)
);
