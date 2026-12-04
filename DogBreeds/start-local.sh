#!/usr/bin/env sh
set -eu

cd "$(dirname "$0")"

if ! command -v java >/dev/null 2>&1 || ! command -v javac >/dev/null 2>&1; then
    printf '%s\n' 'Java und javac wurden nicht gefunden. Bitte JDK 21 installieren.' >&2
    exit 1
fi

mkdir -p target/classes
find src/main/java -name '*.java' -print0 \
    | xargs -0 javac -encoding UTF-8 -d target/classes

data_dir=${DOGBREEDS_DATA_DIR:-$PWD}
port=${DOGBREEDS_PORT:-8080}
rest_port=${DOGBREEDS_REST_PORT:-8081}
printf 'Starte DogBreeds auf Socket-Port %s und REST-Port %s mit Daten in "%s".\n' "$port" "$rest_port" "$data_dir"
printf '%s\n' 'Zum Beenden Strg+C drücken.'
exec java -cp target/classes de.tierschutzvereinpangea.dogbreeds.DogBreedsControler \
    --data-dir "$data_dir" --port "$port" --rest-port "$rest_port"
