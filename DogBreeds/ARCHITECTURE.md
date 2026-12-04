# Architektur des Abschlussprojekts

Die Anwendung folgt den Schichten der vorgegebenen DAO-Grafik. Die dort
aufgeführten Datenbanken und UI-Techniken sind Alternativen. Dieses Projekt
verwendet JavaFX und einen dateibasierten DAO.

```mermaid
flowchart LR
    UI[Frontend: DogBreedsFX<br/>JavaFX] -->|TCP, JSON| Socket
    JavaClient[Java-Client] -->|TCP, ObjectStream-DTOs| Socket
    HttpClient[HTTP-Client] -->|GET, JSON oder Bildbytes| REST
    subgraph MiddleTier[Middle Tier: DogBreeds]
        Socket[Socket-Adapter]
        REST[REST-Adapter]
        Service[DogBreedsService<br/>Validierung und Anwendungslogik]
        Socket --> Service
        REST --> Service
    end
    Service -->|DogBreedDao| DAO[FileDogBreedDao]
    DAO --> Store[DatasetStore]
    Store --> Files[(Bilddateien, JPEG-Thumbnails,<br/>TsinghuaDogs.Dataset)]
    DAO -->|Bildbytes lesen| Files
```

| Block der Vorlage | Umsetzung im Projekt |
| --- | --- |
| Frontend | `DogBreedsFX`: Rassenliste, Suche und Bildanzeige in JavaFX |
| Middle Tier | `DogBreedsService`: Suche, Rassenauswahl und Bildgrößenprüfung; Socket- und REST-Adapter |
| DAO-Interface | `DogBreedDao`: Lesen des Rassenindex und der Bildbytes |
| Backend-Zugriff | `FileDogBreedDao` und `DatasetStore`: Index laden/erzeugen, Bilder lesen |
| Persistenz | Originalbilder, erzeugte JPEG-Thumbnails und serialisierter Rassenindex im Datenverzeichnis |
| DTOs | `DogBreedsRequest`, `DogBreedsResponse`, `DogBreedsImage` für den ObjectStream-Modus |

Der Socket-Adapter unterstützt weiter das JSON-Zeilenprotokoll. Eine neue
Verbindung kann stattdessen mit `OBJECT` in den ObjectStream-Modus wechseln.
Die REST-API läuft parallel auf einem zweiten Port. Beide Schnittstellen
nutzen denselben geladenen DAO und damit denselben Datenbestand.
