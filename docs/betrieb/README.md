# Betriebsdokumentation Geschenke-Manager

*KI-Hinweis: Erstellt durch Backend mit Unterstützung von Claude Code (Anthropic).*

Stand: Dezember 2026, main `b9df0bf`

Befehle und Einzelschritte stehen in der Anleitung [`deploy/README.md`](../../deploy/README.md).

## 1. Überblick

Drei Container auf einem Server mit Ubuntu 26.04 ([`deploy/compose.yaml`](../../deploy/compose.yaml)):

| Dienst | Aufgabe | Erreichbar | Daten |
|---|---|---|---|
| `caddy` | Webserver mit dem gebauten Frontend, Zertifikat, Weiterleitung an das Backend | von außen, Ports 80 und 443 | – |
| `backend` | Anwendung (Spring Boot), Schnittstelle unter `/api/*` | nur im internen Netz, ohne Weg ins Internet | Volume `geschenke_geschenke-bilder` |
| `db` | Datenbank PostgreSQL 18 | nur im internen Netz, ohne Weg ins Internet | Volume `geschenke_geschenke-db` |

## 2. Installation und Neuaufsetzen

**Erstinstallation.** Der Server wird einmalig nach den Schritten 1 bis 10 eingerichtet, Schritt 11 ist die Kontrolle
([Einrichtung des Servers](../../deploy/README.md#einrichtung-des-servers-einmalig)). Vorher muss die Adresse der
Anwendung im Domain Name System (DNS) auf den Server zeigen ([Erster Start](../../deploy/README.md#10-erster-start)).

**Laufende Auslieferung.** Jeder Merge auf `main` wird nach erfolgreichen Tests automatisch ausgeliefert
([`deploy.yml`](../../.github/workflows/deploy.yml)). Am Server sichert [`deploy.sh`](../../deploy/deploy.sh) zuerst
Datenbank und Bilder, startet den neuen Stand und kehrt zum letzten guten zurück, wenn die Prüfung fehlschlägt
([Ablauf einer Auslieferung](../../deploy/README.md#ablauf-einer-auslieferung)).

**Früheren Stand in Betrieb nehmen.** Über den Workflow mit einem Tag oder am Server mit `deploy.sh` und einem Tag
oder `--rollback`. Migrationen der Datenbank dreht das nicht zurück, dafür gibt es die Sicherung (Abschnitt 4).

**Neuaufsetzen.** Ist der ganze Server verloren, wird die tägliche Sicherung des Anbieters zurückgespielt (höchstens
einen Tag alt, mit Datenbank und Bildern). Ohne diese Sicherung wird der Server nach den Schritten 1 bis 10 neu
eingerichtet, die Daten sind dann verloren ([Wiederherstellen](../../deploy/README.md#wiederherstellen)).
Änderungen an `compose.yaml` und den Skripten holt der Betrieb von Hand an den Server, die CI (Continuous
Integration: automatischer Bau und Test bei jeder Änderung) ändert sie nicht
([Checkout](../../deploy/README.md#5-checkout-des-repositorys-am-server)).

## 3. Konfiguration

Einstellungen und Geheimnisse liegen nur am Server oder in GitHub, nie im Repository. Werte stehen hier bewusst nicht.

| Name | Zweck | Wo gesetzt |
|---|---|---|
| `GM_DOMAIN` | Adresse der Anwendung, für sie holt Caddy das Zertifikat | `.env` am Server (Vorlage [`.env.example`](../../deploy/.env.example)) |
| `GM_BACKEND_TAG` | laufender Stand beider Images | `.env`, setzt `deploy.sh` |
| `GM_HSTS_SEKUNDEN` | Dauer der HTTP Strict Transport Security (HSTS, Browser nutzt nur noch verschlüsselte Verbindungen), ohne Angabe ein Jahr | optional in `.env`, Vorgabe in `compose.yaml` |
| `secrets/db_password` | Passwort der Datenbank | Datei am Server, nur für root und den Benutzer des Backends lesbar |
| `secrets/konten.properties` | Konten der Anwendung (Abschnitt 6) | Datei am Server, ebenso geschützt |
| Token der Registry | Server lädt die privaten Images, nur Leserecht | am Server bei Docker hinterlegt, nur root lesbar |
| `DEPLOY_SSH_KEY`, `DEPLOY_HOST`, `DEPLOY_KNOWN_HOSTS` | Schlüssel und Ziel der Anmeldung der CI am Server | Secrets des Environments `production` in GitHub |
| `DEPLOY_DOMAIN` | Adresse für die Prüfung von außen | Variable in GitHub |

Die übrigen Einstellungen des Backends stehen fest in `compose.yaml` und
[`application.properties`](../../backend/src/main/resources/application.properties). Anleitung: [Einstellungen, Geheimnisse und Seiten](../../deploy/README.md#6-einstellungen-geheimnisse-und-seiten-am-server)
und [GitHub](../../deploy/README.md#9-github).

**Caddy.** Caddy holt und erneuert das Zertifikat selbst, leitet von Hypertext Transfer Protocol (HTTP) auf die
verschlüsselte Variante HTTPS um und setzt eine strenge Content Security Policy (CSP, Regeln, welche Quellen der Browser laden darf). Das
[`Caddyfile`](../../deploy/Caddyfile) steckt mit dem Frontend im Image `web` und kommt mit jedem Deploy an den Server
([Frontend](../../deploy/README.md#frontend)).

**Rechtsseiten.** Impressum, Datenschutzerklärung und Cookie-Hinweis liegen nicht im Repository, sondern nur am Server
als `impressum.html`, `datenschutz.html` und `cookies.html` im Ordner `/opt/geschenke/deploy/seiten/`. `compose.yaml`
bindet diesen Ordner nur lesbar als `/srv/seiten` in den Container `caddy` ein. Caddy liefert die Seiten ohne Anmeldung
unter `/impressum`, `/datenschutz` und `/cookies` aus und hängt dafür `.html` an den Pfad. Änderungen an den Dateien
gelten ohne Neustart.

## 4. Sicherung und Wiederherstellung

| Sicherung | Wann | Inhalt | Aufbewahrung |
|---|---|---|---|
| `backups/<zeit>_vor_<tag>.dump` | vor jedem Deploy | Datenbank | die jüngsten 10 |
| `backups/<zeit>_vor_<tag>.bilder.tar` | gleich danach | alle Bilddateien | die jüngsten 10 |
| Sicherung des Anbieters | täglich | ganzer Server | 7 Tage |

Datenbank und Bilder mit demselben Zeitstempel gehören zusammen. Weil die Bilder im laufenden Betrieb gesichert
werden, kann ein gerade geändertes Bild abweichen.
Außerhalb des Servers liegen die Daten nur in der Sicherung des Anbieters ([Sicherung](../../deploy/README.md#sicherung)).

Zum Wiederherstellen werden Datenbank und Bilder-Volume bei gestopptem Backend geleert und aus der Sicherung befüllt,
dann startet `deploy.sh` den passenden Stand ([Wiederherstellen](../../deploy/README.md#wiederherstellen)).

Den Wiederherstellungstest (QZ-06) beschreibt das [Protokoll](../test/protokoll-qz-06-wiederherstellung.md).

## 5. Admin-Account

Der Admin-Account ist der **Betriebszugang zum Server**. In der Anwendung gibt es keine Admin-Rolle, alle Konten
haben dieselben Rechte und sehen nur ihre eigenen Daten.

| Zugang | Rechte |
|---|---|
| eigener Benutzer des Betriebs | Anmeldung nur mit SSH-Schlüssel (Secure Shell: verschlüsselter Zugang zur Kommandozeile), Befehle als root über `sudo` mit Passwort, nicht in der Gruppe `docker` |
| root | direkte Anmeldung gesperrt |
| `deploy` | nur für die CI, darf genau ein Skript ausführen, keine Shell |
| Konsole des Anbieters | Firewall, Sicherungen des ganzen Servers |

Anmeldungen mit Passwort sind abgeschaltet ([Eigener Benutzer](../../deploy/README.md#2-eigener-benutzer-root-und-passwörter-sperren-am-server-als-root)).
Den Zugang hat nur die Rolle Backend, eine Vertretung gibt es nicht. Fällt sie aus, kann niemand sonst am Server
eingreifen. Die Auslieferung über die CI läuft weiter.

## 6. Testkonten

Ohne Selbstregistrierung gibt es nach R.4 je Teammitglied ein Testkonto und eines für den Tutor. Alle
Konten stehen in `secrets/konten.properties` mit Benutzername, Passwort (mindestens 15 Zeichen), Anzeigename und dem
Kennzeichen `test-account`. Bei jedem Start gleicht das Backend die Datenbank damit ab: Fehlende Konten legt es an,
bei vorhandenen übernimmt es Passwort, Anzeigename und Kennzeichen und schaltet sie frei. Konten, die nicht in der
Datei stehen, sperrt es. Ist die Datei fehlerhaft, startet das Backend nicht. Die Zugangsdaten werden nicht im
Repository abgelegt. Die Teammitglieder und der Tutor haben ihre Zugangsdaten einzeln von der Rolle Backend erhalten.

Jeder Neustart des Backends meldet alle Benutzer ab und setzt die Sperren nach Fehlversuchen zurück. Neu gestartet
wird mit `sudo docker compose --project-directory /opt/geschenke/deploy restart backend`.

| Fall | Vorgehen |
|---|---|
| Testkonto in der Anwendung gelöscht | Backend neu starten. Steht das Konto weiter in der Datei, wird es leer wieder angelegt, nur mit den festen Anlässen Geburtstag und Weihnachten |
| Konto ändern oder hinzufügen | Datei am Server ändern, dann Backend neu starten |
| Konto dauerhaft entfernen | erst in der Anwendung löschen (Konto löschen), dann aus der Datei streichen und Backend neu starten. Ein nur gestrichenes Konto ist gesperrt, seine Daten bleiben erhalten |
| Daten eines schon gesperrten Kontos löschen | Konto wieder in die Datei aufnehmen und Backend neu starten (das schaltet es frei), anmelden, Konto löschen, dann aus der Datei streichen und neu starten |
