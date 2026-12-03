# DogBreeds

Java-21-Anwendung für den Tsinghua-Hundebilderbestand. Beim Start wird das
konfigurierte Datenverzeichnis vorbereitet und anschließend ein TCP-Server
gestartet.

Das Java-Paket heißt `de.tierschutzvereinpangea.dogbreeds`.

## Docker

Docker Desktop bzw. Docker Engine mit Compose muss installiert und gestartet
sein. Das Projekt verwendet Linux-Container. Der erste Start benötigt Internet
und genügend freien Speicherplatz für das rund 2,66 GB große ZIP-Archiv sowie
die entpackten Bilder und Vorschaubilder.

Die Startskripte wechseln selbst in das Projektverzeichnis, bauen das Image
und starten den Container im Hintergrund:

```powershell
.\start.bat
```

```sh
sh ./start.sh
```

Alternativ direkt mit Compose:

```powershell
docker compose up --build -d
```

Nach dem ersten Start lädt und verarbeitet die Anwendung zunächst die Bilder.
Der Socket-Server ist erst nach Abschluss dieser Arbeit erreichbar. Fortschritt
und Status können mit folgenden Befehlen angesehen werden:

```text
docker compose logs -f dogbreeds
docker compose ps
```

Die Anwendung schreibt Zeitstempel und Log-Stufen nach stderr; Docker nimmt
diese Meldungen in die Containerlogs auf. Standardmäßig erscheinen Meldungen
der Stufe `INFO` und schwerere Meldungen. Für detaillierte Socket-Meldungen kann
vor dem Start `DOGBREEDS_LOG_LEVEL=FINE` gesetzt werden. Weitere Werte sind
`WARNING` und `SEVERE`:

```powershell
$env:DOGBREEDS_LOG_LEVEL = 'FINE'
.\start.bat
```

```sh
DOGBREEDS_LOG_LEVEL=FINE sh ./start.sh
```

Compose begrenzt die Containerlogs mit dem Docker-Treiber `json-file` auf drei
Dateien zu je höchstens 10 MB. Ältere Logdateien werden automatisch rotiert und
entfernt. Diese Logs liegen außerhalb des Daten-Volumes; Bilder, Thumbnails und
der Rassenindex werden dadurch nicht gelöscht. Die Einstellungen gelten für
den mit Compose erstellten Container. Ein bereits laufender Container wird mit
dem Startskript anhand der geänderten Compose-Konfiguration neu erstellt.

Der Server verwendet standardmäßig TCP-Port `8080` auf dem Host. Für einen
anderen Host-Port vor dem Start `DOGBREEDS_PORT` setzen:

```powershell
$env:DOGBREEDS_PORT = '8090'
.\start.bat
```

```sh
DOGBREEDS_PORT=8090 sh ./start.sh
```

Das benannte Volume `dogbreeds-data` ist im Container unter `/data` eingebunden.
Das ZIP-Archiv wird dort temporär gespeichert und entpackt; auch die
Thumbnails und `TsinghuaDogs.Dataset` liegen dort. Das Image enthält keine
Bilddaten. Das Volume bleibt bei `docker compose down` und einem erneuten
`docker compose up` erhalten. `docker compose down -v` löscht es dagegen.

```text
docker compose down                     Container stoppen und entfernen
docker compose up -d                    Container mit vorhandenem Image neu starten
docker volume inspect dogbreeds-data    Volume anzeigen
```

Die Socket-Antworten enthalten Containerpfade wie `/data/images/...`. Andere
Container können diese Dateien über dasselbe Volume verwenden. Ein Programm
direkt auf dem Host kann die Pfade nicht unverändert öffnen.

Zum Abfragen des Servers kann unter Linux/macOS `nc` verwendet werden:

```sh
printf 'LIST\nQUIT\n' | nc localhost 8080
```

Unter Windows funktioniert eine Abfrage auch direkt mit PowerShell:

```powershell
$client = [Net.Sockets.TcpClient]::new('localhost', 8080)
$stream = $client.GetStream()
$utf8 = [Text.UTF8Encoding]::new($false)
$writer = [IO.StreamWriter]::new($stream, $utf8)
$reader = [IO.StreamReader]::new($stream, $utf8)
$writer.AutoFlush = $true
$writer.WriteLine('LIST')
$reader.ReadLine()
$client.Dispose()
```

Bei geändertem Host-Port in diesen Beispielen ebenfalls `8080` ersetzen. Die
weiteren Befehle stehen im Abschnitt [Socket-Protokoll](#socket-protokoll).

Ohne Compose kann das Image mit einem benannten Volume gestartet werden:

```powershell
docker build -t dogbreeds:local .
docker run -d --name dogbreeds -p 8080:8080 -v dogbreeds-data:/data --log-driver json-file --log-opt max-size=10m --log-opt max-file=3 dogbreeds:local
```

## Lokaler Start ohne Docker

```powershell
mvn compile
java -cp target/classes de.tierschutzvereinpangea.dogbreeds.DogBreedsControler --data-dir C:\Daten\DogBreeds --port 8080
```

Ohne Parameter gelten das aktuelle Arbeitsverzeichnis und Port `8080`. Java 21
ist erforderlich. Wenn Maven nicht installiert ist, kann der Quellcode auch mit
`javac -encoding UTF-8 -d target/classes (rg --files src/main/java -g '*.java')`
kompiliert werden.

Beim ersten Start wird unterhalb von `--data-dir` Folgendes angelegt:

```text
images/
  low-resolution/     Originalbilder, bei Bedarf aus dem ZIP-Archiv entpackt
  thumbnails/         JPEG-Vorschaubilder, maximal 160 × 160 Pixel
TsinghuaDogs.Dataset  serialisierter Rassenindex
```

Der Download umfasst ungefähr 2,66 GB. Ein bereits vorhandenes Verzeichnis
`images/low-resolution` wird verwendet. Die Vorschaubilder werden erzeugt, wenn
`images/thumbnails` fehlt. Unterstützt werden JPG, JPEG, PNG, GIF und BMP.
Die Struktur unterhalb eines Rassenverzeichnisses bleibt erhalten; dem
Original-Dateinamen wird für das Vorschaubild `.jpg` angehängt. Der Rassenname
ist der Teil des Verzeichnisnamens nach dem letzten `-`.

Existiert `TsinghuaDogs.Dataset`, wird der gespeicherte Index geladen. Nach
Änderungen an den Bildern oder Vorschaubildern muss diese Datei gelöscht werden,
damit der Index beim nächsten Start neu erstellt wird. Die gelieferten Pfade
sind absolute lokale Dateipfade des Server-Rechners.
Ein unlesbarer Cache oder ein Cache mit alten Java-Paketnamen wird automatisch
aus den vorhandenen Bildern neu erstellt.

## Socket-Protokoll

TCP, UTF-8, ein Befehl pro Zeile. Jede Antwort ist eine JSON-Zeile. Pro
Verbindung können mehrere Befehle gesendet werden.

| Befehl | Ergebnis |
| --- | --- |
| `LIST` | Alle Rassennamen alphabetisch in `breeds` |
| `SEARCH beagle` | Rassennamen mit diesem Teilstring, ohne Beachtung der Großschreibung |
| `PRIMARY beagle` | Zufälliger Originalbildpfad in `path` |
| `THUMBNAILS beagle` | Alphabetisch sortierte Vorschaubildpfade in `paths` |
| `QUIT` | Verbindung schließen |

Beispiele für eine lokale Ausführung ohne Docker:

```text
> LIST
< {"ok":true,"breeds":["beagle","bulldog"]}
> PRIMARY beagle
< {"ok":true,"path":"C:\\Daten\\DogBreeds\\images\\low-resolution\\n001-beagle\\bild.jpg"}
> PRIMARY unbekannt
< {"ok":false,"error":"Rasse nicht gefunden: unbekannt"}
```

## Integrationstest ohne Download

```powershell
$sourceFiles = rg --files src/main/java src/test/java -g '*.java'
javac -encoding UTF-8 -d target/test-classes $sourceFiles
java -cp target/test-classes de.tierschutzvereinpangea.dogbreeds.DogBreedsIntegrationTest
```
