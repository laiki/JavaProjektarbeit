package de.tierschutzvereinpangea.dogvision.gui;

import javafx.application.Platform;

import javax.sql.ConnectionEvent;
import java.io.*;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;

public class DogBreedClientSocketThread extends Thread{
    private ConnectionEvents connectionEventListener;
    private Socket socket;
    private static final String END_RESPONSE = "\u001E"; /** markiert das Ende einer Nachrichtenübertragung und ist das nicht druckbares Zeichen (Record Separator) */
    private final BlockingQueue<String> commands = new LinkedBlockingQueue<>();



    @Override
    public void run(){
        try{
            socket.connect(new InetSocketAddress("localhost", 12345));
            OutputStream stream = socket.getOutputStream();
            OutputStreamWriter streamWriter = new OutputStreamWriter(stream, StandardCharsets.UTF_8);
            BufferedWriter writer = new BufferedWriter(streamWriter);
            BufferedReader reader = new BufferedReader(new InputStreamReader(socket.getInputStream(), StandardCharsets.UTF_8));

            connectionEventListener.connectionEstablished();
            String freshConnectionString;
            while( (freshConnectionString = reader.readLine()) != null && !freshConnectionString.equals(END_RESPONSE) ){
                // erst einmal allen Text der unaufgefordert nach Verbindungseingang gelesen wird verwerfen
            }

            String cmd;
            try {
                while(true) {
                    while ( (cmd = commands.poll(500, TimeUnit.MILLISECONDS)) == null ) { }
                    writer.write(cmd);
                    writer.newLine();
                    writer.flush();

                    String line;
                    while( (line = reader.readLine()) != null && !line.equals(END_RESPONSE) ){
                        if( !line.startsWith("Wähle ein Kommando:") && 0 < line.length()) {
                            connectionEventListener.responseReceived(line, cmd);
                        }
                    }
                }
            }catch(InterruptedException except){
                System.err.println(except.getMessage());
            }

        }catch(IOException except){
            System.err.println("connection error");
        }finally{
            Platform.runLater( () -> {
                socket = null;
                connectionEventListener.connectionEnded();
            });
        }
    }

    public void sendCommand(String command){
        commands.offer(command);
    }

    public void disconnect(){
        if( null == socket ){
            return;
        }
        try{
            socket.close();
        }catch(IOException except){
            System.err.println("error on closing connection");
            connectionEventListener.connectionEnded();
        }
        return;
    }

    public DogBreedClientSocketThread(ConnectionEvents listener){
        connectionEventListener = listener;
        socket = new Socket();

    }
}
