# Protokoll QZ-06: Wiederherstellung aus der Sicherung

*KI-Hinweis: Erstellt durch Backend mit Unterstützung von Claude Code (Anthropic).*

Zielwert (QZ-06): tägliches Backup, einmal wiederhergestellt. Geprüft wird, ob sich die Sicherung, die `deploy.sh` vor
jedem Deploy anlegt, vollständig einspielen lässt.

## Vorgehen

Die Sicherung wird nicht in die laufende Datenbank eingespielt, sondern in eine eigene, leere Datenbank in einem
kurzlebigen Container ohne Netz. So bleiben die Daten der Testkonten unberührt. Eingespielt wird mit denselben
Befehlen wie im Abschnitt [Wiederherstellen](../../deploy/README.md#wiederherstellen) der Anleitung. Damit beide
Seiten vergleichbar sind, entsteht zuerst eine frische Sicherung im selben Format wie bei einem Deploy.

```sh
cd /opt/geschenke/deploy
image=$(sudo docker inspect --format '{{.Config.Image}}' "$(sudo docker compose ps -q db)")
zeit=$(date +%Y%m%d-%H%M%S)

# 1. Sicherung wie in deploy.sh: Datenbank (pg_dump im eigenen Format) und Bilder-Volume
sudo sh -c "docker compose exec -T db pg_dump -U geschenke -Fc geschenke > backups/${zeit}_test-qz06.dump"
sudo sh -c "docker run --rm --network none -v geschenke_geschenke-bilder:/bilder:ro --entrypoint tar $image \
  -C /bilder -cf - . > backups/${zeit}_test-qz06.bilder.tar"

# 2. Leere Datenbank ohne Netz starten und warten, bis sie bereit ist
sudo docker run -d --name qz06 --network none -e POSTGRES_USER=geschenke -e POSTGRES_DB=geschenke \
  -e POSTGRES_HOST_AUTH_METHOD=trust "$image"
until sudo docker exec qz06 pg_isready -U geschenke -d geschenke; do sleep 1; done

# 3. Einspielen wie in der Anleitung
sudo sh -c "docker exec -i qz06 pg_restore -U geschenke -d geschenke < backups/${zeit}_test-qz06.dump"

# 4. Vergleich: Zeilen je Tabelle in der laufenden und in der eingespielten Datenbank
q="select 'account', count(*) from account union all select 'person', count(*) from person
   union all select 'occasion', count(*) from occasion union all select 'gift', count(*) from gift
   union all select 'task', count(*) from task union all select 'notification', count(*) from notification
   union all select 'share', count(*) from share union all select 'share_item', count(*) from share_item
   union all select 'flyway', max(installed_rank) from flyway_schema_history"
sudo docker compose exec -T db psql -U geschenke -d geschenke -At -c "$q"
sudo docker exec qz06 psql -U geschenke -d geschenke -At -c "$q"

# 5. Bilder: Zahl der Dateien im Volume und in der Sicherung, Sicherung in ein leeres Verzeichnis entpacken
sudo docker run --rm --network none -v geschenke_geschenke-bilder:/bilder:ro --entrypoint sh "$image" \
  -c 'find /bilder -name "*.webp" | wc -l'
sudo tar -tf "backups/${zeit}_test-qz06.bilder.tar" | grep -c '\.webp$'

# 6. Aufräumen: Container und Testsicherung entfernen
sudo docker rm -f qz06
sudo rm "backups/${zeit}_test-qz06.dump" "backups/${zeit}_test-qz06.bilder.tar"
```

Zusätzlich in der Konsole des Anbieters: Sicherung des ganzen Servers aktiv, Datum der jüngsten Sicherung.

## Ergebnis

Durchgeführt am: {offen} von: Rolle Backend, Stand am Server: {offen}

| Prüfpunkt | Laufende Datenbank | Eingespielte Sicherung | gleich |
| --- | --- | --- | --- |
| `account` | | | |
| `person` | | | |
| `occasion` | | | |
| `gift` | | | |
| `task` | | | |
| `notification` | | | |
| `share` | | | |
| `share_item` | | | |
| Migrationen (Flyway) | | | |
| Bilddateien | | | |
| `pg_restore` ohne Fehler | – | | |
| Sicherung des Anbieters aktiv, jüngste vom | | – | |

Bewertung: {offen}
