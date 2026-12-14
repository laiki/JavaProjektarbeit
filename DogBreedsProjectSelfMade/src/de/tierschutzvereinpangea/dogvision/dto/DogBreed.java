package de.tierschutzvereinpangea.dogvision.dto;

import de.tierschutzvereinpangea.dogvision.DogBreedException;
import de.tierschutzvereinpangea.dogvision.DogBreedReferencType;

import java.io.IOException;
import java.io.Serializable;
import java.nio.file.Path;
import java.util.Objects;
import java.util.stream.Stream;

/**
 * Diese Klasse repräsentiert eine Hunderasse.
 * Sie liefert getter-Methoden der Attribute sowie toString und Vergleichs-Methoden.
 */
public class DogBreed implements Serializable {

    private String breed;
    private String datasetRoot; /** war ursprünglich ein Path objekt, aber das ist nicht Serializable :/ */
    private String relativeImagePath; /** war ursprünglich ein Path objekt, aber das ist nicht Serializable :/ */
    private DogBreedReferencType breedReferenceType;

    /**
     * Konstruktor der Klasse.
     * Ist einer der Parameter null, wird eine BreedException geworfen
     * @param breed Name der Rasse
     * @param datasetRoot Rootverzeichnis
     * @param relativeImagePath Pfad relativ zum Rootverzeichnis zum Bild des Hundes
     * @param breedReferenceType handelt es sich um eine Referenz auf ein original Dataset Image oder ein generiertes thumbnail
     * @throws DogBreedException
     */
    public DogBreed(String breed, Path datasetRoot, Path relativeImagePath, DogBreedReferencType breedReferenceType) throws DogBreedException {
        if (Stream.of(breed, datasetRoot, relativeImagePath, breedReferenceType).anyMatch(Objects::isNull)) {
            throw new DogBreedException("DogBreed params contains null object");
        }
        this.breed = breed;
        this.datasetRoot = datasetRoot.toString();
        this.relativeImagePath = relativeImagePath.toString();
        this.breedReferenceType = breedReferenceType;
    }

    public String getBreed() {
        return breed;
    }

    public Path getDatasetRoot() {
        return Path.of(datasetRoot);
    }

    public DogBreedReferencType getBreedReferenceType() {
        return breedReferenceType;
    }

    public Path getRelativeImagePath() {
        return Path.of(relativeImagePath);
    }

    public Path getFullFilePath() {
        return getDatasetRoot().resolve(getRelativeImagePath()).toAbsolutePath().normalize();
    }

    @Override
    public String toString() {
        return "DogBreed{" +
                "breed='" + breed + '\'' +
                ", image type=" + breedReferenceType.name() +
                ", file path=" + getFullFilePath().toString() +
                '}';
    }

    @Override
    public boolean equals(Object o) {
        if (o == null || getClass() != o.getClass()) return false;
        DogBreed dogBreed = (DogBreed) o;
        return Objects.equals(getBreed(), dogBreed.getBreed())
                && Objects.equals(getDatasetRoot(), dogBreed.getDatasetRoot())
                && Objects.equals(getRelativeImagePath(), dogBreed.getRelativeImagePath())
                && getBreedReferenceType() == dogBreed.getBreedReferenceType();
    }

    @Override
    public int hashCode() {
        return Objects.hash(getBreed(), getDatasetRoot(), getRelativeImagePath(), getBreedReferenceType());
    }
}

