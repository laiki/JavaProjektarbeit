package de.tierschutzvereinpangea.dogvision.gui;

import javafx.application.Platform;

import javax.sql.ConnectionEvent;
import java.io.*;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;

/**
 * Thread Klasse die für die Kommunikation über die Socket-Verbindung genutzt wird.
 * Über eine Queue empfängt dieser Thread die zu versendenden Kommandos.
 * Er implementiert auch einen heartbeat mechanismus um im 2 Sekundentakt festzustellen, ob die Socketverbindung noch aktiv ist.
 */
public class DogBreedClientSocketThread extends Thread {
    private ConnectionEvents connectionEventListener;
    private Socket socket;
    private static final String END_RESPONSE = "\u001E";
    /**
     * markiert das Ende einer Nachrichtenübertragung und ist das nicht druckbares Zeichen (Record Separator)
     */
    private final BlockingQueue<String> commands = new LinkedBlockingQueue<>();


    @Override
    public void run() {
        try {
            socket.connect(new InetSocketAddress("localhost", 12345));
            socket.setSoTimeout(300);
            OutputStream stream = socket.getOutputStream();
            OutputStreamWriter streamWriter = new OutputStreamWriter(stream, StandardCharsets.UTF_8);
            BufferedWriter writer = new BufferedWriter(streamWriter);
            BufferedReader reader = new BufferedReader(new InputStreamReader(socket.getInputStream(), StandardCharsets.UTF_8));

            connectionEventListener.connectionEstablished();
            String freshConnectionString;
            while ((freshConnectionString = reader.readLine()) != null && !freshConnectionString.equals(END_RESPONSE)) {
                // erst einmal allen Text der unaufgefordert nach Verbindungseingang gelesen wird verwerfen
            }

            String cmd;
            try {
                while (true) {
                    while ((cmd = commands.poll(2, TimeUnit.SECONDS)) == null) {
                        writer.write("ping");
                        writer.newLine();
                        writer.flush();

                        String pong = "";
                        boolean pongReceived = false;
                        // um in der GUI den Status der Verbindung korrekt darzustellen,
                        // ist es notwendig aus der while(true) Schleife herauszukommen.
                        // Das Lesen von einer geschlossenen Verbindung wirft eine IOException
                        // wodurch die Endlosschleife beendet wird und der Status an die GUI weitergegeben wird
                        while ((pong = reader.readLine()) != null && !pong.equals(END_RESPONSE)) {
                            if (!pongReceived && pong.equals("pong")) {
                                pongReceived = true;
                            }
                            if(pongReceived){
                                if(pong.startsWith("Wähle eine Kommando:")){
                                    break;
                                }
                            }
                        }
                    }

                    writer.write(cmd);
                    writer.newLine();
                    writer.flush();

                    String line;
                    while ((line = reader.readLine()) != null && !line.equals(END_RESPONSE)) {
                        if (!line.startsWith("Wähle ein Kommando:") && 0 < line.length()) {
                            connectionEventListener.responseReceived(line, cmd);
                        }
                    }
                }
            } catch (InterruptedException except) {
                System.err.println(except.getMessage());
            }
            System.err.println("connection lost");

        } catch (IOException except) {
            System.err.println("connection closed");
        } finally {
            Platform.runLater(() -> {
                socket = null;
                connectionEventListener.connectionEnded();
            });
        }
    }

    public void sendCommand(String command) {
        commands.offer(command);
    }

    public void disconnect() {
        if (null == socket) {
            return;
        }
        try {
            socket.close();
        } catch (IOException except) {
            System.err.println("error on closing connection");
            connectionEventListener.connectionEnded();
        }
        return;
    }

    public DogBreedClientSocketThread(ConnectionEvents listener) {
        connectionEventListener = listener;
        socket = new Socket();

    }
}
