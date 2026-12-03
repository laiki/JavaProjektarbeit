@echo off
setlocal

cd /d "%~dp0" || exit /b 1

where docker >nul 2>&1
if errorlevel 1 (
    echo Docker wurde nicht gefunden. Bitte Docker Desktop installieren und das Terminal neu starten.
    exit /b 1
)

call docker compose version >nul 2>&1
if errorlevel 1 (
    echo Docker Compose ist nicht verfuegbar. Bitte Docker Desktop starten.
    exit /b 1
)

call docker compose up --build -d
if errorlevel 1 exit /b 1

echo DogBreeds-Container gestartet.
echo Der Server ist nach Download und Datenaufbereitung erreichbar.
echo Status: docker compose ps
echo Logs:   docker compose logs -f dogbreeds
