package de.tierschutzvereinpangea.dogvision.test;

import de.tierschutzvereinpangea.dogvision.backend.DogBreedDao;
import de.tierschutzvereinpangea.dogvision.dto.DogBreed;
import de.tierschutzvereinpangea.dogvision.main.DogBreedDaoImplFactory;
import de.tierschutzvereinpangea.dogvision.middletier.DogBreedService;

import java.nio.file.Path;
import java.util.Set;

/**
 * Testklasse für initiale Tests.
 * Sie Verwendet einen Subset des eigentlichen Datensatzes, der in ein eigenes Verzeichnis manuell kopiert wurde.
 */
public class DogBreedCLI {
    public static void main(String[] args) {
        String[] dev_args = {
                "C:\\Users\\alfa\\Desktop\\BreedImages\\_dev"
        };
        DogBreedDao breedDao = DogBreedDaoImplFactory.createDogBreedDao( dev_args );

        testViaDAO(breedDao);

        DogBreedService breedService = new DogBreedService(breedDao);
        testViaService(breedService);



    }

    /** testing access via DogBreedDao object */
    private static void testViaDAO(DogBreedDao breedDao){

        System.out.println("Running tests wit DogBreedDao object.");
        System.out.println("Dataset base path: " + breedDao.getDatasetBasePath().toString());
        System.out.println("Thumnails base path: " + breedDao.getThumbBasePath().toString());

        Set<String> breedNames = breedDao.getKnownBreedNames();
        for (String breedName : breedNames) {
            System.out.println(breedName + ":");
            Path breedFolder=breedDao.getBreedFolder(breedName);
            System.out.println("Breed base path: " + breedFolder.toString());
            Set<Path> breedImages = breedDao.getAllImages(breedName);
            DogBreed primary = breedDao.getPrimaryBreed(breedName);
            System.out.println("\t" + " has " + breedImages.size() + " images");
            System.out.println("\t" + "Primary breed image path: " + primary.getRelativeImagePath() );

            Set<Path> breedThumbs = breedDao.getAllThumbs(breedName);
            System.out.println("\t" + " has " + breedThumbs.size() + " thumbnails");
            System.out.println("\t" + "Primary breed image path: " + primary.getRelativeImagePath() );
        }
        System.out.println();
    }

    /** testing access via DogBreedService */
    private static void testViaService(DogBreedService breedService){
        System.out.println("Running tests wit DogBreedService object.");
        System.out.println("Dataset base path: " + breedService.getDatasetBasePath().toString());
        System.out.println("Thumnails base path: " + breedService.getThumbBasePath().toString());

        Set<String> breedNames = breedService.getKnownBreedNames();
        for (String breedName : breedNames) {
            System.out.println(breedName + ":");
            Path breedFolder = breedService.getBreedFolder(breedName);
            System.out.println("Breed base path: " + breedFolder.toString());
            Set<Path> breedImages = breedService.getAllImages(breedName);
            DogBreed primary = breedService.getPrimaryBreed(breedName);
            System.out.println("\t" + " has " + breedImages.size() + " images");
            System.out.println("\t" + "Primary breed image path: " + primary.getRelativeImagePath() );

            Set<Path> breedThumbs = breedService.getAllThumbs(breedName);
            System.out.println("\t" + " has " + breedThumbs.size() + " thumbnails");
            System.out.println("\t" + "Primary breed image path: " + primary.getRelativeImagePath() );
        }
        System.out.println();
    }
}
