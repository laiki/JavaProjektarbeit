package de.tierschutzvereinpangea.dogvision.main;

import de.tierschutzvereinpangea.dogvision.middletier.DogBreedService;

import java.io.BufferedReader;
import java.io.PrintWriter;
import java.nio.file.Path;
import java.util.Base64;
import java.util.List;
import java.util.function.Consumer;
import java.util.stream.Collectors;


/**
 * Dies ist die Basisklasse der App welche die unterstützten Kommandos die
 * durch Lesen und Schreiben von Streams mit dem Benutzer ausgetauscht werden.
 * Durch die Verwendung von Streams ist diese Klasse in der Lage neben STDIN und STDOUT
 * jede andere Stream implementierende Klasse für die Kommunikation zu verwenden und somit auch Socket-Streams
 */
public class DogBreedAppBase {
    //****** attributs ************/

    protected DogBreedService service;
    protected BufferedReader in;
    protected PrintWriter out;

    /**
     * Ein Record eines unterstützten Kommandos.
     * Das Besondere hier ist die Verwendung eines Consumer objektes, welches überwiegend durch Lambda Ausdrücke implementiert wird.
     * @param command das unterstützte Kommando das der Benutzer eingeben kann
     * @param help Hilfetext der dem Benutzer zu dem Kommando ausgegeben wird
     * @param action die Funktion die ausgeführt wird, wenn das Kommando gewählt wird
     */
    public record SupportedCommand(String command, String help, Consumer<String> action) {
    }

    protected final List<SupportedCommand> supported_commands; /** eine Liste von records der unterstützten Kommandos*/

    protected boolean running = false; /** ein Flag, dass Kindklassen auswerten können um den Lebenszyklus der App zu steuern*/

    /**
     * Diese Funktion wurde nicht als Lambda Ausdruck implementiert, sodass sie in Kindklassen überschrieben werden kann.
     */
    public void printHelpMessage() {
        for (SupportedCommand cmd : supported_commands) {
            out.println(cmd.command + ":\t" + cmd.help());
        }
        out.println();
    }

    /**
     *
     * Der Konstruktor der Applikations-Basisklasse
     * Die <i>in</i> und <i>out</i>> Parameter abstrahieren den verwendeten Stream von und zum Benutzer.
     * Das ermöglicht die Eingabe / Kommandobearbeitung / Ausgabe zentral
     * für CLI und Client/Server Anwendungen die von dieser Klasse erben zu implementieren.
     *
     * @param service Das ServiceObjekt/Middletier welches die Methoden des Dienstes zur Verfügung stellt
     * @param in Ein BufferedReader zum Lesen der Anfragen eines Benutzers
     * @param out Ein PrintWriter Objekt (gekapseltes BufferWriter Objekt) für die Ausgebe der Ergebnisse
     *
     */
    public DogBreedAppBase(DogBreedService service, BufferedReader in, PrintWriter out) {
        this.service = service;
        this.in = in;
        this.out = out;
        /** Die Kommandos werden als nicht modifizierbarer record durch ein Factory Design Pattern erzeugt */
        supported_commands = List.of(
                new SupportedCommand(
                        "help"
                        , "zeigt diese Hilfe an"
                        , ignored -> printHelpMessage()),
                new SupportedCommand(
                        "list breeds"
                        , "listet alle bekannten Rassen auf"
                        , ignored -> out.println(String.join(";", service.getKnownBreedNames()))),
                new SupportedCommand("dataset base"
                        , "liefert Verzeichnis der Hunderassenbilder"
                        , ignored -> out.println(service.getDatasetBasePath())),
                new SupportedCommand("dataset thumb"
                        , "liefert Verzeichnis der Thumbnails der Hunderassenbilder"
                        , ignored -> out.println(service.getThumbBasePath())),
                new SupportedCommand("breed folder"
                        , "liefert Verzeichnis der Bilder der angegebenen Rasse"
                        , breed -> out.println(service.getBreedFolder(breed))),
                new SupportedCommand("breed thumb"
                        , "liefert Verzeichnis der Thumbnails der angegebenen Rasse"
                        , breed -> out.println(service.getBreedThumbFolder(breed))),
                new SupportedCommand("primary"
                        , "liefert ein zufällig gewähltes Object der Klasse DogBreed der angegebenen Rasse"
                        , breed -> out.println(service.getPrimaryBreed(breed))), /** ruft die toString Methode der Klasse DogBreed auf */
                new SupportedCommand("images"
                        , "liefert die Liste der Bild-Pfade der angegebenen Rasse"
                        , breed -> /** konvertiert den Set<Path> zu einer newline separierten Auflistung der absoluten Pfade als Strings*/
                        out.println(service.getAllImages(breed)
                                .stream()
                                .map(Path::toAbsolutePath)
                                .map(Path::toString)
                                .collect(Collectors.joining(System.lineSeparator())))),
                new SupportedCommand("thumbs"
                        , "liefert die Liste der Thumbnail-Bild-Pfade der angegebenen Rasse"
                        , breed -> /** konvertiert den Set<Path> zu einer newline separierten Auflistung der absoluten Pfade als Strings*/
                        out.println(service.getAllThumbs(breed)
                                .stream()
                                .map(Path::toAbsolutePath)
                                .map(Path::toString)
                                .collect(Collectors.joining(System.lineSeparator())))),
                new SupportedCommand("image"
                        , "liefert Rohdaten des Java Image object"
                        , breed -> {
                    /** liest die Rohdaten des Bildes als byte[] ein
                     *  konvertiert sie in einen base64 kodierten String und versendet ihn
                     */
                                byte[] data = service.getRawImage(Path.of(breed));
                                out.println(Base64.getEncoder().encodeToString(data));
                        }
                ),
                new SupportedCommand("exit"
                        , "beendet die App"
                        , ignored -> running = false), /** beendet die loop der Application durch setzten des Flags der Basisklasse*/
                new SupportedCommand("ping"
                        , "liefert ein pong als LLebenszeichen"
                        , ignored -> {
                                out.println("pong");
                                out.flush();
                })
        );
        this.running = true;
    }

    public List<SupportedCommand> getSupported_commands() {
        return supported_commands;
    }

    public DogBreedService getService() {
        return service;
    }

    public boolean isRunning() {
        return running;
    }

    public PrintWriter getOut() {
        return out;
    }

    public BufferedReader getIn() {
        return in;
    }
}
