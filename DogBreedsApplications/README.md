# DogBreedsApplications

Diese Java-Projektarbeit stellt Bilder verschiedener Hunderassen über einen Socket-Server bereit. Ein Konsolenclient und eine separate JavaFX-Anwendung können Rassen abrufen und Bilder einer ausgewählten Rasse anzeigen. Langfristig soll ein Bilddienst dieser Art die Rassenerkennung in [UnShelterd](https://unsheltered.tierschutzvereinpangea.de/) ergänzen. Die Socket-Kommunikation ist Teil der Projektarbeit; eine REST-API ist derzeit nicht implementiert.

Die Entwicklungsschritte sind im [Implementierungsplan](Implementierungsplan.md) festgehalten.

## Voraussetzungen

- JDK 21 mit `java` und `javac` im `PATH`.
- Maven zum Bauen des Backend-JARs und der JavaFX-Anwendung sowie eine Internetverbindung zum erstmaligen Laden der Abhängigkeiten. Die JavaFX-Anwendung verwendet JavaFX Controls 21.0.12 und das JavaFX-Maven-Plugin 0.0.8.
- Einen lokalen Bilddatensatz mit den unten beschriebenen Verzeichnissen und bereits erzeugten Thumbnails. Die Bilddateien sind nicht im Repository enthalten.
- Server und Clients verbinden sich in der aktuellen Konfiguration über `localhost:12345`. Im voreingestellten Pfadmodus der GUI müssen Server und GUI außerdem auf dieselben Bilddateien zugreifen können.

## Projektstruktur

```text
Projektarbeit/
├── DogBreedsApplications/
│   ├── src/de/tierschutzvereinpangea/dogvision/
│   │   ├── middletier/    # Service-Schicht
│   │   └── main/          # Konsolenanwendung und Socket-Server/-Client
│   ├── persistence/       # beim ersten Start erzeugter Index (ignoriert)
│   ├── out/               # kompilierte Klassen (ignoriert)
│   └── README.md
├── DogBreedBackend/
│   ├── pom.xml            # Maven-Artefakt DogBreedBackend
│   └── src/main/java/     # DAO, DTO, Exception und Implementierungen
└── DogBreedGUI/
    ├── pom.xml            # Maven-Konfiguration für JavaFX
    └── src/main/java/de/tierschutzvereinpangea/dogvision/gui/
```

Das Backend wird mit Maven als JAR gebaut. Server und Konsolenprogramme werden mit diesem JAR im Klassenpfad direkt mit `javac` kompiliert. Die JavaFX-Anwendung ist ein eigenes Maven-Projekt.
Falls `mvn` im Terminal nicht verfügbar ist, kann das Backend-JAR in IntelliJ über **Maven → Lifecycle → package** gebaut werden.

## Bilddaten vorbereiten

Der Pfad, den der Server beim Start erhält, muss auf das **Wurzelverzeichnis des Datensatzes** zeigen. Darunter erwartet die Datei-DAO-Implementierung die Verzeichnisse `low-resolution` und `thumbnails`:

```text
<datensatz>/
├── low-resolution/
│   └── 206-n000051-Saluki/
│       └── n114866.jpg
└── thumbnails/
    └── 206-n000051-Saluki/
        └── n114866_thumb.jpg
```

Die Thumbnails wurden mit der Stapelverarbeitung von XnView erstellt. Dazu die Bilder aus `low-resolution/` als Eingabe wählen und unter **Verarbeitungen** die Aktion **Größe ändern** aktivieren. Verwendet wurden diese Einstellungen:

- **Voreinstellungen:** Benutzerdefiniert; **Modus:** Anpassen.
- **Zielgröße:** Breite 160 Pixel, Höhe 120 Pixel; **Seitenverhältnis beibehalten** und **Ausrichtung berücksichtigen (Breite/Höhe tauschen)** aktiviert.
- **Größe ändern:** Immer; **Neuberechnen:** Lanczos; **Gammakorrektur verwenden** deaktiviert.

![XnView-Einstellungen für die Skalierung auf 160 × 120 Pixel](doc/pictures/XnView-Skalierung-160x120.png)

Die Ausgabe unter `thumbnails/` muss die Rassenordner aus `low-resolution/` übernehmen und `_thumb` im Dateinamen enthalten. Der Code erkennt Bilddateien mit den Endungen `.jpg`, `.jpeg`, `.png`, `.gif` und `.webp`; eine Datei gilt als Thumbnail, wenn ihr Name `_thumb` enthält. Der Rassenname wird aus dem letzten, durch `-` abgetrennten Teil des Ordnernamens gebildet. Bei einer anderen Benennung muss die Einleselogik angepasst werden.

Beim ersten Start durchsucht der Server beide Verzeichnisse und schreibt den serialisierten Pfadindex nach `persistence/DogBreeds.data`, **relativ zum aktuellen Arbeitsverzeichnis**. Bei späteren Starts wird diese Datei geladen. Deshalb den Server für die folgenden Befehle aus `DogBreedsApplications` starten und den Datensatzpfad als absoluten Pfad angeben. Nach einer Änderung oder einem Umzug des Bildbestands `persistence/DogBreeds.data` löschen, damit der Index beim nächsten Start neu aufgebaut wird.

Die Bilder stammen aus dem [Tsinghua Dogs Dataset](https://cg.cs.tsinghua.edu.cn/ThuDogs/) der Tsinghua University. Als Beispiel für ein damit trainiertes Erkennungsmodell nennt die Modellkarte von [Dog-O-Matic](https://huggingface.co/10cdizzle/dog-o-matic) diesen Datensatz. Die Bilder sind externe Daten und keine selbst erstellten Projektinhalte. Die [Veröffentlichung zum Datensatz](https://cg.cs.tsinghua.edu.cn/people/~mtj/publications/THUDogs-CVM2020.pdf) beschreibt ihn als für akademische Zwecke verfügbar. Die offizielle Downloadseite nennt keine ausdrückliche Lizenz für eine Weitergabe oder öffentliche Bereitstellung der Bilddateien. Mehrere Anfragen zur Weitergabe blieben bislang unbeantwortet; eine ausdrückliche Freigabe liegt nicht vor. Die Rechte müssen vor einer Veröffentlichung von Originalbildern oder Thumbnails geklärt werden. Bilddateien und Index gehören nicht in das Quellcode-Repository.

## Starten (PowerShell)

Die Befehle beginnen im Verzeichnis `Projektarbeit`. In einem ersten Terminal zunächst das Backend-JAR bauen, dann den Server damit kompilieren und starten:

```powershell
mvn -f .\DogBreedBackend\pom.xml package
cd .\DogBreedsApplications
$backendJar = (Resolve-Path ..\DogBreedBackend\target\DogBreedBackend-1.0-SNAPSHOT.jar).Path
$sources = (Get-ChildItem .\src -Recurse -Filter *.java).FullName
New-Item -ItemType Directory -Force .\out | Out-Null
javac --release 21 -cp $backendJar -d .\out $sources
java -cp ".\out;$backendJar" de.tierschutzvereinpangea.dogvision.main.network.DogBreedAppSocketServerMultithreadedMain "C:\Pfad\zum\Datensatz"
```

`C:\Pfad\zum\Datensatz` durch den absoluten Pfad zum Datensatz-Wurzelverzeichnis ersetzen. Der Server lauscht auf Port `12345` und bleibt bis zum Beenden mit `Strg+C` aktiv. Pro Clientverbindung startet er einen eigenen Thread.

In einem zweiten Terminal die JavaFX-Anwendung starten:

```powershell
cd .\DogBreedGUI
mvn javafx:run
```

Im Fenster auf **connect** klicken, dann eine Rasse in der Auswahlliste wählen. Das Hauptbild wird zufällig ausgewählt; die Thumbnails erscheinen in der Galerie. Mit **Previous** und **Next** lassen sich Seiten mit jeweils bis zu zehn Thumbnails wechseln. Der untere Bereich zeigt gesendete Kommandos und Antworten.

Alternativ kann der Konsolenclient in einem zweiten Terminal gestartet werden. Dazu die oben gezeigten `javac`-Befehle einmal ausführen und anschließend:

```powershell
cd .\DogBreedsApplications
$backendJar = (Resolve-Path ..\DogBreedBackend\target\DogBreedBackend-1.0-SNAPSHOT.jar).Path
java -cp ".\out;$backendJar" de.tierschutzvereinpangea.dogvision.main.network.DogBreedAppSocketCliClient
```

Mit `help` werden die verfügbaren Kommandos angezeigt, mit `list breeds` die Rassen. Beispielsweise liefert `primary Saluki` eine zufällige Bildreferenz und `thumbs Saluki` die Thumbnail-Pfade. `exit` beendet die jeweilige Clientverbindung. Für einen Betrieb ohne Socket-Server kann stattdessen `de.tierschutzvereinpangea.dogvision.main.DogBreedAppCliMain` mit dem Datensatzpfad als Argument gestartet werden.

```powershell
cd .\DogBreedsApplications
$backendJar = (Resolve-Path ..\DogBreedBackend\target\DogBreedBackend-1.0-SNAPSHOT.jar).Path
java -cp ".\out;$backendJar" de.tierschutzvereinpangea.dogvision.main.DogBreedAppCliMain "C:\Pfad\zum\Datensatz"
```

## Technischer Aufbau und Bildübertragung

```mermaid
flowchart TB
    subgraph Client["JavaFX-Client"]
        GUI["Oberfläche und Controller"]
        SocketClient["DogBreedClientSocketThread"]
        GUI --> SocketClient
    end

    subgraph Server["Socket-Server"]
        Listener["ServerSocket: Port 12345"]
        Handler["SocketClientHandler: ein Thread pro Verbindung"]
        Commands["DogBreedAppBase: Kommandos"]
        Service["DogBreedService: Geschäftslogik"]
        DAO["DogBreedDao / DogBreedImplFile"]
        Listener --> Handler --> Commands --> Service --> DAO
    end

    Index[("persistence/DogBreeds.data")]
    Images[("low-resolution / thumbnails")]

    SocketClient <-->|"UTF-8-Text über TCP"| Handler
    DAO <-->|"Index laden oder erzeugen"| Index
    DAO <-->|"Pfade erfassen; Bilddateien bei Bedarf lesen"| Images
    Images -.->|"Pfadmodus: direkter Dateizugriff"| GUI
```

- **Persistenz und DAO:** `DogBreedImplFile` implementiert `DogBreedDao`. Beim ersten Start erfasst es die Bildpfade und schreibt den Index in `DogBreeds.data`; bei späteren Starts lädt es ihn. Die Bilddateien selbst bleiben im Datensatz und werden bei Bedarf gelesen.
- **Geschäftslogik:** `DogBreedService` stellt Rassenliste, Bildpfade, ein zufällig ausgewähltes Hauptbild und Bilddaten über das DAO bereit.
- **Socket-Server:** Der Server nimmt Verbindungen auf Port `12345` an und startet für jede Verbindung einen `SocketClientHandler`. `DogBreedAppBase` wertet die Textkommandos aus. Über TCP werden UTF-8-Textzeilen ausgetauscht; `U+001E` markiert das Ende einer Serverantwort.
- **JavaFX-Client:** Die Oberfläche sendet Kommandos über `DogBreedClientSocketThread` und zeigt die Antworten an. Die gestrichelte Verbindung im Schaubild gilt nur für den voreingestellten Pfadmodus.

Die serialisierten `DogBreed`-Objekte dienen dem lokalen Index, nicht als Netzwerkprotokoll.

Die GUI hat in [`DogBreedMainController.java`](../DogBreedGUI/src/main/java/de/tierschutzvereinpangea/dogvision/gui/DogBreedMainController.java) die Konstante `LOAD_IMAGES_BY_PATH`. Bei `true` (Voreinstellung) lädt sie das Hauptbild und die Thumbnails über die vom Server gelieferten Dateipfade; dafür müssen die Dateien auch aus Sicht der GUI unter diesen Pfaden erreichbar sein. Bei `false` fordert sie die Bilddaten mit `image <dateipfad>` beim Server an. Dieser liest die Datei und sendet ihre Rohdaten als Base64-kodierte Textantwort; die GUI dekodiert sie und zeigt das Bild an. Die Umstellung erfordert eine Änderung der Konstante und eine erneute Kompilierung des JavaFX-Projekts. Im aktuellen `true`-Modus fordert die GUI für die erste Thumbnail-Seite zusätzlich Bilddaten über den Socket an.

Eine Sucheingabe für Rassen ist in der aktuellen Oberfläche nicht vorhanden; die Rasse wird über die Auswahlliste gewählt.
