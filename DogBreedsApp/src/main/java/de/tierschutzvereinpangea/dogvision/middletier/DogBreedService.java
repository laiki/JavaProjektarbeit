package de.tierschutzvereinpangea.dogvision.middletier;

import de.tierschutzvereinpangea.dogvision.backend.DogBreedDao;
import de.tierschutzvereinpangea.dogvision.dto.DogBreed;

import java.nio.file.Path;
import java.util.Set;

/**
 * Middletier Implementierung des Services.
 * Eine Wrapperschicht die Verwendet wird um die Kommandos zu bearbeiten,
 * indem über eine Implementierung des DogBreedDao-Interface die eigentliche
 * Implementierung der zugrundeliegenden Funktionalität aufgerufen wird.
 */
public class DogBreedService {

    private DogBreedDao breedInterface;

    /**
     * Konstruktor
     * @param breedInterface Insstanz einer DogBreedDoa implementierenden Klasse an die die Aufrufe der Interfacefunktionen weiitergeleitet werden
     */
    public DogBreedService(DogBreedDao breedInterface) {
        this.breedInterface = breedInterface;
    }

    public Set<String> getKnownBreedNames(){
        return breedInterface.getKnownBreedNames();
    }

    public Path getDatasetBasePath(){
        return breedInterface.getDatasetBasePath();
    }

    public Path getBreedFolder(String breed){
        return breedInterface.getBreedFolder(breed);
    }

    public Path getBreedThumbFolder(String breed) {
        return breedInterface.getBreedThumbFolder(breed);
    }

    public Path getThumbBasePath(){
        return breedInterface.getThumbBasePath();
    }

    public DogBreed getPrimaryBreed(String breed){
        return breedInterface.getPrimaryBreed(breed);
    }

    public Set<Path> getAllImages(String breed){
        return breedInterface.getAllImages(breed);
    }

    public Set<Path> getAllThumbs(String breed){
        return breedInterface.getAllThumbs(breed);
    }

    public byte[] getRawImage(Path breedImage){
        return breedInterface.getRawImage(breedImage);
    }


}
