package de.tierschutzvereinpangea.dogvision.backend;

import de.tierschutzvereinpangea.dogvision.DogBreedException;
import de.tierschutzvereinpangea.dogvision.DogBreedReferenceType;
import de.tierschutzvereinpangea.dogvision.dto.DogBreed;

import java.io.*;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.*;
import java.util.*;
import java.util.function.Predicate;
import java.util.stream.Stream;


/**
 * <pre>
 *     Implementierung des zugrundeliegenden DogBreeDao Interfaces.
 *     Das Objekt liefert die Daten aus einer SQLite Datenbank.
 *     Es scanned bei initialisierung die Verzeichnisstruktur des angegebenen Wurzelverzeichnisses des Datensatzes und
 *     speichert die Daten in für die Wiederverwendung beim nächsten Start.
 *     Da die zugrundeliegenden Daten sich nicht verändern werden, wird nur beim erstmaligen Start das Dateisystem geparst.
 *     Die Pfade zu den gefundenen Bildern, werden in der SQLite Datenbank gespeichert.
 * </pre>
 */

public class DogBreedImplSQLite implements DogBreedDao {
    // ************************ attributes *************************************/
    private final Path datasetRootDir;
    /**
     * root folder where Dataset of DogBreeds can be found
     */
    private final File dataBaseFile;
    private final String url;
    private Connection conn;

    private static final String[] dbStructureCreationCommands = {
            """
                PRAGMA foreign_keys = ON;
            """,
            """
                CREATE TABLE IF NOT EXISTS dog_breed (
                    name TEXT PRIMARY KEY,
                    pictures_root TEXT NOT NULL,
                    thumbnails_root TEXT NOT NULL
                );
            """,
            """
                CREATE TABLE IF NOT EXISTS dog_image (
                    image_id INTEGER PRIMARY KEY AUTOINCREMENT,
                    file_path TEXT NOT NULL,
                    is_thumb INTEGER NOT NULL,

                    breed TEXT NOT NULL,
                    FOREIGN KEY(breed) REFERENCES dog_breed(name)
                );
            """};
    private static final String INSERT_DOG_BREED = """
                INSERT INTO dog_breed(name, pictures_root, thumbnails_root)
                VALUES(?, ?, ?)
                ON CONFLICT(name) DO NOTHING;
                """;  // der Konflikt kann eigentlich nie auftraten, weil die DB nut gefüllt wird, wenn sie neu erzeugt wird, und die Namen der HashMap eindeutig sind
    private static final String INSERT_DOG_IMAGE = """
                INSERT INTO dog_image(breed, file_path, is_thumb)
                VALUES(?,?,?);
                """;
    private static final String SELECT_BREED_NAMES = "SELECT name FROM dog_breed";
    private static final String SELECT_PICTURES_ROOT = "SELECT pictures_root FROM dog_breed WHERE name = ?";
    private static final String SELECT_THUMBNAILS_ROOT = "SELECT thumbnails_root FROM dog_breed WHERE name = ?";
    private static final String SELECT_RANDOM_DOG_IMAGE = """
            SELECT * FROM dog_image WHERE breed = ? and is_thumb = 0
            ORDER BY RANDOM()
            LIMIT 1;
            """;
    private static final String SELECT_ORIGINAL_PICTURES_OF_BREED = """
            SELECT file_path
            FROM dog_image 
            WHERE breed = ? AND is_thumb = 0
            """;
    private static final String SELECT_THUMBNAILS_PICTURES_OF_BREED = """
            SELECT file_path
            FROM dog_image 
            WHERE breed = ? AND is_thumb = 1
            """;
    // ************************ private methods *************************************/

    /**
     * <pre>
     *     Die Initialisierung der Klasse prüft, ob die SQLite Datenbank "DogBreeds.db" vorhanden ist.
     *     Wenn nicht, wird eine Datenbank angelegt und mit dem Ergebnis der rekursiven Dateisystemsuche gefüllt.
     * </pre>
     *
     * @throws DogBreedException Im fehlerfalle wird eine Exception geworfen
     */
    private void init() throws DogBreedException {
        this.conn = null;
        try {
            Path parentPath = dataBaseFile.toPath().toAbsolutePath().getParent();
            Files.createDirectories(parentPath);
        } catch (IOException exception) {
            throw new DogBreedException("Cannot create database directory: " + exception.getMessage());
        }
        if (dataBaseFile.exists()) {
            try {
                this.conn = DriverManager.getConnection(this.url);
            } catch (SQLException exception) {
                System.err.println(exception.getMessage());
                System.err.println(Arrays.toString(exception.getStackTrace()));
                throw new DogBreedException(dataBaseFile + "cannot be opened.");
            }
        } else {
            try {
                this.conn = DriverManager.getConnection(this.url);
                createDB();
                fillDB();
                System.out.println(url + " erzeugt und befüllt.");
            } catch (SQLException except) {
                throw new DogBreedException("SQL Exception " + except.getMessage());
            }
        }
    }

    private void fillDB() {
        HashMap<String, List<DogBreed>> data = new HashMap<>();
        for (Path start_path : List.of(getDatasetBasePath(), getThumbBasePath())) {
            try (Stream<Path> files = Files.walk(start_path)) {
                Stream<Path> imagePaths =
                        files
                                .filter(Files::isRegularFile)
                                .filter(path -> {
                                    String fileName = path.getFileName().toString().toLowerCase(Locale.ROOT); // * Locale.ROOT is language independent */
                                    return fileName.endsWith(".jpg")  // es werden nur Bilddateien in die Daten aufgenommen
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
                    String breed = nameSplit[nameSplit.length - 1]; // ** Der Name der Hunderassen ist der letzte Teil des Verzeichnisnamens */

                    List<DogBreed> breedList = data.get(breed);
                    if (null == breedList) {
                        breedList = new ArrayList<>();
                    }
                    data.put(breed, breedList);
                    DogBreed breedReference = new DogBreed(
                            breed,
                            this.datasetRootDir,
                            this.datasetRootDir.relativize(image),
                            image.getFileName().toString().contains("_thumb") ? DogBreedReferenceType.THUMBNAIL_IMAGE
                                    : DogBreedReferenceType.ORIGINAL_IMAGE
                    );
                    breedList.add(breedReference); /** fügt der Liste in der Hashmap das Objekt hinzu */
                });
            } catch (IOException excpt) {
                throw new DogBreedException(excpt.getMessage());
            }
        }
        persist(data); //*** Schreibe Daten in die Datenbank */
    }

    private void createDB() {
        try {

            if (dataBaseFile.exists()) {
                dataBaseFile.delete();
            }
            if (!dataBaseFile.getParentFile().isDirectory() && !dataBaseFile.getParentFile().mkdirs()) {
                throw new IllegalStateException("Cannot create " + dataBaseFile.getParent());
            }
            try (Connection conn = DriverManager.getConnection(this.url);
                 Statement stmt = conn.createStatement()) {
                for (String cmd : dbStructureCreationCommands) {
                    try {
                        stmt.execute(cmd);
                    } catch (SQLException except) {
                        System.err.println(cmd + " failed");
                        throw except;
                    }
                }
            }
            System.out.println("SQLite-Datenbank bereit: " + dataBaseFile.getAbsolutePath());
        } catch (SQLException excpt) {
            excpt.printStackTrace();
        }
    }


    /**
     * Speichert übergebene Daten in die SWLite DB
     *
     * @param data HashMap mit gefundenen Bilddateien von Hunderassen
     */
    private void persist(HashMap<String, List<DogBreed>> data) throws DogBreedException {
        if (!dataBaseFile.exists()) {
            throw new DogBreedException("Database not created, cannot persist data.");
        }

        //** erst wird die Tabelle dog_breed gefüllt,. Diese Tabelle hätte auch entfallen können und die Attribute hätte alle in eine Tabelle gesteckt werden können ...

        try (PreparedStatement stmt = conn.prepareStatement(INSERT_DOG_BREED)) {
            for (String name : data.keySet()) {
                stmt.setString(1, name);
                stmt.setString(2, datasetRootDir.resolve("low-resolution").toString());
                stmt.setString(3, datasetRootDir.resolve("thumbnails").toString());
                stmt.addBatch(); // fügt der auszuführenden Liste von Befehlen diesen hinzu
            }
            stmt.executeBatch(); // führt die Liste von Befehlen als Batch aus
        } catch (SQLException except) {
            throw new DogBreedException(except.getMessage());
        }

        //** nun werden die Bilddaten in der Tabellle dog_image gespeichert

        try (PreparedStatement stmt = conn.prepareStatement(INSERT_DOG_IMAGE)) {
            for (String name : data.keySet()) {
                List<DogBreed> breedPictures = data.get(name);
                for (DogBreed breedPic : breedPictures) {
                    stmt.setString(1, name);
                    stmt.setString(2, breedPic.getFullFilePath().toString());
                    stmt.setInt(3, breedPic.getRelativeImagePath().toString().contains("_thumb") ? 1 : 0);
                    stmt.addBatch(); // fügt der auszuführenden Liste von Befehlen diesen hinzu
                }
                stmt.executeBatch(); // führt die Liste von Befehlen als Batch aus
            }
        } catch (SQLException except) {
            throw new DogBreedException(except.getMessage());
        }
    }

    /**
     * Diese Funktion misst die Laufzeit einer übergebenen Methode und gibt sie aus STDOUT aus.
     */
    private void measureRuntime(String name, Runnable method) {
        long start = System.nanoTime();
        try {
            method.run();
        } finally {
            System.out.format("%s: %.3f ms%n",
                    name, (System.nanoTime() - start) / 1_000_000.0);
        }
    }
    // ************************ public methods *************************************/

    /**
     * Konstruktor der Klasse
     *
     * @param datasetRootDir Verzeichnis des Datensatzes in welchem in den Verzeichnissen
     *                       "low-resolution" und "thumbnails" nach Bildern gesucht wird.
     * @param dbFile Dateipfad zu SQLite Datei. Wirrd nbenötigt um Tests mit anderen Dateipfaden als der "produktiv-DB" durchzuführen
     * @throws DogBreedException bei Fehlern wird diese Exception gworfen
     */
    public DogBreedImplSQLite(Path datasetRootDir, String dbFile) throws DogBreedException {
        if (null == datasetRootDir) {
            throw new DogBreedException("Dataset root folder cannot be null");
        }
        this.datasetRootDir = datasetRootDir;
        this.dataBaseFile = new File(dbFile);
        this.url = "jdbc:sqlite:" + dbFile;
        this.measureRuntime("DogBreedImplSQLite.init", this::init);
    }

    /**
     * Liefert die bekannten Hunderassennamen des Datensatzes.
     *
     * @return Set<String> mit Bezeichnern der Rassen
     */
    @Override
    public Set<String> getKnownBreedNames() throws DogBreedException {
        Set<String> names = new HashSet<>();
        try(Statement stmt = conn.createStatement()){
            ResultSet result = stmt.executeQuery(SELECT_BREED_NAMES);
            while (result.next()) {
                names.add(result.getString("name"));
            }
        }catch(SQLException except){
            throw new DogBreedException(except.getMessage());
        }
        return names;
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
        return datasetRootDir.resolve("thumbnails");
    }

    /**
     * Liefert den Pfad zum "low-resolution"-Verzeichnis der gewählten Hunderasse
     *
     * @param breed Hunderassenname deren Bilderverzeichnis zu liefern ist
     * @return Pfad zum "low-resolution"-Verzeichnis der Hunderasse
     */
    @Override
    public Path getBreedFolder(String breed) {
        Path breedFolder = null;
        try(PreparedStatement stmt = conn.prepareStatement(SELECT_PICTURES_ROOT)){
            stmt.setString(1, breed);
            try( ResultSet result = stmt.executeQuery() ){
                if(result.next()){
                    breedFolder = Path.of(result.getString("pictures_root"));
                }
            }
        }catch(SQLException except){
            throw new DogBreedException(except.getMessage());
        }
        return breedFolder;
    }

    /**
     * Liefert den Pfad zum Verzeichnis der thunbnails der gewählten Hunderasse
     *
     * @param breed Hunderassenname deren Bilderverzeichnis zu liefern ist
     * @return Pfad zum "thumbnails"-Verzeichnis der Hunderasse
     */
    @Override
    public Path getBreedThumbFolder(String breed) {
        Path breedThumbFolder = null;
        try(PreparedStatement stmt = conn.prepareStatement(SELECT_THUMBNAILS_ROOT)){
            stmt.setString(1, breed);
            try( ResultSet result = stmt.executeQuery() ){
                if(result.next()){
                    breedThumbFolder = Path.of(result.getString("thumbnails_root"));
                }
            }
        }catch(SQLException except){
            throw new DogBreedException(except.getMessage());
        }
        return breedThumbFolder;
    }

    /**
     * Liefert ein zufällig gewähltes Objekt aus dem "low-resolution"-Bildbestand einer Hunderasse.
     *
     * @param breed Hunderassenname zudem das "Hauptbild" geliefert werden soll
     * @return ein DogBreed Objekt der Hunderasse
     */
    @Override
    public DogBreed getPrimaryBreed(String breed) {
        DogBreed primary=null;

        try(PreparedStatement stmt = conn.prepareStatement(SELECT_RANDOM_DOG_IMAGE)){
            stmt.setString(1, breed);
            try( ResultSet result = stmt.executeQuery() ){
                if(result.next()){
                    Path file_path = Path.of(result.getString("file_path"));
                    Path relativeFilePath = getDatasetBasePath().relativize(file_path);
                    primary = new DogBreed( breed, getDatasetBasePath(), relativeFilePath
                                           , DogBreedReferenceType.ORIGINAL_IMAGE );
                    System.out.println("a:" + file_path);
                    System.out.println("b:" + relativeFilePath);
                    System.out.println("c:" + primary);
                }
            }
        }catch(SQLException except){
            throw new DogBreedException(except.getMessage());
        }
        return primary;

    }

    /**
     * Liefert Bildepfade zu Bidern im "low-resolution" Verzeichnis einer Hunderasse
     *
     * @param breed Hunderasse deren Bilder man erhalten möchte
     * @return Set<Path> mit Pfaden zu Bilddateien einer Hunderasse
     */
    @Override
    public Set<Path> getAllImages(String breed) {
        Set<Path> images = new HashSet<>();
        try(PreparedStatement stmt = conn.prepareStatement(SELECT_ORIGINAL_PICTURES_OF_BREED)){
            stmt.setString(1, breed);
            ResultSet result = stmt.executeQuery();
            while (result.next()) {
                images.add(Path.of(result.getString("file_path")));
            }
        }catch(SQLException except){
            throw new DogBreedException(except.getMessage());
        }
        return images;
    }

    /**
     * Liefert Pfade der zur Rasse gehörenden Thumbnails
     *
     * @param breed Hunderasse deren Bilder man erhalten möchte
     * @return Set<Path> mit Pfaden zu Thumbnails einer Hunderasse
     */
    @Override
    public Set<Path> getAllThumbs(String breed) {
        Set<Path> images = new HashSet<>();
        try(PreparedStatement stmt = conn.prepareStatement(SELECT_THUMBNAILS_PICTURES_OF_BREED)){
            stmt.setString(1, breed);
            ResultSet result = stmt.executeQuery();
            while (result.next()) {
                images.add(Path.of(result.getString("file_path")));
            }
        }catch(SQLException except){
            throw new DogBreedException(except.getMessage());
        }
        return images;
    }

    /**
     * Liefert die rohen Bilddaten base64 encoded
     *
     * @param breedImage Dateipfad einer Bilddatei zu zu lesen ist
     * @return byte[] mit Bilddaten oder null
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
}
