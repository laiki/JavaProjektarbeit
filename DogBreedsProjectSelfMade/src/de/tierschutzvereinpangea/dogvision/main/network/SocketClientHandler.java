package de.tierschutzvereinpangea.dogvision.main.network;

import de.tierschutzvereinpangea.dogvision.DogBreedException;
import de.tierschutzvereinpangea.dogvision.main.DogBreedAppBase;
import de.tierschutzvereinpangea.dogvision.middletier.DogBreedService;

import java.io.*;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.Scanner;

/**
 * Diese Klasse iimplemetiert die Threads diie ein Server spawned um die Anfragen der Clients zu beantworten.
 */
public class SocketClientHandler extends Thread{
    public static final String END_RESPONSE = "\u001E"; /** markiert das Ende einer Nachrichtenübertragung und ist das nicht druckbares Zeichen (Record Separator) */

    private Socket connection;
    private DogBreedService service;

    /**
     * Der Konstruktor erhält die Socketparameter der Verbindung, um die geöffnete Socket-Verbindung
     * weiter zu nutzen und die angeforderten Daten zu übertragen.
     * @param connection
     * @param service
     */
    public SocketClientHandler(Socket connection, DogBreedService service){
        this.connection = connection;
        this.service    = service;
    }

    /**
     * Jeder Thread erzeugt eine Instanz der Klasse DogBreedBase, der Basisklasse der Cli und Server Klassen,
     * welche die verfügbaren Kommandos einer Anfrage implementiert.
     * Die run-Methode liest über die Socketverbindung die vom Client gesendeten Anfragen und beantwortet diese
     * durch Schreiben über die gleiche Socketverbindung.
     */
    @Override
    public void run(){
        System.out.println("connection established from: " + connection.getRemoteSocketAddress());
        try( Socket socket = connection;
             OutputStream stream = socket.getOutputStream();
             OutputStreamWriter streamWriter = new OutputStreamWriter(stream, StandardCharsets.UTF_8);
             BufferedWriter buffered_writer = new BufferedWriter(streamWriter);
             PrintWriter writer = new PrintWriter(buffered_writer, true); /** auto flush on println */
             BufferedReader reader = new BufferedReader(new InputStreamReader(socket.getInputStream(), StandardCharsets.UTF_8)) ){
            DogBreedAppBase session_handler = new DogBreedAppBase(service, reader, writer);

            /** processing commands */
            session_handler.printHelpMessage();
            Scanner scanner = new Scanner(reader);

            while (session_handler.isRunning()) { /** solange as Kommando exit nicht gesendet wird, bleibt die Schleife aktiv */
                writer.println("\nWähle ein Kommando: ");
                writer.println(END_RESPONSE);
                writer.println();
                writer.flush();
                String tmpString ="";
                try {
                    tmpString = scanner.nextLine().trim();//.toLowerCase(Locale.ROOT);
                } catch (Exception e) {
                    System.out.println("connection lost: " + connection.getRemoteSocketAddress());
                    break;
                }
                final String eingabe = tmpString;
                System.out.println(connection.getRemoteSocketAddress() + " processing request: " + eingabe);
                DogBreedAppBase.SupportedCommand supported_cmd =
                        session_handler.getSupported_commands().stream()
                                .filter(cmd -> eingabe.equals(cmd.command())
                                        || eingabe.startsWith(cmd.command() + " "))
                                .findFirst().orElse(null);
                if (null != supported_cmd) {
                    String argument = eingabe.substring(supported_cmd.command().length()).trim();
                    supported_cmd.action().accept(argument);
                } else {
                    writer.println("unknown command");
                    session_handler.printHelpMessage();
                }
            }
            System.out.println(connection.getRemoteSocketAddress() + " ended");
        }catch(IOException excpt){
            throw new DogBreedException(excpt.getMessage());
        }
    }
}
