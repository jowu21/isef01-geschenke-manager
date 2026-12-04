# KI-Hinweis: Erstellt durch Backend mit Unterstützung von Claude Code (Anthropic)
#
# Image "web" für den Dienst caddy am Server: Caddy samt Caddyfile und dem gebauten Vue-Frontend. Die erste Stufe
# baut das Frontend (npm ci, npm run build), die zweite baut Caddy selbst (Begründung dort), die dritte enthält nur
# Caddy und die fertigen Dateien aus dist/, die Alpine-Pakete aktualisiert.
# Gebaut wird mit dem Wurzelordner des Repositorys als Kontext:
#   docker build -f deploy/web.Dockerfile -t geschenke-web .
# Was in den Kontext kommt, regelt web.Dockerfile.dockerignore daneben (nur frontend/ und das Caddyfile).
# Die Basis-Images sind über ihren Prüfwert auf einen festen Stand festgelegt. Neue Stände schlägt Dependabot vor.

# ---- Stufe 1: Frontend bauen
FROM node:24-alpine@sha256:116b800c3754b440ee0aa3ed2f20f5bf3d99a554bfd9adeea09ea8017f6e85f5 AS build
WORKDIR /src
# Zuerst nur, was die Abhängigkeiten bestimmt: Solange sich package-lock.json nicht ändert, nimmt Docker die Pakete
# beim nächsten Bauen aus dem Zwischenspeicher.
COPY frontend/package.json frontend/package-lock.json ./
RUN npm ci --no-audit --no-fund
COPY frontend/ ./
RUN npm run build

# ---- Stufe 2: Caddy selbst bauen
# Das Programm caddy im offiziellen Image 2.11.9 enthält golang.org/x/net v0.60.0 mit der Lücke CVE-2026-78661 (HIGH,
# behoben in v0.62.0). Trivy hält deshalb die Auslieferung an. Ein offizielles Image mit dem Fix gibt es noch nicht.
# Darum baut xcaddy hier dieselbe Version 2.11.9 aus den Quellen, mit golang.org/x/net in der korrigierten Fassung,
# ohne zusätzliche Module. Sobald ein Release von Caddy den Fix enthält: diese Stufe und das COPY unten streichen und
# nur noch das offizielle Image nehmen.
FROM caddy:2.11.9-builder-alpine@sha256:86e132d1d6db8850352b2dbc15f82a4cb25363ac305ee41e11405873e5931f37 AS caddy
RUN CGO_ENABLED=0 xcaddy build v2.11.9 --output /usr/bin/caddy \
    --replace golang.org/x/net=golang.org/x/net@v0.62.0

# ---- Stufe 3: ausliefern
# das offizielle Image als Grundlage (Benutzer, Ordner, Einstellungen), nur das Programm caddy aus Stufe 2
FROM caddy:2.11.9-alpine@sha256:003a97808e781aa9f7e75cc2f43d34d461099031faf5e20faefb9f61126836f0
# Alpine-Pakete des Basis-Images auf den neuesten Stand bringen. Trivy findet sonst Lücken (z. B. busybox, OpenSSL),
# die Alpine schon behoben hat, bevor das offizielle Image neu gebaut ist. Das Image hängt dadurch zusätzlich vom
# Stand der Alpine-Pakete am Tag des Bauens ab.
RUN apk upgrade --no-cache
COPY --from=caddy /usr/bin/caddy /usr/bin/caddy
COPY deploy/Caddyfile /etc/caddy/Caddyfile
COPY --from=build /src/dist/ /srv/app/
