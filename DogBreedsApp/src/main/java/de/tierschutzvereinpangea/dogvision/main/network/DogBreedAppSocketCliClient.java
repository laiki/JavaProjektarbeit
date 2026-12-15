package de.tierschutzvereinpangea.dogvision.main.network;

import java.io.*;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.Scanner;

/**
 * Diese Klasse ist der Socket-Client der mit dem Socket-Server kommuniziert, um auf die DAO Implementierung zuzugreifen.
 * Sie stellt das command-line frontend dar und ermöglicht es dem Benutzer in der Kommandozeile befehle an den Server zu senden
 * und dessen Antwort angezeigt zu bekommen.
 */
public class DogBreedAppSocketCliClient {
    /**
     * markiert das Ende einer Nachrichtenübertragung und ist das nicht druckbares Zeichen (Record Separator)
     */
    public static final String END_RESPONSE = "\u001E";

    /**
     * Application main baut eine Verbindung zum Server auf, der auf dem gleichen Rechner und Port 12345 laufen muss.
     * @param args werden nicht verwendet. Könnte in Zukunft für die Übergabe der Serveradresse und des Ports verwendet werden
     * @throws IOException
     */
    public static void main(String[] args) {
        try (Socket connection = new Socket("localhost", 12345)) {
            InputStream inputStream = connection.getInputStream();
            InputStreamReader streamReader = new InputStreamReader(inputStream, StandardCharsets.UTF_8);
            BufferedReader reader = new BufferedReader(streamReader);
            BufferedWriter writer = new BufferedWriter(new OutputStreamWriter(connection.getOutputStream(), StandardCharsets.UTF_8));
            Scanner scanner = new Scanner(System.in);
            while (true) {
                String line;
                while ((line = reader.readLine()) != null && !line.equals(END_RESPONSE)) {
                    System.out.println(line);
                }
                if (line == null) {
                    break;
                }
                String command = scanner.nextLine();

                writer.write(command);
                writer.newLine();
                writer.flush();

            }
        } catch (IOException excpt) {
            System.err.println(excpt.getMessage());
        }
    }
}
