package de.tierschutzvereinpangea.dogbreedsfx;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;

/** Client for the backend's one-command-per-line JSON socket protocol. */
public final class DogBreedsClient {
    private static final ObjectMapper JSON = new ObjectMapper();
    private final String host;
    private final int port;

    public DogBreedsClient(String host, int port) {
        if (host == null || host.isBlank() || host.contains("\n") || host.contains("\r")) {
            throw new IllegalArgumentException("Host fehlt oder ist ungueltig");
        }
        if (port < 1 || port > 65535) {
            throw new IllegalArgumentException("Port muss zwischen 1 und 65535 liegen");
        }
        this.host = host.trim();
        this.port = port;
    }

    public List<String> listBreeds() throws IOException {
        return strings(request("LIST"), "breeds");
    }

    public List<String> searchBreeds(String query) throws IOException {
        if (query == null || query.isBlank()) return listBreeds();
        return strings(request("SEARCH " + argument(query)), "breeds");
    }

    public List<String> thumbnails(String breed) throws IOException {
        return strings(request("THUMBNAILS " + argument(breed)), "paths");
    }

    public ImageData thumbnailImage(String breed, int index) throws IOException {
        if (index < 0) throw new IllegalArgumentException("Index darf nicht negativ sein");
        return image(request("THUMBNAIL_IMAGE " + index + " " + argument(breed)));
    }

    public ImageData primaryImage(String breed) throws IOException {
        return image(request("PRIMARY_IMAGE " + argument(breed)));
    }

    private JsonNode request(String command) throws IOException {
        try (Socket socket = new Socket()) {
            socket.connect(new InetSocketAddress(host, port), 5000);
            socket.setSoTimeout(15000);
            BufferedWriter writer = new BufferedWriter(new OutputStreamWriter(
                    socket.getOutputStream(), StandardCharsets.UTF_8));
            BufferedReader reader = new BufferedReader(new InputStreamReader(
                    socket.getInputStream(), StandardCharsets.UTF_8));
            writer.write(command);
            writer.newLine();
            writer.flush();
            String line = reader.readLine();
            if (line == null) throw new IOException("Backend hat die Verbindung ohne Antwort geschlossen");
            JsonNode response = JSON.readTree(line);
            if (response == null || !response.path("ok").isBoolean()) {
                throw new IOException("Ungueltige JSON-Antwort des Backends");
            }
            if (!response.path("ok").booleanValue()) {
                throw new IOException(response.path("error").asText("Unbekannter Backend-Fehler"));
            }
            return response;
        }
    }

    private static List<String> strings(JsonNode response, String key) throws IOException {
        JsonNode values = response.path(key);
        if (!values.isArray()) throw new IOException("Antwort enthaelt kein Feld " + key);
        List<String> result = new ArrayList<>();
        for (JsonNode value : values) {
            if (!value.isTextual()) throw new IOException("Ungueltiger Eintrag in " + key);
            result.add(value.textValue());
        }
        return result;
    }

    private static ImageData image(JsonNode response) throws IOException {
        JsonNode path = response.path("path");
        JsonNode mediaType = response.path("mediaType");
        JsonNode data = response.path("data");
        if (!path.isTextual() || !mediaType.isTextual() || !data.isTextual()) {
            throw new IOException("Bildantwort ist unvollstaendig");
        }
        try {
            return new ImageData(path.textValue(), mediaType.textValue(),
                    Base64.getDecoder().decode(data.textValue()));
        } catch (IllegalArgumentException e) {
            throw new IOException("Bildantwort enthaelt ungueltige Base64-Daten", e);
        }
    }

    private static String argument(String value) {
        if (value == null || value.isBlank() || value.contains("\n") || value.contains("\r")) {
            throw new IllegalArgumentException("Rassenname oder Suchbegriff ist ungueltig");
        }
        return value.trim();
    }

    public record ImageData(String path, String mediaType, byte[] bytes) { }
}
