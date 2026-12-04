package de.tierschutzvereinpangea.dogbreeds;

import javax.imageio.ImageIO;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.AccessDeniedException;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.Duration;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.stream.Stream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

/** Prepares the images and loads or creates the serialized breed index. */
public final class DatasetStore {
    private static final Logger LOG = Logger.getLogger(DatasetStore.class.getName());
    private static final URI ARCHIVE_URI = URI.create(
            "https://cloud.tsinghua.edu.cn/f/80013ef29c5f42728fc8/?dl=1");
    private static final Set<String> IMAGE_EXTENSIONS = Set.of("jpg", "jpeg", "png", "gif", "bmp");
    private static final int THUMBNAIL_SIZE = 160;

    private final Path baseDirectory;
    private final Path imagesDirectory;
    private final Path originalsDirectory;
    private final Path thumbnailsDirectory;
    private final Path cacheFile;
    private final URI archiveUri;

    public DatasetStore(Path baseDirectory) {
        this(baseDirectory, ARCHIVE_URI);
    }

    public DatasetStore(Path baseDirectory, URI archiveUri) {
        this.baseDirectory = baseDirectory.toAbsolutePath().normalize();
        this.archiveUri = archiveUri;
        this.imagesDirectory = this.baseDirectory.resolve("images");
        this.originalsDirectory = imagesDirectory.resolve("low-resolution");
        this.thumbnailsDirectory = imagesDirectory.resolve("thumbnails");
        this.cacheFile = this.baseDirectory.resolve("TsinghuaDogs.Dataset");
    }

    public DogBreedsWrapper load() throws IOException {
        LOG.info(() -> "Initialisiere Datenverzeichnis: " + baseDirectory);
        Files.createDirectories(baseDirectory);
        Files.createDirectories(imagesDirectory);
        if (!Files.isDirectory(originalsDirectory)) {
            if (Files.exists(originalsDirectory)) {
                throw new IOException("Kein Verzeichnis: " + originalsDirectory);
            }
            downloadAndExtract();
        } else {
            LOG.info(() -> "Originalbilder vorhanden: " + originalsDirectory);
        }
        if (!Files.isDirectory(thumbnailsDirectory)) {
            if (Files.exists(thumbnailsDirectory)) {
                throw new IOException("Kein Verzeichnis: " + thumbnailsDirectory);
            }
            createThumbnails();
        } else {
            LOG.info(() -> "Thumbnails vorhanden: " + thumbnailsDirectory);
        }

        if (Files.isRegularFile(cacheFile)) {
            try (ObjectInputStream stream = new ObjectInputStream(Files.newInputStream(cacheFile))) {
                Object saved = stream.readObject();
                if (saved instanceof DogBreedsWrapper wrapper) {
                    LOG.info(() -> "Rassenindex aus " + cacheFile + " geladen: "
                            + wrapper.getBreeds().size() + " Rassen");
                    return wrapper;
                }
                throw new IOException("Ungueltiger Inhalt in " + cacheFile);
            } catch (IOException | ClassNotFoundException e) {
                LOG.log(Level.WARNING, "Rassenindex kann nicht geladen werden; baue ihn neu auf", e);
            }
        }

        DogBreedsWrapper wrapper = buildIndex();
        save(wrapper);
        LOG.info(() -> "Rassenindex erstellt: " + wrapper.getBreeds().size() + " Rassen");
        return wrapper;
    }

    private void downloadAndExtract() throws IOException {
        Path archive = Files.createTempFile(imagesDirectory, "dogbreeds-", ".zip");
        Path staging = Files.createTempDirectory(imagesDirectory, "dogbreeds-extract-");
        try {
            LOG.info(() -> "Lade Bildarchiv herunter: " + archiveUri);
            HttpClient client = HttpClient.newBuilder()
                    .connectTimeout(Duration.ofSeconds(30))
                    .followRedirects(HttpClient.Redirect.NORMAL)
                    .build();
            HttpRequest request = HttpRequest.newBuilder(archiveUri).GET().build();
            HttpResponse<Path> response;
            try {
                response = client.send(request, HttpResponse.BodyHandlers.ofFile(archive));
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new IOException("Download unterbrochen", e);
            }
            if (response.statusCode() != 200) {
                throw new IOException("Archiv-Download fehlgeschlagen: HTTP " + response.statusCode());
            }

            LOG.info("Bildarchiv heruntergeladen: " + Files.size(archive) + " Bytes");
            LOG.info("Entpacke Bildarchiv");
            int extractedFiles = 0;
            try (InputStream input = Files.newInputStream(archive);
                 ZipInputStream zip = new ZipInputStream(input)) {
                ZipEntry entry;
                while ((entry = zip.getNextEntry()) != null) {
                    String entryName = entry.getName().replace('\\', '/');
                    Path destination = staging.resolve(entryName).normalize();
                    if (!destination.startsWith(staging)) {
                        throw new IOException("Unsicherer ZIP-Eintrag: " + entryName);
                    }
                    if (entry.isDirectory()) {
                        Files.createDirectories(destination);
                    } else {
                        Files.createDirectories(destination.getParent());
                        Files.copy(zip, destination);
                        extractedFiles++;
                        if (extractedFiles % 1000 == 0) {
                            LOG.info("Archivdateien entpackt: " + extractedFiles);
                        }
                    }
                    zip.closeEntry();
                }
            }

            Path extracted = findDatasetRoot(staging);
            Files.move(extracted, originalsDirectory);
            LOG.info("Bildarchiv entpackt: " + extractedFiles
                    + (extractedFiles == 1 ? " Datei" : " Dateien"));
        } finally {
            Files.deleteIfExists(archive);
            deleteTree(staging);
        }
    }

    private Path findDatasetRoot(Path staging) throws IOException {
        try (Stream<Path> paths = Files.walk(staging, 4)) {
            Path named = paths.filter(Files::isDirectory)
                    .filter(path -> path.getFileName().toString().equals("low-resolution"))
                    .findFirst().orElse(null);
            if (named != null && hasSubdirectory(named)) {
                return named;
            }
        }
        Path candidate = staging;
        while (true) {
            List<Path> directories;
            try (Stream<Path> paths = Files.list(candidate)) {
                directories = paths.filter(Files::isDirectory).toList();
            }
            if (directories.size() != 1 || containsImage(directories.getFirst())) {
                break;
            }
            candidate = directories.getFirst();
        }
        if (!hasSubdirectory(candidate)) {
            throw new IOException("Keine Rassenverzeichnisse im Archiv gefunden");
        }
        return candidate;
    }

    private boolean hasSubdirectory(Path directory) throws IOException {
        try (Stream<Path> paths = Files.list(directory)) {
            return paths.anyMatch(Files::isDirectory);
        }
    }

    private boolean containsImage(Path directory) throws IOException {
        try (Stream<Path> paths = Files.list(directory)) {
            return paths.anyMatch(path -> Files.isRegularFile(path) && isImage(path));
        }
    }

    private void createThumbnails() throws IOException {
        LOG.info(() -> "Erzeuge Thumbnails aus " + originalsDirectory);
        Path staging = Files.createTempDirectory(imagesDirectory, "dogbreeds-thumbnails-");
        try {
            int created = 0;
            try (Stream<Path> paths = Files.walk(originalsDirectory)) {
                for (Path source : paths.filter(Files::isRegularFile)
                        .filter(DatasetStore::isImage).toList()) {
                    BufferedImage image = ImageIO.read(source.toFile());
                    if (image == null) {
                        LOG.warning(() -> "Ueberspringe nicht lesbares Bild: " + source);
                        continue;
                    }
                    Path relative = originalsDirectory.relativize(source);
                    Path target = staging.resolve(relative.toString() + ".jpg");
                    Files.createDirectories(target.getParent());
                    writeThumbnail(image, target);
                    created++;
                    if (created % 500 == 0) {
                        LOG.info("Thumbnails erstellt: " + created);
                    }
                }
            }
            Files.move(staging, thumbnailsDirectory);
            LOG.info("Thumbnail-Erzeugung abgeschlossen: " + created
                    + (created == 1 ? " Datei" : " Dateien"));
        } finally {
            deleteTree(staging);
        }
    }

    private static void writeThumbnail(BufferedImage source, Path target) throws IOException {
        double scale = Math.min(1.0, (double) THUMBNAIL_SIZE / Math.max(source.getWidth(), source.getHeight()));
        int width = Math.max(1, (int) Math.round(source.getWidth() * scale));
        int height = Math.max(1, (int) Math.round(source.getHeight() * scale));
        BufferedImage thumbnail = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
        Graphics2D graphics = thumbnail.createGraphics();
        try {
            graphics.setColor(Color.WHITE);
            graphics.fillRect(0, 0, width, height);
            graphics.setRenderingHint(RenderingHints.KEY_INTERPOLATION,
                    RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            graphics.drawImage(source, 0, 0, width, height, null);
        } finally {
            graphics.dispose();
        }
        if (!ImageIO.write(thumbnail, "jpg", target.toFile())) {
            throw new IOException("JPEG-Encoder nicht verfuegbar");
        }
    }

    private DogBreedsWrapper buildIndex() throws IOException {
        HashMap<String, DogBreed> breeds = new HashMap<>();
        try (Stream<Path> paths = Files.list(originalsDirectory)) {
            for (Path breedDirectory : paths.filter(Files::isDirectory).toList()) {
                String folderName = breedDirectory.getFileName().toString();
                String name = folderName.substring(folderName.lastIndexOf('-') + 1);
                Path thumbnailBreedDirectory = thumbnailsDirectory.resolve(folderName);
                String[] originals = imagePaths(breedDirectory);
                String[] thumbnails = imagePaths(thumbnailBreedDirectory);
                DogBreed previous = breeds.putIfAbsent(name, new DogBreed(name, originals, thumbnails));
                if (previous != null) {
                    throw new IOException("Doppelter Rassenname: " + name);
                }
            }
        }
        return new DogBreedsWrapper(breeds);
    }

    private static String[] imagePaths(Path directory) throws IOException {
        if (!Files.isDirectory(directory)) {
            return new String[0];
        }
        try (Stream<Path> paths = Files.walk(directory)) {
            return paths.filter(Files::isRegularFile).filter(DatasetStore::isImage)
                    .map(path -> path.toAbsolutePath().normalize().toString())
                    .sorted().toArray(String[]::new);
        }
    }

    private static boolean isImage(Path path) {
        String fileName = path.getFileName().toString().toLowerCase(Locale.ROOT);
        int dot = fileName.lastIndexOf('.');
        return dot >= 0 && IMAGE_EXTENSIONS.contains(fileName.substring(dot + 1));
    }

    private void save(DogBreedsWrapper wrapper) throws IOException {
        Path temporary = Files.createTempFile(baseDirectory, "TsinghuaDogs-", ".tmp");
        try {
            try (ObjectOutputStream stream = new ObjectOutputStream(Files.newOutputStream(temporary))) {
                stream.writeObject(wrapper);
            }
            try {
                Files.move(temporary, cacheFile,
                        StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            } catch (AtomicMoveNotSupportedException | AccessDeniedException e) {
                Files.move(temporary, cacheFile, StandardCopyOption.REPLACE_EXISTING);
            }
            LOG.info(() -> "Rassenindex gespeichert: " + cacheFile);
        } finally {
            Files.deleteIfExists(temporary);
        }
    }

    private static void deleteTree(Path root) throws IOException {
        if (Files.notExists(root)) {
            return;
        }
        try (Stream<Path> paths = Files.walk(root)) {
            for (Path path : paths.sorted((left, right) -> right.compareTo(left)).toList()) {
                Files.deleteIfExists(path);
            }
        }
    }
}
