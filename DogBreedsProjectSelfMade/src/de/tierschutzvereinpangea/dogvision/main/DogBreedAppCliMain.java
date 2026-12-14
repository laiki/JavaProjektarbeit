package de.tierschutzvereinpangea.dogvision.main;

import de.tierschutzvereinpangea.dogvision.middletier.DogBreedService;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.io.PrintWriter;
import java.util.Scanner;

/**
 * Dies ist die Implementierung der Kommandozeilenversion der App.
 * Die Klasse erbt von DogBreedAppBase um die unterstützten Kommandos nicht selbst implementieren zu müssen.
 * Die Eingabe der Kommandos findet durch den Scanner aus System.in statt. Ausgaben sind standard System.out Methoden.
 */
public class DogBreedAppCliMain extends DogBreedAppBase {

    public DogBreedAppCliMain(DogBreedService service) {
        super(  service
                , new BufferedReader( new InputStreamReader(System.in) )
                , new PrintWriter( System.out, true )
                );
    }

    /**
     * Application main.
     * In einer endlosschleife werden von der Kommandozeile Kommandos angenommen und ausgewertet.
     * Das Ergebnis wird in der Kommandozeile ausgegeben.
     *
     * @param args Verzeichnis zum Datensatz
     */
    public static void main(String[] args) {
        DogBreedService service = new DogBreedService(DogBreedDaoImplFactory.createDogBreedDao(args));
        DogBreedAppCliMain cli = new DogBreedAppCliMain(service);

        cli.printHelpMessage();

        Scanner scanner = new Scanner(System.in);
        while (cli.running) {
            System.out.print("Wähle ein Kommando: ");
            String eingabe = scanner.nextLine().trim();//.toLowerCase(Locale.ROOT);
            SupportedCommand supported_cmd =
                    cli.supported_commands.stream()
                            .filter(cmd -> eingabe.equals(cmd.command())
                                    || eingabe.startsWith(cmd.command() + " "))
                            .findFirst().orElse(null);
            if (null != supported_cmd) {
                String argument = eingabe.substring(supported_cmd.command().length()).trim();
                supported_cmd.action().accept(argument);
            } else {
                System.out.println("unbekanntes Kommando");
                cli.printHelpMessage();
            }
        }
    }
}
