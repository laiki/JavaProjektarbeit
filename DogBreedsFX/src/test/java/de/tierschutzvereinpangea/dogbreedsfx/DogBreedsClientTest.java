package de.tierschutzvereinpangea.dogbreedsfx;

import org.junit.jupiter.api.Test;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class DogBreedsClientTest {
    @Test
    void parsesJsonAndFetchesImagesOverSeparateConnections() throws Exception {
        try (ServerSocket server = new ServerSocket(0)) {
            Thread backend = Thread.ofVirtual().start(() -> {
                for (int i = 0; i < 5; i++) {
                    try (Socket socket = server.accept();
                         BufferedReader reader = new BufferedReader(new InputStreamReader(
                                 socket.getInputStream(), StandardCharsets.UTF_8));
                         BufferedWriter writer = new BufferedWriter(new OutputStreamWriter(
                                 socket.getOutputStream(), StandardCharsets.UTF_8))) {
                        String command = reader.readLine();
                        String response = switch (command) {
                            case "LIST" -> "{\"ok\":true,\"breeds\":[\"beagle\",\"bulldog\"]}";
                            case "SEARCH bea" -> "{\"ok\":true,\"breeds\":[\"beagle\"]}";
                            case "THUMBNAILS beagle" -> "{\"ok\":true,\"paths\":[\"/data/thumb.jpg\"]}";
                            case "THUMBNAIL_IMAGE 0 beagle" ->
                                    "{\"ok\":true,\"path\":\"/data/thumb.jpg\","
                                            + "\"mediaType\":\"image/jpeg\",\"data\":\"AQID\"}";
                            case "PRIMARY_IMAGE unknown" ->
                                    "{\"ok\":false,\"error\":\"Rasse nicht gefunden\"}";
                            default -> throw new AssertionError("Unerwarteter Befehl: " + command);
                        };
                        writer.write(response);
                        writer.newLine();
                        writer.flush();
                    } catch (IOException e) {
                        throw new RuntimeException(e);
                    }
                }
            });

            DogBreedsClient client = new DogBreedsClient("localhost", server.getLocalPort());
            assertEquals(2, client.listBreeds().size());
            assertEquals("beagle", client.searchBreeds("bea").getFirst());
            assertEquals("/data/thumb.jpg", client.thumbnails("beagle").getFirst());
            DogBreedsClient.ImageData image = client.thumbnailImage("beagle", 0);
            assertEquals("image/jpeg", image.mediaType());
            assertArrayEquals(new byte[] {1, 2, 3}, image.bytes());
            assertEquals("Rasse nicht gefunden",
                    assertThrows(IOException.class, () -> client.primaryImage("unknown")).getMessage());
            backend.join();
        }
    }
}
