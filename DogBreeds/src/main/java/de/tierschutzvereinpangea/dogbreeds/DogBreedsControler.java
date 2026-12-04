package de.tierschutzvereinpangea.dogbreeds;

import de.tierschutzvereinpangea.dogbreeds.dao.FileDogBreedDao;
import de.tierschutzvereinpangea.dogbreeds.protocol.DogBreedsImage;
import de.tierschutzvereinpangea.dogbreeds.protocol.DogBreedsRequest;
import de.tierschutzvereinpangea.dogbreeds.protocol.DogBreedsResponse;
import de.tierschutzvereinpangea.dogbreeds.rest.DogBreedsRestServer;
import de.tierschutzvereinpangea.dogbreeds.service.DogBreedsService;

import java.io.BufferedInputStream;
import java.io.BufferedWriter;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.ObjectInputFilter;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.io.OutputStreamWriter;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Base64;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.logging.Level;
import java.util.logging.Logger;

/** Loads the dataset and serves a UTF-8, line-oriented TCP API. */
public final class DogBreedsControler implements AutoCloseable {
    private static final Logger LOG = Logger.getLogger(DogBreedsControler.class.getName());
    private final DogBreedsWrapper dogBreedsWrapper;
    private final DogBreedsService service;
    private final ServerSocket serverSocket;
    private final ExecutorService clients = Executors.newVirtualThreadPerTaskExecutor();

    public DogBreedsControler(Path dataDirectory, int port) throws IOException {
        AppLogging.configure();
        try {
            FileDogBreedDao dao = new FileDogBreedDao(dataDirectory);
            dogBreedsWrapper = dao.getIndex();
            service = new DogBreedsService(dao);
            serverSocket = new ServerSocket(port);
        } catch (IOException e) {
            LOG.log(Level.SEVERE, "DogBreeds konnte nicht initialisiert werden", e);
            throw e;
        }
    }

    public DogBreedsWrapper getDogBreedsWrapper() {
        return dogBreedsWrapper;
    }

    public DogBreedsService getService() {
        return service;
    }

    public int getPort() {
        return serverSocket.getLocalPort();
    }

    /** Blocks until close() is called or the server encounters an error. */
    public void serve() throws IOException {
        LOG.info(() -> "DogBreeds-Server lauscht auf Port " + getPort() + "; "
                + dogBreedsWrapper.getBreeds().size() + " Rassen geladen");
        while (!serverSocket.isClosed()) {
            try {
                Socket socket = serverSocket.accept();
                LOG.fine(() -> "Client verbunden: " + socket.getRemoteSocketAddress());
                clients.submit(() -> handle(socket));
            } catch (IOException e) {
                if (!serverSocket.isClosed()) {
                    LOG.log(Level.SEVERE, "Socket-Server fehlgeschlagen", e);
                    throw e;
                }
            }
        }
    }

    private void handle(Socket socket) {
        try (socket;
             BufferedInputStream input = new BufferedInputStream(socket.getInputStream());
             BufferedWriter writer = new BufferedWriter(new OutputStreamWriter(
                     socket.getOutputStream(), StandardCharsets.UTF_8))) {
            String request;
            boolean firstRequest = true;
            while ((request = readLine(input)) != null) {
                if (firstRequest && request.trim().equalsIgnoreCase("OBJECT")) {
                    handleObjects(socket, input);
                    return;
                }
                firstRequest = false;
                String response = process(request);
                writer.write(response);
                writer.newLine();
                writer.flush();
                if (request.trim().equalsIgnoreCase("QUIT")) {
                    break;
                }
            }
        } catch (IOException e) {
            LOG.log(Level.FINE, "Clientverbindung beendet: " + socket.getRemoteSocketAddress(), e);
        }
    }

    private static String readLine(InputStream input) throws IOException {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        int next;
        while ((next = input.read()) != -1 && next != '\n') {
            if (bytes.size() >= 8192) throw new IOException("Socket-Befehl ist zu lang");
            bytes.write(next);
        }
        if (next == -1 && bytes.size() == 0) return null;
        byte[] line = bytes.toByteArray();
        int length = line.length > 0 && line[line.length - 1] == '\r' ? line.length - 1 : line.length;
        return new String(line, 0, length, StandardCharsets.UTF_8);
    }

    private void handleObjects(Socket socket, InputStream socketInput) throws IOException {
        // Both peers write and flush the stream header before opening ObjectInputStream.
        try (ObjectOutputStream output = new ObjectOutputStream(socket.getOutputStream())) {
            output.flush();
            try (ObjectInputStream input = new ObjectInputStream(socketInput)) {
                input.setObjectInputFilter(info -> {
                    if (info.depth() > 5 || info.references() > 10_000
                            || info.streamBytes() > 1_048_576 || info.arrayLength() >= 0) {
                        return ObjectInputFilter.Status.REJECTED;
                    }
                    Class<?> type = info.serialClass();
                    if (type == null) return ObjectInputFilter.Status.UNDECIDED;
                    return type == DogBreedsRequest.class || type == DogBreedsRequest.Command.class
                            || type == String.class || type == Enum.class
                            ? ObjectInputFilter.Status.ALLOWED : ObjectInputFilter.Status.REJECTED;
                });
                while (true) {
                    Object object;
                    try {
                        object = input.readObject();
                    } catch (ClassNotFoundException e) {
                        throw new IOException("Unbekannte DTO-Klasse", e);
                    }
                    DogBreedsResponse response = object instanceof DogBreedsRequest request
                            ? processObject(request) : DogBreedsResponse.error("DogBreedsRequest erwartet");
                    output.writeObject(response);
                    output.flush();
                    output.reset();
                    if (object instanceof DogBreedsRequest request
                            && request.command() == DogBreedsRequest.Command.QUIT) {
                        break;
                    }
                }
            }
        }
    }

    private DogBreedsResponse processObject(DogBreedsRequest request) {
        String argument = request.argument() == null ? "" : request.argument().trim();
        return switch (request.command()) {
            case LIST -> DogBreedsResponse.breeds(names());
            case SEARCH -> argument.isEmpty()
                    ? DogBreedsResponse.error("Suchbegriff fehlt")
                    : DogBreedsResponse.breeds(search(argument));
            case PRIMARY -> {
                DogBreed breed = breed(argument);
                if (argument.isEmpty()) yield DogBreedsResponse.error("Rassenname fehlt");
                if (breed == null) yield DogBreedsResponse.error("Rasse nicht gefunden: " + argument);
                String path = breed.getPrimary();
                yield path == null ? DogBreedsResponse.error("Keine Bilder fuer Rasse: " + argument)
                        : imageObject(path, imageType(path));
            }
            case THUMBNAILS -> {
                DogBreed breed = breed(argument);
                if (argument.isEmpty()) yield DogBreedsResponse.error("Rassenname fehlt");
                yield breed == null ? DogBreedsResponse.error("Rasse nicht gefunden: " + argument)
                        : DogBreedsResponse.paths(Arrays.asList(breed.getSortedThumbnails()));
            }
            case THUMBNAIL -> {
                DogBreed breed = breed(argument);
                if (argument.isEmpty()) yield DogBreedsResponse.error("Rassenname fehlt");
                if (breed == null) yield DogBreedsResponse.error("Rasse nicht gefunden: " + argument);
                String[] paths = breed.getSortedThumbnails();
                yield request.index() < 0 || request.index() >= paths.length
                        ? DogBreedsResponse.error("Thumbnail-Index ausserhalb des Bereichs: " + request.index())
                        : imageObject(paths[request.index()], "image/jpeg");
            }
            case QUIT -> DogBreedsResponse.success();
        };
    }

    private DogBreedsResponse imageObject(String imagePath, String mediaType) {
        try {
            DogBreedsService.ImageData data = service.readImage(imagePath, mediaType);
            return DogBreedsResponse.image(new DogBreedsImage(
                    data.path(), data.mediaType(), data.bytes()));
        } catch (IOException e) {
            LOG.log(Level.WARNING, "Bild konnte nicht gelesen werden: " + imagePath, e);
            return DogBreedsResponse.error("Bild konnte nicht gelesen werden: " + imagePath);
        }
    }

    private String process(String request) {
        String trimmed = request.trim();
        int separator = trimmed.indexOf(' ');
        String command = (separator < 0 ? trimmed : trimmed.substring(0, separator))
                .toUpperCase(Locale.ROOT);
        String argument = separator < 0 ? "" : trimmed.substring(separator + 1).trim();
        LOG.fine(() -> "Socket-Befehl: " + command);

        return switch (command) {
            case "LIST" -> argument.isEmpty()
                    ? successArray("breeds", names()) : error("LIST erwartet keine Argumente");
            case "SEARCH" -> argument.isEmpty()
                    ? error("Suchbegriff fehlt") : successArray("breeds", search(argument));
            case "PRIMARY" -> {
                DogBreed breed = breed(argument);
                if (argument.isEmpty()) {
                    yield error("Rassenname fehlt");
                }
                if (breed == null) {
                    yield error("Rasse nicht gefunden: " + argument);
                }
                String primary = breed.getPrimary();
                yield primary == null ? error("Keine Bilder fuer Rasse: " + argument)
                        : "{\"ok\":true,\"path\":" + quote(primary) + "}";
            }
            case "THUMBNAILS" -> {
                DogBreed breed = breed(argument);
                if (argument.isEmpty()) {
                    yield error("Rassenname fehlt");
                }
                yield breed == null ? error("Rasse nicht gefunden: " + argument)
                        : successArray("paths", Arrays.asList(breed.getSortedThumbnails()));
            }
            case "THUMBNAIL_IMAGE" -> {
                int split = argument.indexOf(' ');
                if (split < 0) {
                    yield error("THUMBNAIL_IMAGE erwartet Index und Rassenname");
                }
                String indexText = argument.substring(0, split);
                String name = argument.substring(split + 1).trim();
                DogBreed breed = breed(name);
                if (breed == null) {
                    yield error("Rasse nicht gefunden: " + name);
                }
                int index;
                try {
                    index = Integer.parseInt(indexText);
                } catch (NumberFormatException e) {
                    yield error("Ungueltiger Thumbnail-Index: " + indexText);
                }
                String[] paths = breed.getSortedThumbnails();
                yield index < 0 || index >= paths.length
                        ? error("Thumbnail-Index ausserhalb des Bereichs: " + index)
                        : imageResponse(paths[index], "image/jpeg");
            }
            case "PRIMARY_IMAGE" -> {
                if (argument.isEmpty()) {
                    yield error("Rassenname fehlt");
                }
                DogBreed breed = breed(argument);
                if (breed == null) {
                    yield error("Rasse nicht gefunden: " + argument);
                }
                String path = breed.getPrimary();
                yield path == null ? error("Keine Bilder fuer Rasse: " + argument)
                        : imageResponse(path, imageType(path));
            }
            case "QUIT" -> "{\"ok\":true}";
            default -> error("Unbekannter Befehl: " + command);
        };
    }

    private DogBreed breed(String name) {
        return service.findBreed(name);
    }

    private List<String> names() {
        return service.listBreeds();
    }

    private List<String> search(String query) {
        return service.searchBreeds(query);
    }

    private static String successArray(String key, List<String> values) {
        StringBuilder json = new StringBuilder("{\"ok\":true,\"")
                .append(key).append("\":[");
        for (int i = 0; i < values.size(); i++) {
            if (i > 0) {
                json.append(',');
            }
            json.append(quote(values.get(i)));
        }
        return json.append("]}").toString();
    }

    private static String error(String message) {
        return "{\"ok\":false,\"error\":" + quote(message) + "}";
    }

    private String imageResponse(String imagePath, String mediaType) {
        try {
            DogBreedsService.ImageData image = service.readImage(imagePath, mediaType);
            String data = Base64.getEncoder().encodeToString(image.bytes());
            return "{\"ok\":true,\"path\":" + quote(imagePath)
                    + ",\"mediaType\":" + quote(mediaType)
                    + ",\"data\":" + quote(data) + "}";
        } catch (IOException e) {
            LOG.log(Level.WARNING, "Bild konnte nicht gelesen werden: " + imagePath, e);
            return error("Bild konnte nicht gelesen werden: " + imagePath);
        }
    }

    private static String imageType(String path) {
        String lower = path.toLowerCase(Locale.ROOT);
        if (lower.endsWith(".png")) return "image/png";
        if (lower.endsWith(".gif")) return "image/gif";
        if (lower.endsWith(".bmp")) return "image/bmp";
        return "image/jpeg";
    }

    private static String quote(String value) {
        StringBuilder json = new StringBuilder("\"");
        for (int i = 0; i < value.length(); i++) {
            char character = value.charAt(i);
            switch (character) {
                case '"' -> json.append("\\\"");
                case '\\' -> json.append("\\\\");
                case '\n' -> json.append("\\n");
                case '\r' -> json.append("\\r");
                case '\t' -> json.append("\\t");
                default -> {
                    if (character < 0x20) {
                        json.append(String.format("\\u%04x", (int) character));
                    } else {
                        json.append(character);
                    }
                }
            }
        }
        return json.append('"').toString();
    }

    @Override
    public void close() throws IOException {
        if (serverSocket.isClosed()) {
            return;
        }
        serverSocket.close();
        clients.shutdownNow();
        LOG.info("DogBreeds-Server beendet");
    }

    public static void main(String[] args) throws IOException {
        Path dataDirectory = Path.of(".");
        int port = 8080;
        int restPort = 8081;
        for (int i = 0; i < args.length; i++) {
            switch (args[i]) {
                case "--data-dir" -> {
                    if (++i >= args.length) {
                        throw new IllegalArgumentException("Wert fuer --data-dir fehlt");
                    }
                    dataDirectory = Path.of(args[i]);
                }
                case "--port" -> {
                    if (++i >= args.length) {
                        throw new IllegalArgumentException("Wert fuer --port fehlt");
                    }
                    port = Integer.parseInt(args[i]);
                    if (port < 1 || port > 65535) {
                        throw new IllegalArgumentException("Port muss zwischen 1 und 65535 liegen");
                    }
                }
                case "--rest-port" -> {
                    if (++i >= args.length) {
                        throw new IllegalArgumentException("Wert fuer --rest-port fehlt");
                    }
                    restPort = Integer.parseInt(args[i]);
                    if (restPort < 1 || restPort > 65535) {
                        throw new IllegalArgumentException("REST-Port muss zwischen 1 und 65535 liegen");
                    }
                }
                default -> throw new IllegalArgumentException("Unbekanntes Argument: " + args[i]);
            }
        }
        try (DogBreedsControler controller = new DogBreedsControler(dataDirectory, port);
             DogBreedsRestServer rest = new DogBreedsRestServer(controller.getService(), restPort)) {
            rest.start();
            controller.serve();
        }
    }
}
