# DogBreeds

Java-21-Anwendung für den Tsinghua-Hundebilderbestand. Beim Start wird das
konfigurierte Datenverzeichnis vorbereitet und anschließend ein TCP-Server
und eine REST-API gestartet.

Die Paketstruktur und der Datenfluss stehen in [ARCHITECTURE.md](ARCHITECTURE.md).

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
Die Schnittstellen sind erst nach Abschluss dieser Arbeit erreichbar. Fortschritt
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

Die REST-API verwendet Host-Port `8081`. Mit `DOGBREEDS_REST_PORT` kann der
Host-Port geändert werden; im Container lauscht sie weiterhin auf `8081`.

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
docker run -d --name dogbreeds -p 8080:8080 -p 8081:8081 -v dogbreeds-data:/data --log-driver json-file --log-opt max-size=10m --log-opt max-file=3 dogbreeds:local
```

## Lokaler Start ohne Docker

JDK 21 mit `java` und `javac` muss installiert sein. Die Skripte wechseln selbst
in das Projektverzeichnis, kompilieren die Quellen und starten den Server im
Vordergrund:

```powershell
.\start-local.bat
```

```sh
sh ./start-local.sh
```

Standardmäßig werden Daten im Projektverzeichnis abgelegt, der Socket-Port
`8080` und der REST-Port `8081` verwendet. Der erste Start kann wegen Download und Thumbnail-Erzeugung länger
dauern. Die Logs erscheinen im Terminal; mit **Strg+C** wird der Server beendet.
Unter Windows eine Nachfrage zum Abbrechen des Batchvorgangs mit `J` bestätigen.
Für ein anderes Datenverzeichnis oder einen anderen Port die Umgebungsvariablen
vor dem Start setzen:

```powershell
$env:DOGBREEDS_DATA_DIR = 'D:\DogBreedsData'
$env:DOGBREEDS_PORT = '8090'
$env:DOGBREEDS_REST_PORT = '8091'
.\start-local.bat
```

```sh
DOGBREEDS_DATA_DIR="$HOME/DogBreedsData" DOGBREEDS_PORT=8090 DOGBREEDS_REST_PORT=8091 sh ./start-local.sh
```

Auch `DOGBREEDS_LOG_LEVEL` gilt beim lokalen Start. Ohne Skript kann die
Anwendung mit Maven und Java gestartet werden:

```powershell
mvn compile
java -cp target/classes de.tierschutzvereinpangea.dogbreeds.DogBreedsControler --data-dir C:\Daten\DogBreeds --port 8080 --rest-port 8081
```

Ohne Parameter gelten das aktuelle Arbeitsverzeichnis sowie Socket-Port `8080`
und REST-Port `8081`.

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
Verbindung können mehrere Befehle gesendet werden. Für jede angenommene
Verbindung startet der Server einen eigenen virtuellen Thread; mehrere Clients
können daher gleichzeitig Anfragen stellen.

| Befehl | Ergebnis |
| --- | --- |
| `LIST` | Alle Rassennamen alphabetisch in `breeds` |
| `SEARCH beagle` | Rassennamen mit diesem Teilstring, ohne Beachtung der Großschreibung |
| `PRIMARY beagle` | Zufälliger Originalbildpfad in `path` |
| `THUMBNAILS beagle` | Alphabetisch sortierte Vorschaubildpfade in `paths` |
| `THUMBNAIL_IMAGE 0 beagle` | Vorschaubild mit Index 0 aus `THUMBNAILS` als Base64 in `data` |
| `PRIMARY_IMAGE beagle` | Zufälliges Originalbild als Base64 in `data` |
| `QUIT` | Verbindung schließen |

Die beiden Bildbefehle liefern zusätzlich `path` und `mediaType` (z. B.
`image/jpeg`). Die Nummerierung der Vorschaubilder beginnt bei 0. Es können
nur Bilder aus dem geladenen Rassenindex abgerufen werden; Bilder über 20 MiB
werden mit einer JSON-Fehlerantwort abgewiesen. Damit können Clients Bilder
auch dann anzeigen, wenn die zurückgegebenen Dateipfade nur im Container
existieren. Das separate JavaFX-Projekt `../DogBreedsFX` nutzt diese Befehle.

### ObjectStream-Modus auf demselben Socket-Port

Auf einer neuen Verbindung zuerst die ASCII-Zeile `OBJECT\n` senden. Danach
erstellen beide Seiten jeweils einen `ObjectOutputStream`, flushen dessen Header
und erstellen dann den `ObjectInputStream`. Auf jede serialisierte
`DogBreedsRequest` folgt genau eine `DogBreedsResponse`. Die DTOs liegen im
Paket `de.tierschutzvereinpangea.dogbreeds.protocol` und müssen dem Java-Client
auf dem Klassenpfad zur Verfügung stehen. Dieser Modus ist für vertrauenswürdige
Java-Clients gedacht.

| DTO-Anfrage | DTO-Antwort |
| --- | --- |
| `list()` | `breeds` enthält alle Rassen |
| `search("beagle")` | `breeds` enthält Treffer |
| `primary("beagle")` | `image` enthält Pfad, Medientyp und Originalbildbytes |
| `thumbnails("beagle")` | `paths` enthält sortierte Vorschaubildpfade |
| `thumbnail("beagle", 0)` | `image` enthält Pfad, Medientyp und Thumbnailbytes |
| `quit()` | `ok=true`; Verbindung wird geschlossen |

Bei Fehlern ist `ok=false` und `error` enthält die Ursache. Einzelne Bilder
über 20 MiB werden abgewiesen. Der ObjectStream-Modus ist eine Ergänzung;
das JSON-Zeilenprotokoll bleibt unverändert nutzbar.

Beispiel für einen Java-Client mit den DTO-Klassen des Backend-Projekts:

```java
try (var socket = new java.net.Socket("localhost", 8080)) {
    var raw = socket.getOutputStream();
    raw.write("OBJECT\n".getBytes(java.nio.charset.StandardCharsets.UTF_8));
    raw.flush();
    try (var objectsOut = new java.io.ObjectOutputStream(raw)) {
        objectsOut.flush();
        try (var objectsIn = new java.io.ObjectInputStream(socket.getInputStream())) {
            objectsOut.writeObject(DogBreedsRequest.thumbnail("beagle", 0));
            objectsOut.flush();
            DogBreedsResponse response = (DogBreedsResponse) objectsIn.readObject();
            if (!response.ok()) throw new java.io.IOException(response.error());
            byte[] jpeg = response.image().bytes();
        }
    }
}
```

Im Beispiel sind `DogBreedsRequest` und `DogBreedsResponse` aus dem Paket
`de.tierschutzvereinpangea.dogbreeds.protocol` zu importieren. Der
Integrationstest zeigt auch mehrere DTO-Anfragen auf einer Verbindung.

Beispiele für eine lokale Ausführung ohne Docker:

```text
> LIST
< {"ok":true,"breeds":["beagle","bulldog"]}
> PRIMARY beagle
< {"ok":true,"path":"C:\\Daten\\DogBreeds\\images\\low-resolution\\n001-beagle\\bild.jpg"}
> PRIMARY unbekannt
< {"ok":false,"error":"Rasse nicht gefunden: unbekannt"}
```

## REST-API

Die REST-API liegt im eigenen Paket `de.tierschutzvereinpangea.dogbreeds.rest`
und verwendet den HTTP-Server aus JDK 21. Alle Endpunkte akzeptieren `GET`.
Metadaten und Fehler kommen als UTF-8-JSON; Bild-Endpunkte liefern die
Bildbytes mit passendem `image/*`-Medientyp.

| Endpunkt | Antwort |
| --- | --- |
| `/api/breeds` | Alle Rassen in `breeds` |
| `/api/breeds?q=bea` | Rassen, die den Suchbegriff enthalten |
| `/api/breeds/beagle` | Name und Anzahl der Original- und Vorschaubilder |
| `/api/breeds/beagle/primary` | Zufälliger Originalbildpfad in `path` |
| `/api/breeds/beagle/primary/image` | Zufälliges Originalbild als Bilddatei |
| `/api/breeds/beagle/thumbnails` | Sortierte Vorschaubildpfade in `paths` |
| `/api/breeds/beagle/thumbnails/0/image` | Vorschaubild mit Index 0 als JPEG |

Rassennamen im URL-Pfad müssen bei Bedarf URL-kodiert werden. `primary` und
`primary/image` wählen jeweils unabhängig ein zufälliges Bild. Fehler liefern
JSON mit `ok=false` und einen passenden HTTP-Status (`400`, `404`, `405`,
`413` oder `500`). Die Bildgröße ist auf 20 MiB begrenzt.

```powershell
Invoke-RestMethod http://localhost:8081/api/breeds
Invoke-RestMethod 'http://localhost:8081/api/breeds?q=bea'
Invoke-WebRequest http://localhost:8081/api/breeds/beagle/thumbnails/0/image -OutFile beagle.jpg
```

## Integrationstest ohne Download

```powershell
$sourceFiles = rg --files src/main/java src/test/java -g '*.java'
javac -encoding UTF-8 -d target/test-classes $sourceFiles
java -cp target/test-classes de.tierschutzvereinpangea.dogbreeds.DogBreedsIntegrationTest
```
