package de.tierschutzvereinpangea.dogvision.main.network;

import de.tierschutzvereinpangea.dogvision.DogBreedException;
import de.tierschutzvereinpangea.dogvision.main.DogBreedAppBase;
import de.tierschutzvereinpangea.dogvision.main.DogBreedDaoImplFactory;
import de.tierschutzvereinpangea.dogvision.middletier.DogBreedService;

import java.io.*;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.Scanner;

/**
 * Die Socket-Server Implementierung des Client/Server Prinzips.
 * Durch Ableitung von der Basisklasse teilt sich der Server die
 * gleiche Logik wie die einfacher CLI Version der Applikation.
 */
public class DogBreedAppSocketServerMain extends DogBreedAppBase {
    public static final String END_RESPONSE = "\u001E"; /** markiert das Ende einer Nachrichtenübertragung und ist das nicht druckbares Zeichen (Record Separator) */
    public DogBreedAppSocketServerMain(DogBreedService service, BufferedReader in, PrintWriter out) {
        super(service, in, out);
    }

    /**
     * Applincation main. Liefert dem über einen Socket verbundenen Client die angeforderten Daten.
     * Um Antworten abzuschließen wird das END_RESPONSE Zeichen verschickt, dass der Client kennen muss.
     * Der Server arbeitet Anfrage <i>eines Clients<i/> sequentiell ab und ist während der Bearbeitung der Anfrage blockiert.
     * @param args Aktuell wird nur die Datei-IO DAO-Implementierung unterstützt, daher sind die argumente darauf beschränkt
     *             nur einen Pfad zum Wurzelverzeichnis des Datensatzes zu unterstützen.     *
     * @throws DogBreedException
     */
    public static void main(String[] args) throws DogBreedException {
        DogBreedService service = new DogBreedService(DogBreedDaoImplFactory.createDogBreedDao(args));
        try (ServerSocket listener = new ServerSocket(12345)) {
            while (true) {
                try (Socket connection = listener.accept()) {
                    System.out.println("connection established from: " + connection.getRemoteSocketAddress());
                    OutputStream stream = connection.getOutputStream();
                    OutputStreamWriter streamWriter = new OutputStreamWriter(stream, StandardCharsets.UTF_8);
                    BufferedWriter buffered_writer = new BufferedWriter(streamWriter);
                    PrintWriter writer = new PrintWriter(buffered_writer, true); /** auto flush on close */

                    BufferedReader reader = new BufferedReader(new InputStreamReader(connection.getInputStream(), StandardCharsets.UTF_8));
                    DogBreedAppSocketServerMain cli = new DogBreedAppSocketServerMain(service, reader, writer);

                    /** processing commands */
                    cli.printHelpMessage();
                    Scanner scanner = new Scanner(reader);

                    while (cli.running) { /** solange as Kommando exit nicht gesendet wird, bleibt die Schleife aktiv */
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
                        System.out.println("processing request: " + eingabe);
                        SupportedCommand supported_cmd =
                                cli.supported_commands.stream()
                                        .filter(cmd -> eingabe.equals(cmd.command())
                                                || eingabe.startsWith(cmd.command() + " "))
                                        .findFirst().orElse(null);
                        if (null != supported_cmd) {
                            String argument = eingabe.substring(supported_cmd.command().length()).trim();
                            supported_cmd.action().accept(argument);
                        } else {
                            writer.println("unbekanntes Kommando");
                            cli.printHelpMessage();
                        }
                    }

                } catch (IOException  excpt) {
                    throw new DogBreedException(excpt.getMessage());
                } catch(Exception anyOther){
                    throw new DogBreedException((anyOther.getMessage()));
                }
            }
        } catch (IOException except) {
            throw new DogBreedException(except.getMessage());
        }
    }
}
