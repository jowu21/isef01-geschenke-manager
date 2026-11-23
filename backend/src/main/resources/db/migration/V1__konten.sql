-- KI-Hinweis: Erstellt durch Backend mit Unterstützung von Claude Code (Anthropic)
--
-- Konten (R.4): vorbereitete Konten aus den Einstellungen, keine Selbstregistrierung.
-- Gespeichert wird nur der Hash des Passworts (Argon2id, QZ-09).
-- Anmelden kann sich nur, wer aktiv ist: Ein Konto, das nicht mehr in den Einstellungen steht, bleibt mit seinen Daten
-- erhalten, ist aber gesperrt.

create table account (
    id            uuid primary key,
    username      varchar(64)  not null unique,
    password_hash text         not null,
    display_name  varchar(200) not null,
    test_account  boolean      not null,
    active        boolean      not null,
    constraint account_username_not_blank check (length(btrim(username)) > 0)
);
