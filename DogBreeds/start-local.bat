@echo off
setlocal EnableDelayedExpansion

cd /d "%~dp0" || exit /b 1

where java >nul 2>&1
if errorlevel 1 (
    echo Java wurde nicht gefunden. Bitte JDK 21 installieren und das Terminal neu starten.
    exit /b 1
)
where javac >nul 2>&1
if errorlevel 1 (
    echo javac wurde nicht gefunden. Bitte JDK 21 installieren und das Terminal neu starten.
    exit /b 1
)

if not defined DOGBREEDS_DATA_DIR set "DOGBREEDS_DATA_DIR=%CD%"
if not defined DOGBREEDS_PORT set "DOGBREEDS_PORT=8080"
if not defined DOGBREEDS_REST_PORT set "DOGBREEDS_REST_PORT=8081"

if not exist "target\classes" mkdir "target\classes" || exit /b 1
set "SOURCE_LIST=target\sources-main.txt"
> "%SOURCE_LIST%" (
    for /R src\main\java %%F in (*.java) do (
        set "source=%%F"
        echo "!source:\=/!"
    )
)

javac -encoding UTF-8 -d "target\classes" @"%SOURCE_LIST%"
if errorlevel 1 exit /b 1

echo Starte DogBreeds auf Socket-Port %DOGBREEDS_PORT% und REST-Port %DOGBREEDS_REST_PORT% mit Daten in "%DOGBREEDS_DATA_DIR%".
echo Zum Beenden Strg+C druecken.
java -cp "target\classes" de.tierschutzvereinpangea.dogbreeds.DogBreedsControler --data-dir "%DOGBREEDS_DATA_DIR%" --port %DOGBREEDS_PORT% --rest-port %DOGBREEDS_REST_PORT%
exit /b %errorlevel%
