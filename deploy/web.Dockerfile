# KI-Hinweis: Erstellt durch Backend mit Unterstützung von Claude Code (Anthropic)
#
# Image "web" für den Dienst caddy am Server: Caddy samt Caddyfile und dem gebauten Vue-Frontend. Die erste Stufe
# baut das Frontend (npm ci, npm run build), die zweite enthält nur Caddy und die fertigen Dateien aus dist/.
# Gebaut wird mit dem Wurzelordner des Repositorys als Kontext:
#   docker build -f deploy/web.Dockerfile -t geschenke-web .
# Was in den Kontext kommt, regelt web.Dockerfile.dockerignore daneben (nur frontend/ und das Caddyfile).
# Die Basis-Images sind über ihren Prüfwert auf einen festen Stand festgelegt. Neue Stände schlägt Dependabot vor.

# ---- Stufe 1: Frontend bauen
FROM node:26-alpine@sha256:6bd9ab43c0ec0190ca7b2d193906cb8b7edf6e7f4afa43ddeccd6452710bffb5 AS build
WORKDIR /src
# Zuerst nur, was die Abhängigkeiten bestimmt: Solange sich package-lock.json nicht ändert, nimmt Docker die Pakete
# beim nächsten Bauen aus dem Zwischenspeicher.
COPY frontend/package.json frontend/package-lock.json ./
RUN npm ci --no-audit --no-fund
COPY frontend/ ./
RUN npm run build

# ---- Stufe 2: ausliefern
# derselbe Stand von Caddy wie bisher in compose.yaml
FROM caddy:2.11.9-alpine@sha256:003a97808e781aa9f7e75cc2f43d34d461099031faf5e20faefb9f61126836f0
COPY deploy/Caddyfile /etc/caddy/Caddyfile
COPY --from=build /src/dist/ /srv/app/
