package de.tierschutzvereinpangea.dogvision.backend;

import de.tierschutzvereinpangea.dogvision.dto.DogBreed;

import java.nio.file.Path;
import java.util.List;
import java.util.Set;

/**
 * Dieses Interface definiert die Funktionalitäten einer DogBreed Implementierung
 * Es abstrahiert den Zugriff auf die Persistenz der zugrundeliegenden Daten
 */
public interface DogBreedDao {
    /**
     * Liefert alle bekannten Hunderassen des zugrundeliegenden Datensatzes
     * @return Set von String Objekten der bekannten Hunderassen
     */
    Set<String> getKnownBreedNames();
    Path getDatasetBasePath(); /** liefert root Verzeichnis der Hunderassenbilder */
    Path getThumbBasePath(); /** liefert root Verzeichnis der Hunderassen-Thumbnails */

    /**
     * Liefert den Pfad des Verzeichnisses der angegebenen Hunderasse
     * @param breed Hunderassenname deren Bilderverzeichnis zu liefern ist
     * @return Das Verzeichnis der Bilddaten der Hunderasse oder null
     */
    Path getBreedFolder(String breed);
    /**
     * Liefert den Pfad des Verzeichnisses der Thumbnails der angegebenen Hunderasse
     * @param breed Hunderassenname deren Bilderverzeichnis zu liefern ist
     * @return Das Verzeichnis der Bilddaten der Hunderasse oder null
     */
    Path getBreedThumbFolder(String breed);

    /**
     * Liefert ein DogBreed Objekt zu einem zufällig gewählten Bild der Rasse
     * @param breed Hunderassenname zudem das "Hauptbild" geliefert werden soll
     * @return Pfad zu einem die Rasse repräsentierenden Bild oder null
     */
    DogBreed getPrimaryBreed(String breed);

    /**
     * Liefert eine Liste von Dateipfaden zu der verfügbaren Datensatz-Bilder der angegebenen Hunderasse
     * @param breed Hunderasse deren Bilder man erhalten möchte
     * @return Set von Dateipfaden aller Dataset-Bilder der Hunderasse oder null
     */
    Set<Path> getAllImages(String breed);
    /**
     * Liefert eine Liste von Dateipfaden zu der verfügbaren Thumbnail-Bilder der angegebenen Hunderasse
     * @param breed Hunderasse deren Bilder man erhalten möchte
     * @return Set von Dateipfaden aller Thumbnail-Bilder der Hunderasse oder null
     */
    Set<Path> getAllThumbs(String breed);

    /**
     * Liefert Ruhdaten einer Bilddatei
     * @param breedImage Dateipfad einer Bilddatei zu zu lesen ist
     * @return byte array des gelesenen Bildes oder null
     */
    byte[] getRawImage(Path breedImage);
}


