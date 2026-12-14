package de.tierschutzvereinpangea.dogvision.main.network;

import de.tierschutzvereinpangea.dogvision.DogBreedException;
import de.tierschutzvereinpangea.dogvision.main.DogBreedAppBase;
import de.tierschutzvereinpangea.dogvision.main.DogBreedDaoImplFactory;
import de.tierschutzvereinpangea.dogvision.middletier.DogBreedService;

import java.io.*;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.SocketException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Scanner;

/**
 * Die Multithreaded-Socket-Server Implementierung des Client/Server Prinzips.
 * Durch Ableitung von der Basisklasse teilt sich der Server die
 * gleiche Logik wie die einfacher CLI Version der Applikation.
 */
public class DogBreedAppSocketServerMultithreadedMain extends DogBreedAppBase {
    public static final String END_RESPONSE = "\u001E";

    /**
     * markiert das Ende einer Nachrichtenübertragung und ist das nicht druckbares Zeichen (Record Separator)
     */
    public DogBreedAppSocketServerMultithreadedMain(DogBreedService service, BufferedReader in, PrintWriter out) {
        super(service, in, out);
    }
    /**
     * Applincation main. Liefert dem über einen Socket verbundenen Client die angeforderten Daten.
     * Um Antworten abzuschließen wird das END_RESPONSE Zeichen verschickt, dass der Client kennen muss.
     * Der Server arbeitet Multithreaded und spawned einen Thread pro Verbindung,
     * was es ermöglicht parallel unterscchiedliche Clients mit der Bearbeitung von Anfragen zu bedienen.
     * Anfragen von Clients werden in ihrem Thread sequentiell abgearbeitet.
     * Ein Client muss wie im Single-Threaded-Server die Antwort einer Anfrage abwarten bevor eine neue Anfrage gesendet wird.
     * @param args Aktuell wird nur die Datei-IO DAO-Implementierung unterstützt, daher sind die argumente darauf beschränkt
     *             nur einen Pfad zum Wurzelverzeichnis des Datensatzes zu unterstützen.
     * @throws DogBreedException
     */
    public static void main(String[] args) throws DogBreedException {
        List<SocketClientHandler> handlers = new ArrayList<>();
        DogBreedService service = new DogBreedService(DogBreedDaoImplFactory.createDogBreedDao(args));
        try (ServerSocket listener = new ServerSocket(12345)) {
            //* wenn CRTL+C gedrückt wird, wollen wir das erkennen und die endlosschleife beenden, was durch eine SocketException behandlung geschieht*/
            Runtime.getRuntime().addShutdownHook(new Thread(() -> {
                try {
                    listener.close();
                } catch (IOException e) {
                    System.err.println(e.getMessage());
                }
            }));

            while (true) {
                try {
                    // wichtig ist, dass der Socket (hier connection genannt) im try{} des handlers steckt,
                    // wenn hier try-with-ressources verwendet werden würde in welchem der socket initialisiert werden würde,
                    // würde beim schließen der geschweiften Klammer auch der Socket geschlossen werden
                    // und der handler würde in eine Exception laufen
                    //
                    Socket connection = listener.accept();
                    SocketClientHandler handler = new SocketClientHandler(connection, service);
                    handlers.add(handler);
                    handler.start();
                } catch (SocketException excpt) { //* Reihenfolge der Exceptionbehandlung ist wichtig */
                    if (listener.isClosed()) {
                        break;
                    }
                    throw excpt;
                } catch (IOException excpt) {
                    throw new DogBreedException(excpt.getMessage());
                } catch (Exception anyOther) {
                    throw new DogBreedException((anyOther.getMessage()));
                }
            }
        } catch (IOException except) {
            throw new DogBreedException(except.getMessage());
        }
        try {
            for (SocketClientHandler handler : handlers) {
                handler.join();
            }
        } catch (InterruptedException excpt) {
            System.err.println(excpt.getMessage());
        }
    }
}
