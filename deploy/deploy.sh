#!/usr/bin/env bash
# KI-Hinweis: Erstellt durch Backend mit Unterstützung von Claude Code (Anthropic)
#
# Bringt einen Stand, den die CI gebaut hat (Images backend und web mit demselben Tag), am Server in Betrieb:
#   sudo /opt/geschenke/deploy/deploy.sh <tag>          z. B. sha-3b31f3e
#   sudo /opt/geschenke/deploy/deploy.sh --rollback     zurück zum letzten guten Stand vor dem jetzigen
# Gestartet von Hand oder vom Workflow deploy.yml über SSH (Benutzer deploy, deploy-ssh.sh). Anleitung: README.md.
#
# 1. Sicherung der Datenbank und der Bilder in backups/ (eine Migration der Datenbank lässt sich nicht zurückdrehen)
# 2. GM_BACKEND_TAG=<tag> in .env (compose.yaml nimmt den Tag von dort)
# 3. Images holen, Dienste starten und warten, bis alle laufen und gesund sind
# 4. Probe über Caddy mit dem echten Zertifikat: GET /api/v1/auth/csrf muss 204 liefern, GET / (Frontend) 200
# 5. Schlägt etwas fehl: letzter guter Stand wieder in Betrieb (Rollback), das Skript endet mit Fehler
# Jeder Lauf steht in verlauf.log (Zeit, Ergebnis, Tag, Tag davor), seine ganze Ausgabe in deploy.log.
set -euo pipefail

DIR=$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)

# Die eigentliche Arbeit läuft losgelöst vom Aufrufer und schreibt nach deploy.log; der Aufrufer liest nur mit.
# Bricht die SSH-Verbindung der CI mitten im Lauf ab, läuft der Deploy deshalb zu Ende (samt Rollback und Verlauf),
# statt halb fertig stehen zu bleiben.
if [[ -z ${GM_DEPLOY_LOSGELOEST:-} ]]; then
    PROTOKOLL=$DIR/deploy.log
    touch "$PROTOKOLL"
    anfang=$(stat -c %s "$PROTOKOLL")
    GM_DEPLOY_LOSGELOEST=1 setsid "$0" "$@" >>"$PROTOKOLL" 2>&1 </dev/null &
    lauf=$!
    # zeigt, was dieser Lauf schreibt, und endet mit ihm
    tail -c "+$((anfang + 1))" -f --pid="$lauf" "$PROTOKOLL" 2>/dev/null || true
    ergebnis=0
    wait "$lauf" || ergebnis=$?
    exit "$ergebnis"
fi
ENV_FILE=$DIR/.env
BACKUP_DIR=$DIR/backups
VERLAUF=$DIR/verlauf.log
# so lange dürfen die Dienste bis "gesund" brauchen (Sekunden)
WARTEN=${WARTEN:-300}
# so viele Sicherungen bleiben liegen
SICHERUNGEN=${SICHERUNGEN:-10}
# Docker-Volume mit den Bilddateien: Name des Projekts aus compose.yaml (geschenke), dann der Name des Volumes
BILDER_VOLUME=geschenke_geschenke-bilder

log() { echo "deploy: $*"; }
compose() { docker compose --project-directory "$DIR" "$@"; }
wert() { sed -n "s/^$1=//p" "$ENV_FILE" | tail -n 1; }
verlauf() { printf '%s %s %s (davor: %s)\n' "$(date -Iseconds)" "$1" "$2" "${3:--}" >>"$VERLAUF"; }

(($# == 1)) || {
    echo "Aufruf: deploy.sh <tag|--rollback>" >&2
    exit 2
}
tag=$1
# Der Tag landet in .env und in einer Befehlszeile: nur, was Docker in einem Tag erlaubt
if [[ $tag != --rollback && ! $tag =~ ^[A-Za-z0-9_][A-Za-z0-9_.-]{0,127}$ ]]; then
    log "ungültiger Tag: $tag"
    exit 2
fi
[[ -f $ENV_FILE ]] || {
    log "$ENV_FILE fehlt (Vorlage: .env.example)"
    exit 1
}
domain=$(wert GM_DOMAIN)
[[ -n $domain ]] || {
    log "GM_DOMAIN fehlt in $ENV_FILE"
    exit 1
}

# nie zwei Läufe gleichzeitig
exec 9>/run/lock/geschenke-deploy.lock
flock -w 600 9 || {
    log "ein anderer Lauf ist noch nicht fertig"
    exit 1
}

vorher=$(wert GM_BACKEND_TAG)
# Stand, zu dem es bei einem Fehler zurückgeht: der letzte, der laut Verlauf gesund lief (nicht einfach der Wert aus
# .env, denn der kann von einem gescheiterten Lauf stammen). Ohne Verlauf der Stand aus .env.
zurueck=$( (grep -E ' (ok|rollback) ' "$VERLAUF" 2>/dev/null || true) | awk '{ print $3 }' | tail -n 1 || true)
[[ -n $zurueck ]] || zurueck=$vorher
# Ein neuer Stand wird aus der Registry geholt; bei einem Rollback liegt das Image schon auf dem Server.
holen=ja
if [[ $tag == --rollback ]]; then
    holen=nein
    # der jüngste gute Stand im Verlauf, der nicht der laufende ist; ein zweites --rollback wechselt deshalb wieder
    # zurück. Für einen noch älteren Stand den Tag angeben.
    tag=$( (grep ' ok ' "$VERLAUF" 2>/dev/null || true) | awk '{ print $3 }' | grep -vxF -- "$vorher" | tail -n 1 || true)
    [[ -n $tag ]] || {
        log "kein früherer guter Stand in $VERLAUF"
        exit 1
    }
    log "Rollback auf $tag"
fi

tag_setzen() {
    if grep -q '^GM_BACKEND_TAG=' "$ENV_FILE"; then
        sed -i "s|^GM_BACKEND_TAG=.*|GM_BACKEND_TAG=$1|" "$ENV_FILE"
    else
        printf 'GM_BACKEND_TAG=%s\n' "$1" >>"$ENV_FILE"
    fi
}

# Sicherung nur, wenn die Datenbank schon läuft (beim allerersten Deploy gibt es noch nichts zu sichern)
sichern() {
    if [[ -z $vorher ]]; then
        log "keine Sicherung: erster Deploy (noch kein GM_BACKEND_TAG in .env)"
        return 0
    fi
    # Die Datenbank muss für die Sicherung laufen; war sie gestoppt, wird sie hier gestartet. Scheitert das, bricht
    # das Skript ab, statt ohne Sicherung weiterzumachen.
    if ! compose up -d --wait --wait-timeout "$WARTEN" db </dev/null; then
        log "Die Datenbank startet nicht; es wurde nichts geändert"
        verlauf db-start-fehlgeschlagen "$tag" "$vorher"
        exit 1
    fi
    install -d -m 700 "$BACKUP_DIR"
    local datei
    datei=$BACKUP_DIR/$(date +%Y-%m-%d_%H%M%S)_vor_$tag.dump
    # erst unter anderem Namen schreiben: eine abgebrochene Sicherung sieht dann nie wie eine fertige aus
    if ! compose exec -T db pg_dump -U geschenke -Fc geschenke >"$datei.teil" </dev/null; then
        rm -f "$datei.teil"
        log "Sicherung FEHLGESCHLAGEN; es wurde nichts geändert, es läuft weiter $vorher"
        verlauf sicherung-fehlgeschlagen "$tag" "$vorher"
        exit 1
    fi
    mv "$datei.teil" "$datei"
    log "Sicherung: $datei ($(du -h "$datei" | cut -f1))"
    bilder_sichern "${datei%.dump}.bilder.tar"
    # nur die jüngsten behalten; von Hand abgelegte Dateien mit anderem Namen bleiben liegen
    local muster
    for muster in '*_vor_*.dump' '*_vor_*.bilder.tar'; do
        find "$BACKUP_DIR" -name "$muster" -printf '%T@ %p\n' | sort -rn | tail -n +$((SICHERUNGEN + 1)) | cut -d' ' -f2- \
            | xargs -r rm -f
    done
}

# Sicherung der Bilder nach $1: der ganze Inhalt des Volumes als tar-Datei, gleich nach der Sicherung der Datenbank
# und mit demselben Zeitstempel im Namen. Die Datenbank nennt nur die Kennungen der Bilder; ohne die Dateien dazu
# wäre eine eingespielte Sicherung der Datenbank ohne Bilder.
bilder_sichern() {
    local datei=$1 image
    # Das Volume entsteht beim ersten Start eines Backends, das Bilder kennt. Vorher gibt es nichts zu sichern.
    if ! docker volume inspect "$BILDER_VOLUME" >/dev/null 2>&1; then
        log "keine Sicherung der Bilder: das Volume $BILDER_VOLUME gibt es noch nicht"
        return 0
    fi
    # Gelesen wird das Volume von einem kurzlebigen Container, der es nur lesend einhängt und kein Netz hat. So geht
    # die Sicherung auch, wenn das Backend gerade nicht läuft. Als Image dient das der Datenbank: Es liegt schon am
    # Server und enthält tar. Der Ordner tmp (Zwischendateien einer laufenden Umwandlung) bleibt draußen. Der Besitzer
    # der Dateien wird als Nummer vermerkt (10001, der Benutzer des Backends), nicht als Name.
    # (Lässt sich das Image nicht ermitteln, scheitert der Aufruf danach und wird dort gemeldet.)
    image=$(docker inspect --format '{{.Config.Image}}' "$(compose ps -q db </dev/null)") || true
    # Die Anwendung läuft währenddessen weiter. Löscht jemand genau jetzt ein Bild, ist die Datei weg, bevor tar sie
    # liest. Das soll den Deploy nicht aufhalten: tar überspringt sie (--ignore-failed-read) und endet dann mit 1
    # ("etwas hat sich beim Lesen geändert"). Erst ab 2 ist die Sicherung wirklich gescheitert.
    local ergebnis=0
    docker run --rm --network none -v "$BILDER_VOLUME:/bilder:ro" --entrypoint tar "$image" \
        -C /bilder --exclude=./tmp --numeric-owner --ignore-failed-read --warning=no-file-changed -cf - . \
        >"$datei.teil" </dev/null || ergebnis=$?
    if ((ergebnis >= 2)); then
        rm -f "$datei.teil"
        log "Sicherung der Bilder FEHLGESCHLAGEN (tar: $ergebnis); es wurde nichts geändert, es läuft weiter $vorher"
        verlauf sicherung-fehlgeschlagen "$tag" "$vorher"
        exit 1
    fi
    mv "$datei.teil" "$datei"
    log "Sicherung der Bilder: $datei ($(du -h "$datei" | cut -f1))"
}

# Statuscode von https://<domain><pfad>, gefragt beim Caddy auf diesem Server (ohne DNS, mit dem echten Zertifikat)
status() {
    curl -sS -o /dev/null -w '%{http_code}' -m 15 --resolve "$domain:443:127.0.0.1" "https://$domain$1" 2>/dev/null \
        || echo 000
}
probe() {
    local code="" _
    # beim ersten Start holt Caddy erst das Zertifikat; deshalb mehrere Versuche
    for _ in $(seq 1 12); do
        code=$(status /api/v1/auth/csrf)
        [[ $code == 204 ]] && break
        sleep 5
    done
    log "Probe: https://$domain/api/v1/auth/csrf -> $code"
    [[ $code == 204 ]] || return 1
    # das Frontend aus dem Image web
    code=$(status /)
    log "Probe: https://$domain/ -> $code"
    [[ $code == 200 ]]
}
# $1 = ja: Image vorher aus der Registry holen
starten() {
    if [[ $1 == ja ]]; then
        compose pull --quiet backend caddy </dev/null || return 1
    fi
    compose up -d --wait --wait-timeout "$WARTEN" </dev/null && probe
}

log "${vorher:-kein Stand} -> $tag"
sichern
tag_setzen "$tag"
if starten "$holen"; then
    verlauf ok "$tag" "$vorher"
    log "$tag läuft und ist gesund"
    # Reste ohne Namen wegräumen; ältere Stände (sha-…) bleiben für einen Rollback liegen (README.md, Aufräumen)
    docker image prune -f >/dev/null
    exit 0
fi

log "$tag ist FEHLGESCHLAGEN"
compose ps </dev/null || true
compose logs --tail 40 backend caddy </dev/null || true
verlauf fehlgeschlagen "$tag" "$vorher"
if [[ -z $zurueck || $zurueck == "$tag" ]]; then
    log "kein anderer Stand, auf den es zurückgehen könnte; Fehler beheben und neu ausliefern"
    exit 1
fi
log "Rollback auf $zurueck"
tag_setzen "$zurueck"
if starten nein; then
    verlauf rollback "$zurueck" "$tag"
    log "Rollback auf $zurueck fertig; es läuft der alte Stand"
    log "Hinweis: Eine Migration der Datenbank aus $tag bleibt bestehen. Läuft der alte Stand damit nicht, die"
    log "Sicherung von vor dem Deploy einspielen (README.md, Abschnitt Wiederherstellen)."
else
    verlauf rollback-fehlgeschlagen "$zurueck" "$tag"
    log "ROLLBACK FEHLGESCHLAGEN: Zustand prüfen mit 'docker compose ps' (README.md, Abschnitt Wiederherstellen)"
fi
exit 1
