#!/usr/bin/env bash
# KI-Hinweis: Erstellt durch Backend mit Unterstützung von Claude Code (Anthropic)
#
# Einziger Befehl, den der Benutzer "deploy" über SSH ausführen darf (ForceCommand in sshd, README.md). Der Workflow
# deploy.yml schickt als SSH-Befehl nur den Tag des Images; dieses Skript reicht genau dieses eine Wort an deploy.sh
# weiter (als root über sudo, eine einzige sudoers-Regel). Alles andere (Shell, Dateien kopieren, Tunnel) geht nicht.
set -euo pipefail

read -r -a woerter <<<"${SSH_ORIGINAL_COMMAND:-}"
if ((${#woerter[@]} != 1)); then
    echo "deploy-ssh: erwartet genau ein Wort, den Tag des Images" >&2
    exit 2
fi
# deploy.sh prüft den Tag selbst (es läuft als root, dieses Skript als deploy)
exec sudo -n /opt/geschenke/deploy/deploy.sh "${woerter[0]}"
