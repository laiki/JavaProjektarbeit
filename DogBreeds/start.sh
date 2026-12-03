#!/usr/bin/env sh
set -eu

cd "$(dirname "$0")"

if ! command -v docker >/dev/null 2>&1; then
    printf '%s\n' 'Docker wurde nicht gefunden. Bitte Docker installieren und das Terminal neu starten.' >&2
    exit 1
fi

if ! docker compose version >/dev/null 2>&1; then
    printf '%s\n' 'Docker Compose ist nicht verfügbar. Bitte Docker starten.' >&2
    exit 1
fi

docker compose up --build -d

printf '%s\n' 'DogBreeds-Container gestartet.'
printf '%s\n' 'Der Server ist nach Download und Datenaufbereitung erreichbar.'
printf '%s\n' 'Status: docker compose ps'
printf '%s\n' 'Logs:   docker compose logs -f dogbreeds'
