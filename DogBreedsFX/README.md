# DogBreedsFX

Eigenständige JavaFX-Oberfläche für den TCP/JSON-Server aus `../DogBreeds`.
Sie zeigt Rassen, Suchergebnisse, Vorschaubilder und ein zufälliges
Originalbild. Die Bilddaten kommen über den Socket, sodass der Server auch in
Docker laufen kann. Die Dateipfade werden zusätzlich als Information gezeigt.

## Start

JDK 21 und Maven installieren. Zuerst den Backend-Server starten (siehe
`../DogBreeds/README.md`), danach in diesem Verzeichnis:

```powershell
mvn javafx:run
```

In der Oberfläche Host und Port des Backends eintragen (Standard:
`localhost:8080`) und **Verbinden / Alle anzeigen** wählen. Über das Suchfeld
lassen sich Rassen filtern. Nach Auswahl einer Rasse erscheinen deren
Vorschaubilder. Ein Klick auf einen Eintrag lädt das Bild; die Schaltfläche
**Zufälliges Originalbild** zeigt ein Original.

Der Backend-Server muss die Befehle `THUMBNAIL_IMAGE` und `PRIMARY_IMAGE`
unterstützen. Ältere Backend-Versionen liefern dafür eine Fehlermeldung.
