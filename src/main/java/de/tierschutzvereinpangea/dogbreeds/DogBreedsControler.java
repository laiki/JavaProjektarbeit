package de.tierschutzvereinpangea.dogbreeds;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.logging.Level;
import java.util.logging.Logger;

/** Loads the dataset and serves a UTF-8, line-oriented TCP API. */
public final class DogBreedsControler implements AutoCloseable {
    private static final Logger LOG = Logger.getLogger(DogBreedsControler.class.getName());
    private final DogBreedsWrapper dogBreedsWrapper;
    private final ServerSocket serverSocket;
    private final ExecutorService clients = Executors.newVirtualThreadPerTaskExecutor();

    public DogBreedsControler(Path dataDirectory, int port) throws IOException {
        AppLogging.configure();
        try {
            dogBreedsWrapper = new DatasetStore(dataDirectory).load();
            serverSocket = new ServerSocket(port);
        } catch (IOException e) {
            LOG.log(Level.SEVERE, "DogBreeds konnte nicht initialisiert werden", e);
            throw e;
        }
    }

    public DogBreedsWrapper getDogBreedsWrapper() {
        return dogBreedsWrapper;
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
             BufferedReader reader = new BufferedReader(new InputStreamReader(
                     socket.getInputStream(), StandardCharsets.UTF_8));
             BufferedWriter writer = new BufferedWriter(new OutputStreamWriter(
                     socket.getOutputStream(), StandardCharsets.UTF_8))) {
            String request;
            while ((request = reader.readLine()) != null) {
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
            case "QUIT" -> "{\"ok\":true}";
            default -> error("Unbekannter Befehl: " + command);
        };
    }

    private DogBreed breed(String name) {
        DogBreed exact = dogBreedsWrapper.getBreed(name);
        if (exact != null) {
            return exact;
        }
        return dogBreedsWrapper.getBreeds().entrySet().stream()
                .filter(entry -> entry.getKey().equalsIgnoreCase(name))
                .map(Map.Entry::getValue).findFirst().orElse(null);
    }

    private List<String> names() {
        return dogBreedsWrapper.getBreeds().keySet().stream()
                .sorted(String.CASE_INSENSITIVE_ORDER).toList();
    }

    private List<String> search(String query) {
        String needle = query.toLowerCase(Locale.ROOT);
        return names().stream()
                .filter(name -> name.toLowerCase(Locale.ROOT).contains(needle)).toList();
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
                default -> throw new IllegalArgumentException("Unbekanntes Argument: " + args[i]);
            }
        }
        try (DogBreedsControler controller = new DogBreedsControler(dataDirectory, port)) {
            controller.serve();
        }
    }
}
