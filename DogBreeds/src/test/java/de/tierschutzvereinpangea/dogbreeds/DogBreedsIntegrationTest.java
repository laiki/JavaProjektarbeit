package de.tierschutzvereinpangea.dogbreeds;

import com.sun.net.httpserver.HttpServer;
import javax.imageio.ImageIO;
import java.awt.Color;
import java.awt.image.BufferedImage;
import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.ByteArrayOutputStream;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

/** Run with java after compiling src/main/java and src/test/java. */
public final class DogBreedsIntegrationTest {
    public static void main(String[] args) throws Exception {
        Path base = Files.createTempDirectory("dogbreeds-test-");
        Path beagle = base.resolve("images/low-resolution/n001-beagle");
        Path bulldog = base.resolve("images/low-resolution/n002-bulldog");
        Files.createDirectories(beagle.resolve("nested"));
        Files.createDirectories(bulldog);
        createImage(beagle.resolve("z.jpg"), 400, 200);
        createImage(beagle.resolve("nested/a.png"), 80, 60);
        createImage(bulldog.resolve("b.jpg"), 240, 240);

        try (DogBreedsControler controller = new DogBreedsControler(base, 0)) {
            DogBreed breed = controller.getDogBreedsWrapper().getBreed("beagle");
            check(breed != null, "Beagle fehlt");
            check(breed.getImagePaths().length == 2, "Bildpfade fehlen");
            check(breed.getPrimary() != null, "Primary fehlt");
            String[] thumbnails = breed.getSortedThumbnails();
            check(thumbnails.length == 2, "Thumbnails fehlen");
            check(Arrays.stream(thumbnails).anyMatch(path -> path.contains("nested")),
                    "Unterverzeichnis wurde nicht uebernommen");
            check(Arrays.equals(thumbnails, Arrays.stream(thumbnails).sorted().toArray(String[]::new)),
                    "Thumbnails sind nicht sortiert");
            for (String thumbnail : thumbnails) {
                BufferedImage image = ImageIO.read(Path.of(thumbnail).toFile());
                check(image != null && image.getWidth() <= 160 && image.getHeight() <= 160,
                        "Ungueltige Thumbnail-Groesse");
            }
            check(Files.isRegularFile(base.resolve("TsinghuaDogs.Dataset")), "Cache fehlt");

            Thread server = Thread.ofVirtual().start(() -> {
                try {
                    controller.serve();
                } catch (Exception e) {
                    throw new RuntimeException(e);
                }
            });
            try (Socket socket = new Socket("127.0.0.1", controller.getPort());
                 BufferedReader reader = new BufferedReader(new InputStreamReader(
                         socket.getInputStream(), StandardCharsets.UTF_8));
                 BufferedWriter writer = new BufferedWriter(new OutputStreamWriter(
                         socket.getOutputStream(), StandardCharsets.UTF_8))) {
                check(send(writer, reader, "LIST").contains("\"beagle\""), "LIST fehlgeschlagen");
                check(send(writer, reader, "SEARCH BULL").contains("\"bulldog\""), "SEARCH fehlgeschlagen");
                check(send(writer, reader, "PRIMARY beagle").contains("\"path\""), "PRIMARY fehlgeschlagen");
                check(send(writer, reader, "THUMBNAILS beagle").contains("\"paths\""), "THUMBNAILS fehlgeschlagen");
                check(send(writer, reader, "PRIMARY unknown").contains("\"ok\":false"), "Fehlerantwort fehlt");
                send(writer, reader, "QUIT");
            }
            controller.close();
            server.join();
        }

        try (DogBreedsControler restarted = new DogBreedsControler(base, 0)) {
            check(restarted.getDogBreedsWrapper().getBreed("beagle") != null,
                    "Cache wurde nicht geladen");
        }
        Files.writeString(base.resolve("TsinghuaDogs.Dataset"), "veralteter Cache");
        try (DogBreedsControler rebuilt = new DogBreedsControler(base, 0)) {
            check(rebuilt.getDogBreedsWrapper().getBreed("beagle") != null,
                    "Veralteter Cache wurde nicht neu aufgebaut");
        }
        testArchiveDownload();
        System.out.println("DogBreedsIntegrationTest: OK");
    }

    private static void testArchiveDownload() throws Exception {
        ByteArrayOutputStream imageBytes = new ByteArrayOutputStream();
        BufferedImage image = new BufferedImage(200, 100, BufferedImage.TYPE_INT_RGB);
        check(ImageIO.write(image, "jpg", imageBytes), "Testbild konnte nicht geschrieben werden");
        ByteArrayOutputStream archiveBytes = new ByteArrayOutputStream();
        try (ZipOutputStream zip = new ZipOutputStream(archiveBytes)) {
            zip.putNextEntry(new ZipEntry("images/low-resolution/n003-collie/c.jpg"));
            zip.write(imageBytes.toByteArray());
            zip.closeEntry();
        }

        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/archive", exchange -> {
            byte[] data = archiveBytes.toByteArray();
            exchange.sendResponseHeaders(200, data.length);
            try (var body = exchange.getResponseBody()) {
                body.write(data);
            }
        });
        server.start();
        try {
            Path base = Files.createTempDirectory("dogbreeds-archive-test-");
            var uri = java.net.URI.create("http://127.0.0.1:" + server.getAddress().getPort() + "/archive");
            DogBreedsWrapper wrapper = new DatasetStore(base, uri).load();
            check(wrapper.getBreed("collie") != null, "Archiv wurde nicht indiziert");
            check(wrapper.getBreed("collie").getSortedThumbnails().length == 1,
                    "Thumbnail aus Archiv fehlt");
            check(Files.isRegularFile(base.resolve("images/low-resolution/n003-collie/c.jpg")),
                    "Archiv wurde nicht entpackt");
        } finally {
            server.stop(0);
        }
    }

    private static String send(BufferedWriter writer, BufferedReader reader, String request)
            throws Exception {
        writer.write(request);
        writer.newLine();
        writer.flush();
        return reader.readLine();
    }

    private static void createImage(Path path, int width, int height) throws Exception {
        BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
        image.setRGB(0, 0, Color.ORANGE.getRGB());
        String format = path.toString().endsWith(".png") ? "png" : "jpg";
        check(ImageIO.write(image, format, path.toFile()), "Bild konnte nicht geschrieben werden");
    }

    private static void check(boolean condition, String message) {
        if (!condition) {
            throw new AssertionError(message);
        }
    }
}
