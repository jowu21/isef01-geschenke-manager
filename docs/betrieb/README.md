# Betriebsdokumentation Geschenke-Manager

*KI-Hinweis: Erstellt durch Backend mit Unterstützung von Claude Code (Anthropic).*

Stand: Dezember 2026, main `8bb4f39`

Befehle und Einzelschritte stehen in der Anleitung [`deploy/README.md`](../../deploy/README.md).

## 1 Überblick

Drei Container auf einem Server mit Ubuntu 26.04 ([`deploy/compose.yaml`](../../deploy/compose.yaml)):

| Dienst | Aufgabe | Erreichbar | Daten |
|---|---|---|---|
| `caddy` | Webserver mit dem gebauten Frontend, Zertifikat, Weiterleitung an das Backend | von außen, Ports 80 und 443 | Volumes `geschenke_caddy-data`, `geschenke_caddy-config` (Zertifikat, nicht gesichert, Caddy holt es bei Verlust neu) |
| `backend` | Anwendung (Spring Boot), Schnittstelle unter `/api/*` | nur im internen Netz, ohne Weg ins Internet | Volume `geschenke_geschenke-bilder` |
| `db` | Datenbank PostgreSQL 18 | nur im internen Netz, ohne Weg ins Internet | Volume `geschenke_geschenke-db` |

## 2 Installation und Neuaufsetzen

**Erstinstallation.** Der Server wird einmalig nach den Schritten 1 bis 10 eingerichtet, Schritt 11 ist die Kontrolle
([Einrichtung des Servers](../../deploy/README.md#einrichtung-des-servers-einmalig)). Vorher muss die Adresse der
Anwendung im DNS (Domain Name System) auf den Server zeigen ([Erster Start](../../deploy/README.md#10-erster-start)). Den lokalen Start
für die Entwicklung beschreibt [`backend/README.md`](../../backend/README.md#backend-lokal-starten-für-das-frontend).

**Laufende Auslieferung.** Jeder Merge auf `main` wird nach erfolgreichen Tests automatisch ausgeliefert
([`deploy.yml`](../../.github/workflows/deploy.yml)). Am Server sichert [`deploy.sh`](../../deploy/deploy.sh) zuerst
Datenbank und Bilder, startet den neuen Stand und kehrt zum letzten guten zurück, wenn die Prüfung fehlschlägt
([Ablauf einer Auslieferung](../../deploy/README.md#ablauf-einer-auslieferung), dort auch ein früherer Stand).
Änderungen an `compose.yaml` und den Skripten holt der Betrieb von Hand an den Server
([Checkout](../../deploy/README.md#5-checkout-des-repositorys-am-server)).

**Neuaufsetzen.** Ist der ganze Server verloren, wird die tägliche Sicherung des Anbieters zurückgespielt (höchstens
einen Tag alt, mit Datenbank und Bildern). Ohne diese Sicherung wird der Server nach den Schritten 1 bis 10 neu
eingerichtet, die Daten sind dann verloren ([Wiederherstellen](../../deploy/README.md#wiederherstellen)).

## 3 Konfiguration

Einstellungen und Geheimnisse liegen nur am Server oder in GitHub, nie im Repository. Werte stehen hier bewusst nicht.

| Name | Zweck | Wo gesetzt |
|---|---|---|
| `GM_DOMAIN` | Adresse der Anwendung, für sie holt Caddy das Zertifikat | `.env` am Server (Vorlage [`.env.example`](../../deploy/.env.example)) |
| `GM_BACKEND_TAG` | laufender Stand beider Images | `.env`, setzt `deploy.sh` |
| `GM_HSTS_SEKUNDEN` | Dauer von HSTS (HTTP Strict Transport Security: der Browser verbindet sich nur noch verschlüsselt), ohne Angabe ein Jahr | optional in `.env`, Vorgabe in `compose.yaml` |
| `secrets/db_password` | Passwort der Datenbank | Datei am Server, nur für root und den Benutzer des Backends lesbar |
| `secrets/konten.properties` | Konten der Anwendung (Abschnitt 6) | Datei am Server, ebenso geschützt |
| Token der Registry | Server lädt die privaten Images, nur Leserecht | am Server bei Docker hinterlegt, nur root lesbar |
| `DEPLOY_SSH_KEY`, `DEPLOY_HOST`, `DEPLOY_KNOWN_HOSTS` | Schlüssel und Ziel der Anmeldung der CI (Continuous Integration) am Server | Secrets des Environments `production` in GitHub |
| `DEPLOY_DOMAIN` | Adresse für die Prüfung von außen | Variable in GitHub |

Die übrigen Einstellungen des Backends stehen fest in `compose.yaml` und
[`application.properties`](../../backend/src/main/resources/application.properties). Anleitung: [Einstellungen, Geheimnisse und Seiten](../../deploy/README.md#6-einstellungen-geheimnisse-und-seiten-am-server)
und [GitHub](../../deploy/README.md#9-github).

**Caddy.** Zertifikat, Umleitung auf HTTPS (verschlüsseltes Hypertext Transfer Protocol) und CSP (Content Security Policy: welche Quellen die Seite laden darf) regelt das [`Caddyfile`](../../deploy/Caddyfile), das mit dem
Frontend im Image `web` steckt ([Frontend](../../deploy/README.md#frontend)).

**Rechtsseiten.** Impressum, Datenschutzerklärung und Cookie-Hinweis liegen nur am Server als `impressum.html`,
`datenschutz.html` und `cookies.html` in `/opt/geschenke/deploy/seiten/`, dazu ihr Stil `rechtsseiten.css`. Sie
erscheinen ohne Anmeldung unter `/impressum`, `/datenschutz` und `/cookies`.

## 4 Sicherung und Wiederherstellung

| Sicherung | Wann | Inhalt | Aufbewahrung |
|---|---|---|---|
| `backups/<zeit>_vor_<tag>.dump` | vor jedem Deploy | Datenbank | die jüngsten 10 |
| `backups/<zeit>_vor_<tag>.bilder.tar` | gleich danach | alle Bilddateien | die jüngsten 10 |
| Sicherung des Anbieters | täglich | ganzer Server | 7 Tage |

Einzelheiten stehen unter [Sicherung](../../deploy/README.md#sicherung) und
[Wiederherstellen](../../deploy/README.md#wiederherstellen), den Wiederherstellungstest (QZ-06) beschreibt das
[Protokoll](../test/protokoll-qz-06-wiederherstellung.md).

## 5 Admin-Account

Der Admin-Account ist der **Betriebszugang zum Server** ([ENT-09](../anforderungen/entwurfsentscheidungen.md#ent-09)).
In der Anwendung gibt es keine Admin-Rolle, alle Konten haben dieselben Rechte und sehen nur ihre eigenen Daten
(Abschnitt 6).

| Zugang | Rechte |
|---|---|
| eigener Benutzer des Betriebs | Anmeldung nur mit SSH-Schlüssel (Secure Shell), Befehle als root über `sudo` mit Passwort, nicht in der Gruppe `docker` |
| root | direkte Anmeldung gesperrt |
| `deploy` | nur für die CI, keine Shell: darf nur `deploy-ssh.sh` ausführen, das `deploy.sh` startet |
| Konsole des Anbieters | Firewall, Sicherungen des ganzen Servers |
| Verwaltung des Repositorys in GitHub | Secrets des Environments `production`, Auslieferung von Hand über den Workflow [`deploy.yml`](../../.github/workflows/deploy.yml) |

Anmeldungen mit Passwort sind abgeschaltet ([Eigener Benutzer](../../deploy/README.md#2-eigener-benutzer-root-und-passwörter-sperren-am-server-als-root)).
Den Zugang hat nur die Rolle Backend, eine Vertretung gibt es nicht. Fällt sie aus, kann niemand sonst am Server
eingreifen. Die Auslieferung über die CI läuft weiter.

## 6 Testkonten

Ohne Selbstregistrierung gibt es nach R.4 je Teammitglied ein Testkonto und eines für den Tutor. Alle
Konten stehen in `secrets/konten.properties` mit Benutzername, Passwort (mindestens 15 Zeichen), Anzeigename und dem
Kennzeichen `test-account`, nummeriert lückenlos ab 0. Bei jedem Start gleicht das Backend die Datenbank damit ab:
Fehlende Konten legt es an, bei vorhandenen übernimmt es Passwort, Anzeigename und Kennzeichen und schaltet sie frei.
Konten, die nicht in der Datei stehen, sperrt es. Ist die Datei fehlerhaft, startet das Backend nicht.
Der Tutor bekommt seine Zugangsdaten über Redmine (ENT-08), die Teammitglieder einzeln.

Jeder Neustart des Backends meldet alle Benutzer ab und setzt die Sperren nach Fehlversuchen zurück. Neu gestartet
wird mit `sudo docker compose --project-directory /opt/geschenke/deploy restart backend`.

| Fall | Vorgehen |
|---|---|
| Testkonto in der Anwendung gelöscht | Backend neu starten. Steht das Konto weiter in der Datei, wird es leer wieder angelegt, nur mit den festen Anlässen Geburtstag und Weihnachten |
| Konto ändern oder hinzufügen | Datei am Server ändern, dann Backend neu starten |

Zugangsdaten, Vorlage und Entfernen von Konten: [Einstellungen, Geheimnisse und Seiten](../../deploy/README.md#6-einstellungen-geheimnisse-und-seiten-am-server).
