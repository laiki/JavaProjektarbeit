# DogBreeds-Projektarbeit

Die Projektarbeit zeigt Hunderassenbilder in einer JavaFX-Oberfläche. Ein Socket-Server stellt die Rassenliste und Bildinformationen bereit. Die Datenzugriffsschicht kann einen serialisierten Dateiindex oder eine SQLite-Datenbank verwenden.

## Maven-Projekte

| Projekt | Aufgabe |
| --- | --- |
| `DogBreedBackend` | `DogBreedDao`, Datei- und SQLite-Implementierung sowie das Datenobjekt `DogBreed` |
| `DogBreedsApp` | Service, Kommandozeilenanwendung, Test-CLI und Socket-Server/-Client |
| `DogBreedGUI` | JavaFX-Client mit Rassensuche, Hauptbild und Thumbnail-Galerie |

`DogBreedsApp` verwendet die bereits eingebundene `DogBreedBackend`-Library. Die drei Verzeichnisse besitzen jeweils eine eigene `pom.xml`; es gibt keine übergeordnete Maven-POM. Die GUI kommuniziert über TCP und benötigt das Backend nicht als Java-Abhängigkeit.

Vorausgesetzt werden Java 21 und Maven. `DogBreedBackend` verwendet den SQLite-JDBC-Treiber, `DogBreedGUI` JavaFX Controls. Die Versionen stehen in den jeweiligen POMs. In der aktuellen Entwicklungsumgebung ist die Backend-Library für `DogBreedsApp` bereits eingebunden.

## Bilddaten

Die Bilder stammen aus dem [Tsinghua Dogs Dataset](https://cg.cs.tsinghua.edu.cn/ThuDogs/). Die Thumbnails wurden vorab mit XnView erzeugt. Bilddateien und erzeugte Datenbank- bzw. Indexdateien gehören nicht zum Repository.

Die DAOs erwarten unter einem gemeinsamen Datenverzeichnis die Ordner `low-resolution/` und `thumbnails/`. Der aktuelle Bildbestand nutzt darin beispielsweise diese Struktur:

```text
<datenverzeichnis>/
├── low-resolution/
│   └── <rassenordner>/
│       └── <bilddateien>
└── thumbnails/
    └── low-resolution/
        └── <rassenordner>/
            └── <vorschaubilder>
```

Der Rassenname wird aus dem letzten, durch `-` getrennten Teil des Ordnernamens abgeleitet. Die Dateinamen der Vorschaubilder enthalten `_thumb`.

## Architektur und Datenzugriff

```text
DogBreedGUI ── TCP, Port 12345 ── DogBreedsApp
                                      │
                              DogBreedService
                                      │
                                DogBreedDao
                                /          \
                   DogBreedImplFile    DogBreedImplSQLite
```

Die CLI und der Socket-Server verwenden die Kommandos aus `DogBreedAppBase`. Der mehrfädige Server startet für jede Verbindung einen `SocketClientHandler`; die Handler verwenden denselben Service. Anfrage und Antwort bestehen aus UTF-8-Textzeilen. Ein Record-Separator-Zeichen (`U+001E`) markiert das Ende einer Antwort.

Die Factory `DogBreedDaoImplFactory` wählt das DAO anhand der Startargumente:

| Argumente für CLI oder Server | DAO | Persistenz |
| --- | --- | --- |
| `<datenverzeichnis>` | `DogBreedImplFile` | `persistence/DogBreeds.data`, relativ zum Arbeitsverzeichnis |
| `<datenverzeichnis> <sqlite-datei>` | `DogBreedImplSQLite` | SQLite-Datei am angegebenen Pfad |

Beim ersten Start lesen beide Varianten `low-resolution/` und `thumbnails/` ein. Die Dateivariante serialisiert eine `HashMap<String, Set<DogBreed>>`; die SQLite-Variante legt die Tabellen `dog_breed` und `dog_image` an und speichert Rassen sowie Bildpfade. Beim nächsten Start lädt die Anwendung den vorhandenen Index bzw. öffnet die Datenbank. Nach Änderungen am Bildbestand muss die betreffende Persistenzdatei neu aufgebaut werden.

## Bedienung

Der Server startet über `de.tierschutzvereinpangea.dogvision.main.network.DogBreedAppSocketServerMultithreadedMain`, die Konsolenanwendung über `de.tierschutzvereinpangea.dogvision.main.DogBreedAppCliMain`. Beide erhalten die oben beschriebenen DAO-Argumente. Die GUI startet über `de.tierschutzvereinpangea.dogvision.gui.DogBreedGUI` oder mit `mvn -f DogBreedGUI/pom.xml javafx:run`. Sie verbindet sich derzeit fest mit `localhost:12345`.

Beispiel für die Programmargumente von Server oder CLI unter Windows:

```text
C:\BreedImages
C:\BreedImages C:\BreedImages\DogBreeds.db
```

Die erste Zeile aktiviert das Datei-DAO, die zweite das SQLite-DAO. Der Dateipfad des serialisierten Index richtet sich nach dem Arbeitsverzeichnis des gestarteten Prozesses.

Wichtige Kommandos sind `list breeds`, `primary <Rasse>`, `thumbs <Rasse>`, `images <Rasse>` und `image <Bildpfad>`. `image` liest Bildbytes und gibt sie als Base64-Text aus. Die GUI filtert Rassennamen lokal, zeigt ein zufälliges Hauptbild und bis zu zehn Thumbnails pro Seite.

In `DogBreedMainController` steht `LOAD_IMAGES_BY_PATH` derzeit auf `true`. Die GUI lädt daher Bilder über die vom Server gelieferten Dateipfade. Der Code für die Übertragung per `image`/Base64 ist vorhanden, aber standardmäßig nicht aktiv. Für die aktuelle GUI-Nutzung müssen die empfangenen Pfade auf dem Client erreichbar sein.

Für korrekte Umlaute in einer PowerShell-Sitzung vor dem Konsolentest ausführen:

```powershell
$utf8 = [Text.UTF8Encoding]::new($false)
[Console]::InputEncoding = $utf8
[Console]::OutputEncoding = $utf8
$OutputEncoding = $utf8
chcp 65001
```

## Bekannte Einschränkungen

- Die SQLite-Abfragen für `getBreedFolder` und `getBreedThumbFolder` enthalten derzeit kein `FROM dog_breed` und müssen korrigiert werden, bevor diese Kommandos mit dem SQLite-DAO funktionieren.
- Das Netzwerkprotokoll überträgt teilweise formatierte Textausgaben, etwa `DogBreed.toString()`. Die GUI extrahiert den Pfad des Hauptbilds daraus mit einem regulären Ausdruck.
