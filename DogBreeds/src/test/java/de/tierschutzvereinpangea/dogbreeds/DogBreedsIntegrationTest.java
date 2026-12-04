package de.tierschutzvereinpangea.dogbreeds;

import de.tierschutzvereinpangea.dogbreeds.protocol.DogBreedsRequest;
import de.tierschutzvereinpangea.dogbreeds.protocol.DogBreedsResponse;
import de.tierschutzvereinpangea.dogbreeds.rest.DogBreedsRestServer;

import com.sun.net.httpserver.HttpServer;
import javax.imageio.ImageIO;
import java.awt.Color;
import java.awt.image.BufferedImage;
import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.ByteArrayOutputStream;
import java.io.InputStreamReader;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.io.OutputStreamWriter;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Base64;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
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

        try (DogBreedsControler controller = new DogBreedsControler(base, 0);
             DogBreedsRestServer rest = new DogBreedsRestServer(controller.getService(), 0)) {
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

            rest.start();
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
                checkImage(send(writer, reader, "THUMBNAIL_IMAGE 0 beagle"));
                checkImage(send(writer, reader, "PRIMARY_IMAGE beagle"));
                check(send(writer, reader, "THUMBNAIL_IMAGE 99 beagle").contains("\"ok\":false"),
                        "Ungueltiger Bildindex wurde nicht abgewiesen");
                check(send(writer, reader, "PRIMARY unknown").contains("\"ok\":false"), "Fehlerantwort fehlt");
                try (Socket second = new Socket("127.0.0.1", controller.getPort());
                     BufferedReader secondReader = new BufferedReader(new InputStreamReader(
                             second.getInputStream(), StandardCharsets.UTF_8));
                     BufferedWriter secondWriter = new BufferedWriter(new OutputStreamWriter(
                             second.getOutputStream(), StandardCharsets.UTF_8))) {
                    check(send(secondWriter, secondReader, "LIST").contains("\"beagle\""),
                            "Zweite gleichzeitige Verbindung wurde nicht bedient");
                    send(secondWriter, secondReader, "QUIT");
                }
                send(writer, reader, "QUIT");
            }
            testObjectApi(controller.getPort());
            testRestApi(rest.getPort());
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

    private static void testRestApi(int port) throws Exception {
        String base = "http://127.0.0.1:" + port + "/api/breeds";
        try (HttpClient client = HttpClient.newHttpClient()) {
            HttpResponse<byte[]> list = get(client, base);
            check(list.statusCode() == 200 && body(list).contains("\"beagle\""),
                    "REST-Liste fehlgeschlagen");
            check(list.headers().firstValue("Content-Type").orElse("").startsWith("application/json"),
                    "REST-Liste ist kein JSON");
            check(body(get(client, base + "?q=BULL")).contains("\"bulldog\""),
                    "REST-Suche fehlgeschlagen");
            check(body(get(client, base + "/BEAGLE")).contains("\"images\":2"),
                    "REST-Rassendetails fehlgeschlagen");
            check(body(get(client, base + "/beagle/primary")).contains("\"path\""),
                    "REST-Originalpfad fehlgeschlagen");
            check(body(get(client, base + "/beagle/thumbnails")).contains("\"paths\""),
                    "REST-Thumbnails fehlgeschlagen");
            HttpResponse<byte[]> thumbnail = get(client, base + "/beagle/thumbnails/0/image");
            check(thumbnail.statusCode() == 200 && thumbnail.headers().firstValue("Content-Type")
                    .orElse("").equals("image/jpeg"), "REST-Bildtyp fehlgeschlagen");
            check(ImageIO.read(new java.io.ByteArrayInputStream(thumbnail.body())) != null,
                    "REST-Thumbnail ist kein Bild");
            HttpResponse<byte[]> original = get(client, base + "/beagle/primary/image");
            check(original.statusCode() == 200 && ImageIO.read(
                    new java.io.ByteArrayInputStream(original.body())) != null,
                    "REST-Originalbild fehlgeschlagen");
            check(get(client, base + "/missing").statusCode() == 404,
                    "Fehlende Rasse muss HTTP 404 liefern");
            check(get(client, base + "/beagle/thumbnails/99/image").statusCode() == 404,
                    "Fehlender Thumbnail-Index muss HTTP 404 liefern");
            check(get(client, base + "?q=").statusCode() == 400,
                    "Leerer Suchbegriff muss HTTP 400 liefern");
            HttpRequest post = HttpRequest.newBuilder(URI.create(base))
                    .POST(HttpRequest.BodyPublishers.noBody()).build();
            check(client.send(post, HttpResponse.BodyHandlers.ofByteArray()).statusCode() == 405,
                    "POST muss HTTP 405 liefern");
        }
    }

    private static void testObjectApi(int port) throws Exception {
        try (Socket socket = new Socket("127.0.0.1", port)) {
            socket.getOutputStream().write("OBJECT\n".getBytes(StandardCharsets.UTF_8));
            socket.getOutputStream().flush();
            try (ObjectOutputStream output = new ObjectOutputStream(socket.getOutputStream())) {
                output.flush();
                try (ObjectInputStream input = new ObjectInputStream(socket.getInputStream())) {
                    check(sendObject(output, input, DogBreedsRequest.list()).breeds().contains("beagle"),
                            "ObjectStream-Liste fehlgeschlagen");
                    check(sendObject(output, input, DogBreedsRequest.search("BULL"))
                            .breeds().contains("bulldog"), "ObjectStream-Suche fehlgeschlagen");
                    check(sendObject(output, input, DogBreedsRequest.thumbnails("beagle"))
                            .paths().size() == 2, "ObjectStream-Thumbnail-Pfade fehlen");
                    DogBreedsResponse thumbnail = sendObject(output, input,
                            DogBreedsRequest.thumbnail("beagle", 0));
                    check(thumbnail.ok() && thumbnail.image() != null
                                    && "image/jpeg".equals(thumbnail.image().mediaType())
                                    && ImageIO.read(new java.io.ByteArrayInputStream(
                                            thumbnail.image().bytes())) != null,
                            "ObjectStream-Thumbnail-Bild fehlt");
                    DogBreedsResponse primary = sendObject(output, input,
                            DogBreedsRequest.primary("beagle"));
                    check(primary.ok() && primary.image() != null
                                    && ImageIO.read(new java.io.ByteArrayInputStream(
                                            primary.image().bytes())) != null,
                            "ObjectStream-Originalbild fehlt");
                    check(!sendObject(output, input, DogBreedsRequest.thumbnail("beagle", 99)).ok(),
                            "ObjectStream-Indexfehler fehlt");
                    check(sendObject(output, input, DogBreedsRequest.quit()).ok(),
                            "ObjectStream-QUIT fehlgeschlagen");
                }
            }
        }
    }

    private static DogBreedsResponse sendObject(ObjectOutputStream output, ObjectInputStream input,
                                                 DogBreedsRequest request) throws Exception {
        output.writeObject(request);
        output.flush();
        Object response = input.readObject();
        check(response instanceof DogBreedsResponse, "Ungueltige ObjectStream-Antwort");
        return (DogBreedsResponse) response;
    }

    private static HttpResponse<byte[]> get(HttpClient client, String url) throws Exception {
        return client.send(HttpRequest.newBuilder(URI.create(url)).GET().build(),
                HttpResponse.BodyHandlers.ofByteArray());
    }

    private static String body(HttpResponse<byte[]> response) {
        return new String(response.body(), StandardCharsets.UTF_8);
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

    private static void checkImage(String response) throws Exception {
        check(response.contains("\"ok\":true") && response.contains("\"mediaType\":\"image/"),
                "Bildantwort fehlt");
        Matcher data = Pattern.compile("\"data\":\"([^\"]+)\"").matcher(response);
        check(data.find(), "Bilddaten fehlen");
        byte[] bytes = Base64.getDecoder().decode(data.group(1));
        check(ImageIO.read(new java.io.ByteArrayInputStream(bytes)) != null,
                "Bilddaten konnten nicht dekodiert werden");
    }

    private static void check(boolean condition, String message) {
        if (!condition) {
            throw new AssertionError(message);
        }
    }
}
