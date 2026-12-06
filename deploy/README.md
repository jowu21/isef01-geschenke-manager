# Betrieb am Server

*KI-Hinweis: Erstellt durch Backend mit Unterstützung von Claude Code (Anthropic)*

Der Geschenke-Manager läuft auf einem Server mit Ubuntu 26.04 in drei Containern: Caddy (HTTPS, einziger Dienst mit
offenen Ports), Backend und Datenbank ([`compose.yaml`](compose.yaml)). Die Daten liegen in zwei Docker-Volumes: die
Datenbank in `geschenke_geschenke-db`, die hochgeladenen Bilder in `geschenke_geschenke-bilder`. Jeder Merge auf
`main` wird automatisch ausgeliefert ([`../.github/workflows/deploy.yml`](../.github/workflows/deploy.yml)).

| Datei | Zweck |
|---|---|
| `compose.yaml` | die drei Dienste, ihre Netze, Geheimnisse und Volumes |
| `Caddyfile` | Zertifikat, Weiterleitung `/api/*` an das Backend, feste Seiten, Kopfzeilen |
| `deploy.sh` | bringt einen Stand in Betrieb: Sicherung, Start, Probe, bei Fehler zurück zum alten Stand |
| `deploy-ssh.sh` | einziger Befehl, den die CI am Server ausführen darf; ruft `deploy.sh` |
| `.env.example` | Vorlage für `.env` (Adresse und laufender Stand, keine Geheimnisse) |
| `web.Dockerfile` | Image `web` für den Dienst `caddy`: Caddy mit diesem `Caddyfile` und dem gebauten Frontend |

Nur am Server, nie im Repository (`.gitignore` in diesem Ordner): `.env`, `secrets/`, `seiten/`, `backups/`,
`verlauf.log`.

## Ablauf einer Auslieferung

1. Merge auf `main` → Workflow „Backend“ (Tests, gitleaks) läuft.
2. War er erfolgreich, startet „Auslieferung“: Image bauen, mit Trivy auf bekannte Sicherheitslücken prüfen, in die
   Registry von GitHub legen (Tag `sha-<commit>`).
3. Die CI meldet sich per SSH als Benutzer `deploy` an. Dieser Benutzer kann nur `deploy-ssh.sh` ausführen.
4. `deploy.sh` am Server: Datenbank und Bilder sichern → Image holen → Dienste starten und warten, bis sie gesund sind →
   `GET /api/v1/auth/csrf` über Caddy muss 204 liefern. Schlägt etwas fehl, läuft wieder der vorherige Stand.
5. Die CI ruft dieselbe Adresse noch einmal von außen auf.

Gebaut werden dabei zwei Images mit demselben Tag: `backend` und `web` (Caddy mit dem Frontend, Abschnitt „Frontend“).
`deploy.sh` holt beide und prüft zusätzlich `GET /` → 200. Ein Rollback nimmt beide zurück.

Von Hand: *Actions* → *Auslieferung* → *Run workflow*. Mit einem Tag im Feld `image_tag` (z. B. `sha-3b31f3e`) wird
nichts gebaut, sondern dieser frühere Stand wieder in Betrieb genommen. Am Server selbst:

```sh
sudo /opt/geschenke/deploy/deploy.sh sha-3b31f3e     # diesen Stand in Betrieb nehmen
sudo /opt/geschenke/deploy/deploy.sh --rollback      # zurück zum letzten guten Stand vor dem jetzigen
cat /opt/geschenke/deploy/verlauf.log                # was wann ausgeliefert wurde
```

**Sicherheitsupdates der Pakete im Image:** Das Image enthält Pakete aus der Paketverwaltung des Basis-Images (libvips
für die Bilder). Der Schritt, der sie installiert, kommt beim Bauen aus dem Zwischenspeicher von GitHub (`cache-from`
und `cache-to` mit `type=gha` in `.github/workflows/deploy.yml`), solange sich das Dockerfile davor nicht ändert. Neue
Fassungen der Pakete kommen deshalb nicht von selbst ins Image. Meldet Trivy eine Lücke in einem dieser Pakete, oder
soll das Image sicher den neuesten Stand haben: den Zwischenspeicher leeren (GitHub → *Actions* → *Caches*, Einträge
löschen, oder `gh cache delete --all`) und die Auslieferung von Hand starten. Dann werden alle Schritte neu
ausgeführt. Dasselbe erreicht für einen einzelnen Lauf die Zeile `no-cache: true` beim Schritt „Image bauen“. Ein
neuer Stand des Basis-Images (Vorschlag von Dependabot) baut die Schritte danach ohnehin neu.

Ein **gelöschtes Konto** (`DELETE /api/v1/account`), das weiter in den Einstellungen steht, legt das Backend beim
nächsten Start leer wieder an. Soll es ganz verschwinden, muss es auch aus den Einstellungen am Server heraus.

**Migrationen der Datenbank** (`backend/src/main/resources/db/migration`) werden nach ihrem ersten Lauf am Server
nie mehr geändert; Änderungen kommen als neue Datei mit der nächsten Nummer. Ein Rollback dreht eine Migration nicht
zurück; dafür gibt es die Sicherung vor jedem Deploy (Abschnitt „Wiederherstellen“).

## Frontend

Das Vue-Frontend (`frontend/`) kommt mit Caddy in ein gemeinsames Image `web`
([`web.Dockerfile`](web.Dockerfile)): Die erste Stufe baut es mit `npm ci` und `npm run build`, die zweite ist das
bisherige Caddy-Image mit dem `Caddyfile` und dem Ordner `dist/` unter `/srv/app`. Das `Caddyfile` steckt damit im
Image und kommt mit jedem Deploy an den Server. Frontend, `Caddyfile` und Backend eines Stands passen immer zusammen.

| Pfad | Antwort |
|---|---|
| `/api/*` | Backend, wie bisher |
| `/impressum`, `/datenschutz`, `/cookies` | Dateien aus `seiten/` am Server, wie bisher |
| `/rechtsseiten.css` | Stil dieser Seiten, ebenfalls aus `seiten/` |
| `/geteilt`, `/geteilt/*` | `index.html` mit `Referrer-Policy: no-referrer` und `X-Robots-Tag: noindex, nofollow`. Das Frontend erkennt den Link selbst |
| `/assets/*` | Dateien des Builds, ein Jahr im Browser (der Name enthält einen Prüfwert). Fehlt eine, 404 |
| alles andere | die Datei aus `dist/`, wenn es sie gibt, sonst `index.html` |

Für alle Antworten gilt eine strenge Content Security Policy (CSP): Skripte, Stile, Schriften und Anfragen nur von
der eigenen Adresse, Bilder zusätzlich als `data:` und `blob:` (Vorschau vor dem Hochladen), keine fremde Seite darf
die Anwendung in einem Rahmen zeigen. Lädt das Frontend etwas nicht, steht der Grund in der Konsole des Browsers
(„Refused to load …“). Dann die Zeile `Content-Security-Policy` im `Caddyfile` anpassen.

Im Pull Request baut der Workflow „Frontend“ ([`../.github/workflows/frontend.yml`](../.github/workflows/frontend.yml))
genau dieses Image und prüft das `Caddyfile`, sobald sich `frontend/`, das `Caddyfile` oder `web.Dockerfile` ändern.

Lokal bauen und ansehen (ohne Backend, `/api/*` antwortet dann mit 502):

```sh
docker build -f deploy/web.Dockerfile -t geschenke-web .
docker run --rm -p 8080:80 -e GM_DOMAIN=:80 -e GM_HSTS_SEKUNDEN=0 geschenke-web    # http://localhost:8080
```

### Umstellung auf das Image `web` (einmalig, beim ersten Deploy mit Frontend)

Bis zu diesem Stand hat `compose.yaml` am Server das fertige Caddy-Image und das `Caddyfile` aus dem Checkout
genommen. Die neue `compose.yaml` kommt nur von Hand an den Server. Deshalb nach dem Merge, **bevor** die
Auslieferung den Server erreicht oder gleich danach:

```sh
sudo git -C /opt/geschenke pull                                   # neue compose.yaml, deploy.sh, Caddyfile
sudo /opt/geschenke/deploy/deploy.sh sha-<commit des Merges>     # nur nötig, wenn die CI vor dem pull ausgeliefert hat
sudo docker compose --project-directory /opt/geschenke/deploy ps  # caddy mit Image ...-web, alle "healthy"
curl -sI https://<domain>/ | head -n 1                            # HTTP/2 200
```

Am besten gleich nach dem Merge, solange noch der Workflow „Backend“ läuft: Dann liefert die CI schon mit den neuen
Dateien aus. Läuft die CI vor dem `pull`, liefert sie mit der alten `compose.yaml` nur das Backend aus. Das schadet
nicht, die Probe von außen meldet dann aber `GET /` → 404 und der Lauf wird rot. Das Frontend fehlt nur bis zum
Aufruf von `deploy.sh` oben. Neu laden muss Caddy nichts: Das `Caddyfile` steckt im Image, der Container wird mit
dem neuen Image neu angelegt.

**Rollback** geht nur auf Stände ab dieser Umstellung: Für ältere gibt es kein Image `web`, `docker compose` bricht
dann beim Holen ab. Scheitert gleich der erste Deploy mit Frontend, nimmt `deploy.sh` deshalb den alten Stand nicht
von selbst zurück. Dann von Hand:

```sh
sudo git -C /opt/geschenke checkout <commit vor der Umstellung> -- deploy   # alte compose.yaml und alte Skripte
sudo /opt/geschenke/deploy/deploy.sh <letzter guter Tag aus verlauf.log>
sudo git -C /opt/geschenke checkout main -- deploy                          # danach wieder auf den neuen Stand
```

## Einrichtung des Servers (einmalig)

Platzhalter: `<ip>` = Adresse des Servers, `<admin>` = eigener Benutzer, `<domain>` = Adresse der Anwendung.
Jeder Block nennt, wo er läuft (am PC oder am Server).

### 1. Server und Firewall (Konsole des Anbieters)

- Ubuntu 26.04, Anmeldung mit SSH-Schlüssel (kein Passwort für root).
- Firewall des Anbieters, eingehend nur: TCP 22 (SSH), TCP 80 und 443 (Web), UDP 443 (HTTP/3). Docker öffnet Ports
  an der Firewall des Betriebssystems vorbei; deshalb die Firewall des Anbieters und keine `ufw`.
- Tägliche Sicherung des ganzen Servers einschalten (bei Hetzner „Backups“, 7 Tage).

### 2. Eigener Benutzer, root und Passwörter sperren (am Server, als root)

```sh
adduser <admin>                 # neuer Benutzer; das Passwort braucht später sudo
usermod -aG sudo <admin>        # darf mit sudo Befehle als root ausführen
rsync --archive --chown=<admin>:<admin> ~/.ssh /home/<admin>   # SSH-Schlüssel von root übernehmen
```

In einem **zweiten Fenster** prüfen, bevor root gesperrt wird: `ssh <admin>@<ip>` und dort `sudo -v`. Erst dann:

```sh
cat > /etc/ssh/sshd_config.d/10-anmeldung.conf <<'EOF'
# kein root, keine Passwörter: nur Schlüssel
PermitRootLogin no
PasswordAuthentication no
KbdInteractiveAuthentication no
# nur diese Benutzer, wenige Versuche, keine Tunnel
AllowUsers <admin> deploy
MaxAuthTries 3
LoginGraceTime 30
X11Forwarding no
AllowAgentForwarding no
AllowTcpForwarding no
PermitTunnel no
EOF
sshd -t && systemctl reload ssh   # sshd -t prüft die Datei; nur wenn sie stimmt, wird neu geladen
```

Danach in einem **dritten Fenster** noch einmal `ssh <admin>@<ip>` prüfen und erst dann die anderen schließen. Hat
der PC mehrere SSH-Schlüssel, den richtigen ausdrücklich angeben (`ssh -i <schlüssel> -o IdentitiesOnly=yes …`),
sonst sind die drei Versuche schon mit den falschen verbraucht. Ab hier immer als `<admin>` anmelden.

### 3. Updates und fail2ban (am Server)

```sh
sudo apt update && sudo apt full-upgrade -y          # alle Pakete auf den neuesten Stand
sudo timedatectl set-timezone Europe/Vienna
sudo apt install -y unattended-upgrades fail2ban python3-systemd
# Sicherheitsupdates automatisch, Neustart bei Bedarf um 05:30
sudo tee /etc/apt/apt.conf.d/52geschenke-unattended > /dev/null <<'EOF'
Unattended-Upgrade::Automatic-Reboot "true";
Unattended-Upgrade::Automatic-Reboot-Time "05:30";
EOF
sudo systemctl enable --now unattended-upgrades
# fail2ban sperrt Adressen nach 5 fehlgeschlagenen SSH-Anmeldungen für eine Stunde, bei Wiederholung länger
sudo tee /etc/fail2ban/jail.d/geschenke.local > /dev/null <<'EOF'
[DEFAULT]
backend = systemd
bantime = 1h
bantime.increment = true
bantime.maxtime = 1w
findtime = 10m
maxretry = 5

[sshd]
enabled = true
mode = aggressive
EOF
sudo systemctl enable --now fail2ban && sudo systemctl restart fail2ban
sudo fail2ban-client status sshd                      # Kontrolle
```

fail2ban schützt nur SSH. Die Anmeldung an der Anwendung begrenzt das Backend selbst (je Benutzername und je
Adresse).

### 4. Docker (am Server)

```sh
sudo apt install -y ca-certificates curl git
sudo install -m 0755 -d /etc/apt/keyrings
sudo curl -fsSL https://download.docker.com/linux/ubuntu/gpg -o /etc/apt/keyrings/docker.asc
echo "deb [arch=$(dpkg --print-architecture) signed-by=/etc/apt/keyrings/docker.asc] https://download.docker.com/linux/ubuntu $(. /etc/os-release && echo "$VERSION_CODENAME") stable" | sudo tee /etc/apt/sources.list.d/docker.list > /dev/null
sudo apt update
sudo apt install -y docker-ce docker-ce-cli containerd.io docker-buildx-plugin docker-compose-plugin
sudo docker run --rm hello-world                      # Kontrolle
```

`<admin>` bleibt außerhalb der Gruppe `docker` (sie wäre gleichwertig zu root); Docker-Befehle mit `sudo`.

### 5. Checkout des Repositorys (am Server)

Der Server liest das private Repository mit einem eigenen Schlüssel, der nur lesen darf (Deploy Key).

```sh
sudo ssh-keygen -q -t ed25519 -N "" -f /root/.ssh/geschenke-repo -C "server liest repo"
sudo cat /root/.ssh/geschenke-repo.pub   # auf GitHub eintragen: Repository → Settings → Deploy keys → Add (ohne Schreibrecht)
sudo git -c core.sshCommand="ssh -i /root/.ssh/geschenke-repo -o IdentitiesOnly=yes" clone git@github.com:jowu21/isef01-geschenke-manager.git /opt/geschenke
sudo git -C /opt/geschenke config core.sshCommand "ssh -i /root/.ssh/geschenke-repo -o IdentitiesOnly=yes"
```

Der Checkout gehört root: `deploy.sh` läuft als root, also darf es nur ändern können, wer ohnehin root ist.
Ändern sich `compose.yaml` oder die Skripte, holt `<admin>` den neuen Stand von Hand
(`sudo git -C /opt/geschenke pull`) und liefert danach aus. Die CI kann diese Dateien am Server nicht ändern. Das
`Caddyfile` kommt dagegen im Image `web` mit jedem Deploy (Abschnitt „Frontend“).

### 6. Einstellungen, Geheimnisse und Seiten (am Server)

```sh
cd /opt/geschenke/deploy
sudo cp .env.example .env && sudo nano .env           # GM_DOMAIN=<domain> eintragen
sudo install -d -m 700 secrets                        # Ordner, den nur root lesen darf
# Passwort der Datenbank: 32 zufällige Zeichen; es gilt ab dem ersten Start der Datenbank
openssl rand -base64 24 | tr -d '\n' | sudo tee secrets/db_password > /dev/null
sudo nano secrets/konten.properties                   # Konten, Vorlage unten
# Die Dateien gehören dem Benutzer des Backends im Container (Nummer 10001); nur er und root können sie lesen
sudo chown 10001:root secrets/db_password secrets/konten.properties
sudo chmod 400 secrets/db_password secrets/konten.properties
sudo mkdir -p seiten                                  # impressum.html, datenschutz.html, cookies.html, rechtsseiten.css hineinlegen
```

Vorlage für `secrets/konten.properties` (je Konto vier Zeilen, Nummern ab 0 ohne Lücke; Passwörter mindestens 15
Zeichen, sonst startet das Backend nicht):

```properties
geschenke.accounts[0].username=…
geschenke.accounts[0].password=…
geschenke.accounts[0].display-name=…
geschenke.accounts[0].test-account=true
```

Ein Konto, das hier steht, legt das Backend beim Start an. Die Zugangsdaten stehen nur in dieser Datei und im
Passwortmanager.

### 7. Zugriff auf die Images (am Server)

Die Images liegen privat in der Registry von GitHub. Auf GitHub → *Settings* → *Developer settings* → *Personal
access tokens* → *Tokens (classic)* ein Token **nur** mit `read:packages` anlegen, dann:

```sh
sudo docker login ghcr.io -u jowu21 --password-stdin  # Token einfügen, Enter, dann Strg+D
```

Docker legt das Token in `/root/.docker/config.json` ab (nur root lesbar).

### 8. Benutzer `deploy` für die CI

Am PC, in einem leeren Ordner (der private Teil kommt nur in GitHub, danach löschen):

```sh
ssh-keygen -q -t ed25519 -N "" -f geschenke-deploy -C "github actions deploy"
```

Am Server (öffentlichen Schlüssel aus `geschenke-deploy.pub` einsetzen):

```sh
sudo adduser --system --group --shell /bin/bash --home /home/deploy deploy   # ohne Passwort
sudo install -d -m 755 -o root -g root /home/deploy/.ssh
echo 'restrict,command="/opt/geschenke/deploy/deploy-ssh.sh" ssh-ed25519 AAAA… github actions deploy' \
  | sudo tee /home/deploy/.ssh/authorized_keys > /dev/null
sudo chmod 644 /home/deploy/.ssh/authorized_keys      # gehört root: deploy kann die Datei nicht ändern
# deploy darf genau ein Skript als root starten
echo 'deploy ALL=(root) NOPASSWD: /opt/geschenke/deploy/deploy.sh' | sudo tee /etc/sudoers.d/geschenke-deploy > /dev/null
sudo chmod 440 /etc/sudoers.d/geschenke-deploy && sudo visudo -c
# egal, was der Client verlangt: für deploy läuft nur deploy-ssh.sh, ohne Terminal und ohne Tunnel
sudo tee /etc/ssh/sshd_config.d/30-deploy.conf > /dev/null <<'EOF'
Match User deploy
    ForceCommand /opt/geschenke/deploy/deploy-ssh.sh
    PermitTTY no
    AllowAgentForwarding no
    AllowTcpForwarding no
    X11Forwarding no
    PermitTunnel no
EOF
sudo sshd -t && sudo systemctl reload ssh
```

Probe am PC. Beide Aufrufe müssen ablehnen: der erste mit `deploy-ssh: erwartet genau ein Wort …`, der zweite mit
`deploy-ssh: erwartet sha-<commit> oder --rollback`. Eine Shell bekommt dieser Benutzer nie.

```sh
ssh-keyscan -t ed25519 <ip> > known_hosts_geschenke && ssh-keygen -lf known_hosts_geschenke
ssh -i geschenke-deploy -o IdentitiesOnly=yes deploy@<ip>
ssh -i geschenke-deploy -o IdentitiesOnly=yes deploy@<ip> bash
```

Der Fingerabdruck aus `ssh-keygen -lf` muss derselbe sein wie am Server
(`ssh-keygen -lf /etc/ssh/ssh_host_ed25519_key.pub`).

### 9. GitHub

Zuerst unter *Settings* → *Environments* das Environment `production` anlegen und unter *Deployment branches* nur
`main` zulassen. Die drei Secrets dort als **Secrets des Environments** eintragen, nicht als Secrets des
Repositorys: Nur so kommt ein Workflow von einem anderen Branch nicht an den Schlüssel für den Server. Die Variable
steht unter *Settings* → *Secrets and variables* → *Actions*.

| Art | Name | Inhalt |
|---|---|---|
| Secret | `DEPLOY_SSH_KEY` | Inhalt von `geschenke-deploy` (privater Schlüssel, ganze Datei) |
| Secret | `DEPLOY_HOST` | `<ip>`, genau die Adresse aus `ssh-keyscan` (ohne Benutzer) |
| Secret | `DEPLOY_KNOWN_HOSTS` | Inhalt von `known_hosts_geschenke` |
| Variable | `DEPLOY_DOMAIN` | `<domain>`, dieselbe wie `GM_DOMAIN` in `.env` |

Danach `geschenke-deploy` und `known_hosts_geschenke` am PC löschen.

### 10. Erster Start

Vorher muss `<domain>` auf den Server zeigen: ein A-Eintrag auf `<ip>`, kein AAAA-Eintrag (Abschnitt 11). Caddy holt
das Zertifikat beim ersten Start; ohne den Eintrag scheitern der Abruf und damit die Probe.

Sobald „Auslieferung“ einmal gelaufen ist, läuft die Anwendung. Ohne CI geht es mit einem vorhandenen Tag auch von
Hand: `sudo /opt/geschenke/deploy/deploy.sh sha-<commit>` (nicht `main`: dieser Tag wandert mit jedem Bau weiter und
taugt nicht als Stand, zu dem man zurückkehren kann). Kontrolle:

```sh
sudo docker compose --project-directory /opt/geschenke/deploy ps    # drei Dienste, alle "healthy"
curl -i https://<domain>/api/v1/auth/csrf                           # 204 und ein Cookie XSRF-TOKEN mit "Secure"
```

### 11. Kontrolle: Welche Adresse des Clients kommt an?

Die Sperre je Adresse funktioniert nur, wenn das Backend die Adresse des Clients sieht und nicht die des
Docker-Netzes (`172.x`). Sonst teilen sich alle Besucher einen Zähler, und 20 Fehlversuche eines Einzelnen sperren
die Anmeldung für alle.

IPv4, von zwei verschiedenen Netzen aus (z. B. PC im WLAN und Handy im Mobilfunknetz):

1. Vom PC 21-mal mit falschem Passwort anmelden, **jedes Mal mit einem anderen erfundenen Benutzernamen**; der 21.
   Versuch muss 429 liefern. (Mit immer demselben Namen greift nach fünf Versuchen die Sperre je Benutzername, und
   die Adresse wird gar nicht gesperrt.)
2. Sofort danach vom Handy mit einem echten Konto anmelden. Das muss gelingen. Ist auch das Handy gesperrt, sieht
   das Backend nur eine gemeinsame Adresse.
3. 15 Minuten warten oder das Backend neu starten (`sudo docker compose --project-directory /opt/geschenke/deploy restart backend`), dann ist die Sperre weg.

IPv6:

```sh
dig +short AAAA <domain>      # IPv6-Adressen, unter denen <domain> erreichbar ist (Paket bind9-dnsutils)
```

In der Ausgabe darf keine IPv6-Adresse stehen. Dann kommt kein gewöhnlicher Besucher über IPv6; wer die
IPv6-Adresse des Servers kennt und sie gezielt anspricht, erscheint beim Backend unter der Adresse des
Docker-Netzes und teilt sich dort einen Zähler mit allen, die es ebenso machen. Bekommt die Anwendung später eine
Adresse mit IPv6-Eintrag, vorher im Netz `web` von `compose.yaml` IPv6 einschalten (`enable_ipv6: true`) und die
Kontrolle oben über IPv6 wiederholen. IPv6-Adressen
zählt das Backend je Netz (die ersten 64 Bit), weil ein einzelner Anschluss sehr viele davon hat.

## Sicherung

Vor jedem Deploy legt `deploy.sh` zwei Dateien mit demselben Zeitstempel nach `backups/` (je die jüngsten 10 bleiben):

| Datei | Inhalt |
|---|---|
| `<zeit>_vor_<tag>.dump` | die Datenbank (`pg_dump`) |
| `<zeit>_vor_<tag>.bilder.tar` | alle Bilddateien: der Inhalt des Volumes `geschenke_geschenke-bilder` |

Beide gehören zusammen: Die Datenbank nennt zu jedem Bild nur eine Kennung, die Datei dazu liegt im Volume (je Konto
ein Ordner, darin `<kennung>.webp`). Eine Datenbank ohne die passenden Dateien zeigt Einträge, deren Bild fehlt.

- Die Bilder werden gleich nach der Datenbank gesichert, während die Anwendung weiterläuft. Lädt in diesen Sekunden
  jemand ein Bild hoch oder löscht eines, kann die Sicherung der Bilder um dieses eine Bild von der Sicherung der
  Datenbank abweichen. Der Deploy läuft trotzdem weiter. Eine überzählige Datei stört nicht; fehlt eine Datei, hat der Eintrag nach dem Einspielen kein
  abrufbares Bild.
- Jede Sicherung enthält alle Bilder. Mit vielen Bildern wächst `backups/` deshalb auf das Zehnfache des Volumes.
  Platz prüfen mit `sudo du -sh /opt/geschenke/deploy/backups` und `sudo docker system df -v`.
- Gibt es das Volume noch nicht (erster Deploy eines Stands mit Bildern), meldet `deploy.sh` das und sichert nur die
  Datenbank.
- Außerhalb des Servers liegt beides nur über die tägliche Sicherung des ganzen Servers beim Anbieter (Abschnitt 1).

## Wiederherstellen

Datenbank und Bilder aus Sicherungen mit demselben Zeitstempel einspielen:

```sh
cd /opt/geschenke/deploy
sudo docker compose stop backend                                    # niemand schreibt mehr in die Datenbank
# Die Datenbank leeren: Sonst bleiben Tabellen liegen, die es zum Zeitpunkt der Sicherung noch nicht gab, und die
# nächste Migration scheitert daran.
sudo docker compose exec -T db psql -U geschenke -d geschenke -c 'DROP SCHEMA public CASCADE; CREATE SCHEMA public;'
# in einer Shell als root, weil nur root den Ordner backups/ lesen darf
sudo sh -c 'docker compose exec -T db pg_restore -U geschenke -d geschenke < backups/<datei>.dump'
# Die Bilder: Ein kurzlebiger Container aus dem Image der Datenbank (es enthält tar) leert das Volume und packt die
# Sicherung hinein. Die Dateien gehören danach wieder dem Benutzer des Backends (Nummer 10001).
image=$(sudo docker inspect --format '{{.Config.Image}}' "$(sudo docker compose ps -q db)")
sudo sh -c "docker run --rm -i --network none -v geschenke_geschenke-bilder:/bilder --entrypoint sh $image \
  -c 'find /bilder -mindepth 1 -delete && tar -C /bilder --numeric-owner -xf -' < backups/<datei>.bilder.tar"
sudo ./deploy.sh <tag, der zu dieser Sicherung passt>
```

Gibt es zur Sicherung der Datenbank keine Datei `.bilder.tar` (Stand vor den Bildern), entfallen die drei Zeilen zu
den Bildern.

Die ganze Ausgabe jedes Laufs von `deploy.sh` steht in `deploy.log`, auch wenn die Verbindung der CI abgebrochen ist.

Ist der ganze Server verloren: Sicherung des Anbieters zurückspielen (höchstens ein Tag alt, mit Datenbank und
Bildern). Ohne diese: Abschnitte 1 bis 10 erneut, die Daten sind dann verloren.

## Aufräumen

Ältere Stände des Backends (`sha-…`) bleiben als Images liegen, damit ein Rollback ohne Registry geht. Gelegentlich:

```sh
sudo docker image prune -a      # entfernt alle Images, die kein laufender Container benutzt
```

Danach kann `deploy.sh --rollback` den vorherigen Stand nur noch starten, wenn er sich aus der Registry holen lässt.
