package de.tierschutzvereinpangea.dogbreeds.rest;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import de.tierschutzvereinpangea.dogbreeds.DogBreed;
import de.tierschutzvereinpangea.dogbreeds.service.DogBreedsService;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Locale;
import java.util.Objects;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.logging.Level;
import java.util.logging.Logger;

/** REST API served alongside the line-oriented socket API. */
public final class DogBreedsRestServer implements AutoCloseable {
    private static final Logger LOG = Logger.getLogger(DogBreedsRestServer.class.getName());
    private static final String BREEDS_PATH = "/api/breeds";
    private final DogBreedsService service;
    private final HttpServer server;
    private final ExecutorService requests = Executors.newVirtualThreadPerTaskExecutor();

    public DogBreedsRestServer(DogBreedsService service, int port) throws IOException {
        this.service = Objects.requireNonNull(service, "service");
        server = HttpServer.create(new InetSocketAddress(port), 0);
        server.setExecutor(requests);
        server.createContext("/api", this::handle);
    }

    public int getPort() {
        return server.getAddress().getPort();
    }

    public void start() {
        server.start();
        LOG.info(() -> "DogBreeds-REST-API lauscht auf Port " + getPort());
    }

    private void handle(HttpExchange exchange) throws IOException {
        try (exchange) {
            if (!"GET".equals(exchange.getRequestMethod())) {
                exchange.getResponseHeaders().set("Allow", "GET");
                sendJson(exchange, 405, RestJson.error("Nur GET ist erlaubt"));
                return;
            }
            try {
                route(exchange);
            } catch (IllegalArgumentException e) {
                sendJson(exchange, 400, RestJson.error("Ungueltige URL: " + e.getMessage()));
            } catch (IOException e) {
                LOG.log(Level.WARNING, "REST-Anfrage fehlgeschlagen", e);
                sendJson(exchange, 500, RestJson.error("Bild konnte nicht gelesen werden"));
            }
        }
    }

    private void route(HttpExchange exchange) throws IOException {
        String path = exchange.getRequestURI().getRawPath();
        if (BREEDS_PATH.equals(path)) {
            String query = queryParameter(exchange.getRequestURI().getRawQuery(), "q");
            if (query == null) {
                sendJson(exchange, 200, RestJson.array("breeds", service.listBreeds()));
            } else if (query.isBlank()) {
                sendJson(exchange, 400, RestJson.error("Suchbegriff fehlt"));
            } else {
                sendJson(exchange, 200, RestJson.array("breeds", service.searchBreeds(query)));
            }
            return;
        }
        if (!path.startsWith(BREEDS_PATH + "/")) {
            sendJson(exchange, 404, RestJson.error("Endpunkt nicht gefunden"));
            return;
        }

        String[] parts = path.substring(BREEDS_PATH.length() + 1).split("/", -1);
        String name = decodePathSegment(parts[0]);
        if (name.isBlank() || name.contains("/")) {
            sendJson(exchange, 400, RestJson.error("Ungueltiger Rassenname"));
            return;
        }
        DogBreed breed = service.findBreed(name);
        if (breed == null) {
            sendJson(exchange, 404, RestJson.error("Rasse nicht gefunden: " + name));
            return;
        }
        if (parts.length == 1) {
            sendJson(exchange, 200, RestJson.breed(breed.getName(),
                    breed.getImagePaths().length, breed.getThumbnailPaths().length));
        } else if (parts.length == 2 && "primary".equals(parts[1])) {
            String primary = breed.getPrimary();
            if (primary == null) sendJson(exchange, 404, RestJson.error("Keine Bilder fuer Rasse: " + name));
            else sendJson(exchange, 200, RestJson.path(primary));
        } else if (parts.length == 3 && "primary".equals(parts[1]) && "image".equals(parts[2])) {
            String primary = breed.getPrimary();
            if (primary == null) sendJson(exchange, 404, RestJson.error("Keine Bilder fuer Rasse: " + name));
            else sendImage(exchange, primary, mediaType(primary));
        } else if (parts.length == 2 && "thumbnails".equals(parts[1])) {
            sendJson(exchange, 200, RestJson.array("paths", Arrays.asList(breed.getSortedThumbnails())));
        } else if (parts.length == 4 && "thumbnails".equals(parts[1]) && "image".equals(parts[3])) {
            int index;
            try {
                index = Integer.parseInt(parts[2]);
            } catch (NumberFormatException e) {
                sendJson(exchange, 400, RestJson.error("Ungueltiger Thumbnail-Index: " + parts[2]));
                return;
            }
            String[] thumbnails = breed.getSortedThumbnails();
            if (index < 0 || index >= thumbnails.length) {
                sendJson(exchange, 404, RestJson.error("Thumbnail-Index ausserhalb des Bereichs: " + index));
            } else {
                sendImage(exchange, thumbnails[index], "image/jpeg");
            }
        } else {
            sendJson(exchange, 404, RestJson.error("Endpunkt nicht gefunden"));
        }
    }

    private static String queryParameter(String rawQuery, String key) {
        if (rawQuery == null) return null;
        for (String part : rawQuery.split("&")) {
            String[] pair = part.split("=", 2);
            if (key.equals(decode(pair[0]))) {
                return pair.length == 1 ? "" : decode(pair[1]);
            }
        }
        return null;
    }

    private static String decode(String encoded) {
        return URLDecoder.decode(encoded, StandardCharsets.UTF_8);
    }

    private static String decodePathSegment(String encoded) {
        // URLDecoder treats '+' as a space, while it is a literal character in a path.
        return decode(encoded.replace("+", "%2B"));
    }

    private static void sendJson(HttpExchange exchange, int status, String json) throws IOException {
        send(exchange, status, "application/json; charset=utf-8", json.getBytes(StandardCharsets.UTF_8));
    }

    private void sendImage(HttpExchange exchange, String imagePath, String mediaType)
            throws IOException {
        try {
            DogBreedsService.ImageData image = service.readImage(imagePath, mediaType);
            send(exchange, 200, image.mediaType(), image.bytes());
        } catch (DogBreedsService.ImageTooLargeException e) {
            sendJson(exchange, 413, RestJson.error(e.getMessage()));
        }
    }

    private static void send(HttpExchange exchange, int status, String contentType, byte[] bytes)
            throws IOException {
        exchange.getResponseHeaders().set("Content-Type", contentType);
        exchange.getResponseHeaders().set("Cache-Control", "no-store");
        exchange.sendResponseHeaders(status, bytes.length);
        exchange.getResponseBody().write(bytes);
    }

    private static String mediaType(String path) {
        String lower = path.toLowerCase(Locale.ROOT);
        if (lower.endsWith(".png")) return "image/png";
        if (lower.endsWith(".gif")) return "image/gif";
        if (lower.endsWith(".bmp")) return "image/bmp";
        return "image/jpeg";
    }

    @Override
    public void close() {
        server.stop(0);
        requests.shutdownNow();
        LOG.info("DogBreeds-REST-API beendet");
    }
}
