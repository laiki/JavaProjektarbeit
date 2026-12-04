# DogBreedsProjectSelfMade

Dieses Projekt entsteht als eigene Projektarbeit im Rahmen einer Java-Schulung. Ziel ist es, die erlernten Java-Konzepte selbstständig in einer Anwendung umzusetzen: einem Browser für Verzeichnisse mit Bildern verschiedener Hunderassen.

Langfristig soll eine Rassenerkennung in [UnShelterd](https://unsheltered.tierschutzvereinpangea.de/) integriert werden. Nach einer Erkennung sollen Benutzer Bilder der vorgeschlagenen Rassen ansehen können. Dieses Projekt erarbeitet den dafür benötigten Bilddienst als Lern- und Architekturgrundlage. Die spätere Integration wird voraussichtlich eine REST-API auf Basis eines modernen Frameworks erhalten; die hier geplante Socket-Kommunikation ist Teil der Java-Projektarbeit.

**Projektstatus:** Die Anwendung ist noch in Planung und wird schrittweise implementiert. Die vorgesehenen Arbeitsschritte stehen im [Implementierungsplan](Implementierungsplan.md).

## Bildmaterial

Die Hunderassenbilder stammen aus dem [Tsinghua Dogs Dataset](https://cg.cs.tsinghua.edu.cn/ThuDogs/) der Tsinghua University. Der Datensatz wurde auch zum Trainieren von Modellen zur Erkennung von Hunderassen verwendet; ein Beispiel ist das Modell [Dog-O-Matic](https://huggingface.co/10cdizzle/dog-o-matic), dessen Modellkarte Tsinghua Dogs als Trainingsdatensatz nennt.

Die Bilder sind ein externer Datensatz und keine selbst erstellten Projektinhalte. Die Nutzungsbedingungen für die vorgesehene Verwendung und eine mögliche Weitergabe der Bilddateien sind noch zu prüfen. Originalbilder und erzeugte Thumbnails sollen nicht im Quellcode-Repository liegen.

## Idee und Funktionen

Die Originalbilder liegen in Verzeichnissen, die nach Hunderassen geordnet sind. Zur Erzeugung der verkleinerten Vorschaubilder wurde das Stapelverarbeitungs-Werkzeug von XnView verwendet. Die Thumbnails werden unter `thumbnails/` in einer Verzeichnisstruktur analog zu den Originalbildern abgelegt. So kann die Anwendung für die Übersicht kleine Bilder verwenden und Originale erst bei Bedarf laden.

Die geplante JavaFX-Oberfläche ermöglicht es,

- alle bekannten Hunderassen aufzulisten und nach einem Namen zu suchen,
- die Thumbnails einer ausgewählten Rasse anzusehen,
- ein zufällig ausgewähltes Originalbild dieser Rasse anzuzeigen.

## Aufbau

Die Anwendung ist in drei Bereiche aufgeteilt. Die Trennung orientiert sich am DAO-Entwurfsmuster (*Data Access Object*):

1. **Persistenz:** Der Bildbestand wird einmalig aus den Verzeichnissen eingelesen. Ein Index mit Rassen und Bildpfaden wird in einer Objektdatei gespeichert und beim Start der Anwendung geladen. Eine relationale Datenbank ist für den als unveränderlich angenommenen Bildbestand nicht erforderlich. Der Index enthält Pfade und Metadaten, nicht die Bilddateien selbst.
2. **Geschäftslogik / Mittelschicht:** Ein definiertes Java-Interface beschreibt Dienste zum Auflisten und Suchen von Rassen sowie zum Abrufen von Thumbnail- und Originalbilddaten. Ein Socket-Server macht diese Dienste mit serialisierbaren Anfrage- und Antwortobjekten über das Netzwerk verfügbar. Jede Clientverbindung wird in einem eigenen Thread verarbeitet. Die Implementierung nutzt den geladenen Index und liest Bilddateien bei Bedarf.
3. **Frontend:** Eine eigenständige JavaFX-Clientanwendung verwendet eine netzwerkfähige Implementierung des Service-Interfaces, um Suche, Rassenliste und Bildansichten darzustellen.

Die Objektdatei vermeidet beim regulären Start ein erneutes Durchlaufen aller Bildverzeichnisse und erlaubt damit einen schnellen Zugriff auf die gespeicherten Dateipfade. Wenn sich der Bildbestand später ändert, müssen Thumbnails und Index erneut erzeugt werden.

## Vorgesehene Datenstruktur

Die konkreten Verzeichnisnamen hängen vom Bilddatensatz ab. Das Prinzip sieht so aus:

```text
daten/
├── bilder/
│   └── <rasse>/
│       └── <bilddatei>
├── thumbnails/
│   └── <rasse>/
│       └── <bilddatei>
└── rassen-index.dat
```

Die endgültige Projektstruktur, Startanleitung und technischen Voraussetzungen werden ergänzt, sobald die Implementierung feststeht.
