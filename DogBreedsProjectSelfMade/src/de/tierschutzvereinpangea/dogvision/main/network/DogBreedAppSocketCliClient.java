package de.tierschutzvereinpangea.dogvision.main.network;

import java.io.*;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.Scanner;

public class DogBreedAppSocketCliClient {
    public static final String END_RESPONSE = "\u001E";

    /**
     * markiert das Ende einer Nachrichtenübertragung und ist das nicht druckbares Zeichen (Record Separator)
     */

    public static void main(String[] args) throws IOException {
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
