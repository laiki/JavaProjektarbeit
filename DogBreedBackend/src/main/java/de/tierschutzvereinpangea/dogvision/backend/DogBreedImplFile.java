package de.tierschutzvereinpangea.dogvision.backend;


import de.tierschutzvereinpangea.dogvision.DogBreedException;
import de.tierschutzvereinpangea.dogvision.DogBreedReferenceType;
import de.tierschutzvereinpangea.dogvision.dto.DogBreed;

import java.io.*;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Predicate;
import java.util.stream.Collectors;
import java.util.stream.Stream;


/**
 * <pre>
 *     Implementierung des zugrundeliegenden DogBreeDao Interfaces.
 *     Das Objekt abstrahiert den Zugriff auf die zugrundeliegende Dateisystemstruktur.
 *     Es scanned bei initialisierung die Verzeichnisstruktur des angegebenen Wurzelverzeichnisses des Datensatzes und
 *     speichert die Daten in für die Wiederverwendung beim nächsten Start.
 *     Da die zugrundeliegenden Daten sich nicht verändern werden, wird nur beim erstmaligen Start das Dateisystem geparst.
 *     Die Pfade zu den gefundenen Bildern, werden in einer Datei durch das Serializable Interface gespeichert,
 *     sodass folgende Starts der Applikation auf das Parsen des Dateisystems verzichten können und die Daten aus der
 *     Persistenz gelesen werden.
 * </pre>
 */

public class DogBreedImplFile implements DogBreedDao  {
    // ************************ attributes *************************************/
    private final Path datasetRootDir; /** root folder where Dataset of DogBreeds can be found */
    private static final File PERSISTENCE = new File("persistence/DogBreeds.data");
    /**
     * serializable wrapper data static object
     */
    private static class DogBreedsWrapper implements Serializable{
        private static final long serialVersionUID = 1L;
        public HashMap<String, Set<DogBreed>> breedImageReferences = new HashMap<>();
    }
    private DogBreedsWrapper data;

    // ************************ private methods *************************************/

    /**
     * <pre>
     *     Die Initialisierung der Klasse prüft ob die Persistenz-Datei die ein abbild der Informationen im Dateisystem
     *     beinhaltet vorhanden ist.
     *     Da die Bilder sich nicht verändern benötigt die App nur die Information, die in der Persistenz vorhanden ist
     *     und speichert sie in dem Serializable Wrapper der eine HashMap enthalt und für Lieferung der Informationen an
     *     Clients vollständig ausreicht und aus dem RAM gelesen wird, was die verarbeitung extrem beschleunigt.
     *     Wenn vorhanden wird sie geladen verwendet.
     *     Fehlt die Persistenzdatei durchsucht diese Methode die unterverzeichnisse "low-resolution" und "thumbnails",
     *     füllt die HasMap mit den gefundenen Daten und persistiert die Informationen für zukünftige Läufe.
     * </pre>
     * @throws DogBreedException Im fehlerfalle wird eine Exception geworfen
     */
    private void init() throws DogBreedException {
        this.data = null;
        if(PERSISTENCE.exists()){
            try (ObjectInputStream reader = new ObjectInputStream(new FileInputStream(PERSISTENCE))) {
                this.data = (DogBreedsWrapper) reader.readObject();
                System.out.println("Persistenz eingelesen aus: " + PERSISTENCE.getAbsolutePath().toString());
            } catch(InvalidClassException except){
                boolean deleted = PERSISTENCE.delete();
                String deleteMessage = (deleted) ? "File has been deleted." : "Unable to delete file.";
                System.err.println(PERSISTENCE.getAbsolutePath().toString() + " was incompatible. " + deleteMessage);
            } catch (IOException | ClassNotFoundException exception) {
                System.err.println(exception.getMessage());
                System.err.println(Arrays.toString(exception.getStackTrace()));
                throw new DogBreedException(PERSISTENCE.getAbsolutePath().toString() + " incompatible. Delete it and restart App");
            }
        }

        if( null == this.data ){
            this.data = new DogBreedsWrapper();
            data.breedImageReferences = new HashMap<>();

            for (Path start_path : List.of( datasetRootDir.resolve("low-resolution"), datasetRootDir.resolve("thumbnails") ) ) {
                try (Stream<Path> files = Files.walk(start_path)) {
                    Stream<Path> imagePaths =
                            files
                                    .filter(Files::isRegularFile)
                                    .filter(path -> {
                                        String fileName = path.getFileName().toString().toLowerCase(Locale.ROOT); // * Locale.ROOT is language independent */
                                        return fileName.endsWith(".jpg")  // es werden nur Bildedateien is die DAten aufgenommen
                                                || fileName.endsWith(".jpeg")
                                                || fileName.endsWith(".png")
                                                || fileName.endsWith(".gif")
                                                || fileName.endsWith("webp");
                                    });
                    imagePaths.forEach(image -> {
                        String name = String.valueOf(image.getFileName());
                        if (null == name) {
                            throw new DogBreedException("logic error handling graphic file search");
                        }
                        String parentFolderName = image.getParent().getFileName().toString();
                        String[] nameSplit = parentFolderName.split("-");
                        String breed = nameSplit[nameSplit.length - 1]; /** Der Name der Hunderassen ist der letzte Teil des Verzeichnisnamens */
                        Set<DogBreed> breedList = data.breedImageReferences.get(breed);
                        if (null == breedList) {
                            breedList = new HashSet<>();
                        }
                        data.breedImageReferences.put(breed, breedList);
                        // von hier an ist sichergestellt, das die HashMap mit dem key breed auch eine List<DogBreed> beinhaltet
                        DogBreed breedReference = new DogBreed(
                                breed,
                                this.datasetRootDir,
                                this.datasetRootDir.relativize(image),
                                image.getFileName().toString().contains("_thumb") ? DogBreedReferenceType.THUMBNAIL_IMAGE
                                        : DogBreedReferenceType.ORIGINAL_IMAGE
                        );
                        breedList.add(breedReference); /** fügt dem Set in der Hashmap das Objekt hinzu */
                    });
                } catch (IOException excpt) {
                    throw new DogBreedException(excpt.getMessage());
                }
            }
            persist(); /** persistiert alle gefundenen Informationen für den nächsten Lauf */
        }
    }

    /**
     * persistiert alle aus dem Dateisystem gelesenen Informationen für den nächsten Start der App
     *
     */
    private void persist(){
        boolean createDir =
                    PERSISTENCE.getParentFile() != null
                && !PERSISTENCE.getParentFile().exists();
        if ( createDir ){
            PERSISTENCE.getParentFile().mkdirs();
        }
        try( ObjectOutputStream writer = new ObjectOutputStream( new FileOutputStream(PERSISTENCE))){
            writer.writeObject(data);
            System.out.println(PERSISTENCE.getAbsolutePath().toString() + " geschrieben.");
        }catch(IOException except){
            System.err.println(except.getMessage());
        }
    }

    /**
     * Diese Funktion Misst die Laufzeit einer übergebenen Methode und gibt sie aus STDOUT aus.
     */
    private void measureRuntime(String name, Runnable method){
        long start = System.nanoTime();
        try{
            method.run();
        }finally {
            System.out.format("%s: %.3f ms%n",
                    name, (System.nanoTime() - start) / 1_000_000.0);
        }
    }
    // ************************ public methods *************************************/

    /**
     * Konstruktor der Klasse
     * @param datasetRootDir Verzeichnis des Datensatzes in welchem in den Verzeichnissen
     *                       "low-resolution" und "thumbnails" nach Bildern gesucht wird.
     * @throws DogBreedException
     */
    public DogBreedImplFile(Path datasetRootDir) throws DogBreedException {
        if ( null == datasetRootDir ){
            throw new DogBreedException("Dataset root folder cannot be null");
        }
        this.datasetRootDir = datasetRootDir;
        this.measureRuntime("DogBreedImplFile.init", this::init);
    }

    /**
     * Liefert die bekannten Hunderassennamen des Datensatzes.
     * @return Set<String> mit Bezeichnern der Rassen
     */
    @Override
    public Set<String> getKnownBreedNames() {
        return data.breedImageReferences.keySet();
    }

    /**
     * @return Pfad zum "low-resolution"-Verzeichnis des Datensatzes
     */
    @Override
    public Path getDatasetBasePath() {
        return datasetRootDir.resolve("low-resolution");
    }

    /**
     * @return Pfad zum "thumbnails"-Verzeichnis des Datensatzes
     */
    @Override
    public Path getThumbBasePath() {
        return datasetRootDir.resolve("thumbnail");
    }

    /**
     * Liefert den Pfad zum "low-resolution"-Verzeichnis der gewählten Hunderasse
     * @param breed Hunderassenname deren Bilderverzeichnis zu liefern ist
     * @return Pfad zum "low-resolution"-Verzeichnis der Hunderasse
     */
    @Override
    public Path getBreedFolder(String breed) {
        Set<DogBreed> breedSet = data.breedImageReferences.get(breed);
        if (null == breedSet || breedSet.isEmpty() ){
            return null;
        }
        DogBreed any = breedSet.iterator().next();
        return any.getFullFilePath().getParent();
    }

    /**
     * Liefert den Pfad zum Verzeichnis der thunbnails der gewählten Hunderasse
     * @param breed Hunderassenname deren Bilderverzeichnis zu liefern ist
     * @return Pfad zum "thumbnails"-Verzeichnis der Hunderasse
     */
    @Override
    public Path getBreedThumbFolder(String breed) {
        Set<DogBreed> breedSet = data.breedImageReferences.get(breed);
        if (null == breedSet || breedSet.isEmpty() ){
            return null;
        }
        DogBreed any = breedSet.iterator().next();
        return any.getFullFilePath().getParent();
    }

    /**
     * Liefert ein zufällig gewähltes Objekt aus dem "low-resolution"-Bildbestand einer Hunderasse.
     * @param breed Hunderassenname zudem das "Hauptbild" geliefert werden soll
     * @return ein DogBreed Objekt der Hunderasse
     */
    @Override
    public DogBreed getPrimaryBreed(String breed) {
        DogBreed returnValue = null;
        Predicate<DogBreed> criteria = dogBreed -> dogBreed.getBreedReferenceType() == DogBreedReferenceType.ORIGINAL_IMAGE;
        List<DogBreed> listOfObjects = filterByPredicate(breed, criteria)
                                        .stream()
                                        .collect(Collectors.toList());

        if ( !listOfObjects.isEmpty() ) {
            int index = ThreadLocalRandom.current().nextInt(listOfObjects.size());
            returnValue = listOfObjects.get(index);
        }
        return returnValue;

    }

    /**
     * Liefert Bildepfade zu Bidern im "low-resolution" Verzeichnis einer Hunderasse
     * @param breed Hunderasse deren Bilder man erhalten möchte
     * @return Set<Path> mit Pfaden zu Bilddateien einer Hunderasse
     */
    @Override
    public Set<Path> getAllImages(String breed) {
        Predicate<DogBreed> criteria =
                dogBreed -> dogBreed.getBreedReferenceType() == DogBreedReferenceType.ORIGINAL_IMAGE;
        return filterByPredicate(breed, criteria)
                .stream()
                .map( filtered_breed -> filtered_breed.getFullFilePath() )
                .collect(Collectors.toSet());
    }

    /**
     * Liefert Pfade der zur Rasse gehörenden Thumbnails
     * @param breed Hunderasse deren Bilder man erhalten möchte
     * @return Set<Path> mit Pfaden zu Thumbnails einer Hunderasse
     */
    @Override
    public Set<Path> getAllThumbs(String breed) {
        Predicate<DogBreed> criteria =
                dogBreed -> dogBreed.getBreedReferenceType() == DogBreedReferenceType.THUMBNAIL_IMAGE;
        return filterByPredicate(breed, criteria)
                .stream()
                .map( filtered_breed -> filtered_breed.getFullFilePath() )
                .collect(Collectors.toSet());
    }

    /**
     * Liefert die rohen Bilddaten base64 encoded
     * @param breedImage Dateipfad einer Bilddatei zu zu lesen ist
     * @return
     */
    @Override
    public byte[] getRawImage(Path breedImage) {
        try{
            byte[] raw = Files.readAllBytes(breedImage.toAbsolutePath());
            return raw;
        }catch(IOException except){
            System.err.println(except.getMessage());
        }
        return null;
    }


    private Set<DogBreed> filterByPredicate(String breed, Predicate<DogBreed> criteria) {
        return  this.data.breedImageReferences
                         .getOrDefault((Object) breed, Set.of())
                         .stream()
                         .filter(criteria)
                         .collect(Collectors.toSet());
    }
}
