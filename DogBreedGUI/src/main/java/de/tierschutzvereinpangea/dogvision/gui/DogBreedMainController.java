package de.tierschutzvereinpangea.dogvision.gui;

import javafx.application.Platform;
import javafx.beans.Observable;
import javafx.beans.value.ObservableValue;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.collections.transformation.FilteredList;
import javafx.event.ActionEvent;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.TextArea;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.input.MouseEvent;


import java.io.ByteArrayInputStream;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.util.*;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Diese Klasse implementiert die Logik der Fenster-Elemente die sie im Konstruktor übergeben bekommt
 * Die View welche die zu steuernden Widgets enthält, kennt diese Klasse nicht, sie stellt nur Getter zu den Objektinstanzen bereit.
 * Hier werden die Objektinstanzen mit Attributen und Verhalten versehen.
 */
public class DogBreedMainController implements ConnectionEvents {
    private static final boolean LOAD_IMAGES_BY_PATH = true;
    private DogBreedMainView view;
    private DogBreedClientSocketThread worker;
    private final static String LIST_BREEDS = "list breeds";  // zu sendenenes Kommando um alle Rassen zurück zu erhalten
    private final static String PRIMARY = "primary"; // Kommando welches zusätzlichen Parameter bedarf um ein DogBreed Objekt als String zurück zu erhalten
    private final static String THUMBS = "thumbs"; // Kommando mit Parameter (Rassennamen) welches alle Thumbnailpfade zu der Rasse liefert
    private final static String IMAGE = "image"; // Kommando um base64 encodete Rohdaten des Bildes zu erhalten das im Parameter den Pfad des Bildes hat

    private List<String> lastSelectedThumbPaths = new ArrayList<>();
    private static final int PAGE_SIZE = 10;
    private static final int MAX_RESPONSE_LOG_CHARS = 20_000;
    private int page = 0;
    private final ObservableList<String> allBreeds = FXCollections.observableArrayList();
    private final FilteredList<String> visibleBreeds = new FilteredList<>(allBreeds);

    private static final String REGEX_DOGBREED_PATH = "^DogBreed\\s*\\{.*file path=(.+)\\s*[,|\\}]$";

    public DogBreedMainController(DogBreedMainView view) {
        this.view = view;

        registerConnectionToggleButtonHandler();
        registerBreedSelectorHandler();
        registerThumbPaginationHandler();
    }

    private void registerThumbPaginationHandler() {
        view.getPreviousButton().setOnAction(event -> previousPage() );
        view.getNextButton().setOnAction(event -> nextPage() );
    }

    private void registerConnectionToggleButtonHandler() {
        ToggleButton toggle = view.getToggle();

        toggle.setSelected(false);
        updateConnectionToggleAppearance(toggle.isSelected()); // einmal beim Start
        toggle.selectedProperty().addListener(this::onOnOffButtonChanged);
    }

    private void registerBreedSelectorHandler() {
        view.getBreedSelector().setItems(visibleBreeds);
        view.getBreedSearchField().textProperty().addListener(this::onBreedSearchChanged);
        view.getBreedSelector()
                .getSelectionModel()
                .selectedItemProperty()
                .addListener(this::onBreedSelected);
    }

    private void onBreedSearchChanged(
            ObservableValue<? extends String> observable,
            String oldText,
            String newText
    ) {
        String query = newText.strip().toLowerCase(Locale.ROOT);
        visibleBreeds.setPredicate(query.isEmpty()
                ? null
                : breed -> breed.toLowerCase(Locale.ROOT).contains(query));
    }

    private void onBreedSelected(
            ObservableValue<? extends String> observable,
            String oldBreed,
            String selectedBreed
    ) {
        if (null == selectedBreed) {
            return;
        }
        sendCommand(PRIMARY, selectedBreed);
    }

    /**
     * ToggleButton changed handler implementierung
     *
     * @param observable ToggleButton Objekt, dass eine Änderung vollzogen hat
     * @param oldState   Zustand vor Änderung
     * @param newState   Zustand nach Änderung
     */
    private void onOnOffButtonChanged(ObservableValue<? extends Boolean> observable, Boolean oldState, Boolean newState) {
        ToggleButton toggle = view.getToggle();
        boolean success = false;
        if (newState) {
            // Verbindung zum Service aufbauen wenn möglich
            worker = new DogBreedClientSocketThread(this);
            worker.setDaemon(true);
            worker.start();

        } else {
            // Verbindung beenden
            if (null != worker) {
                worker.disconnect();
                worker = null;
                success = true;
            }
        }
        if (success) {
            updateConnectionToggleAppearance(newState);
        }
    }

    /**
     * Zur Kommunikation mit dem Socket-Thread dient eine Kommando-Queue.
     * Abhängig vom Kommanndo ist ein Parameter gefordert oder nicht,
     * daher wird eine variable Menge von String Parameter verwendet, die alle Leerzeihen getrennt aneinander gereiht
     * als Komanndo versendet werden.
     *
     * @param cmds Liste von String die als ein Kommando vom Socket-Thread an den Server gesendet werden soll
     */
    private void sendCommand(String... cmds) {
        String cmd = cmds[0]; // erster String ist immer das Kommando selbs, nachfolgende Strings sind Parameter

        switch (cmd) {
            case LIST_BREEDS -> allBreeds.clear();
        }

        String commandToBeSend = String.join(" ", cmds);  // alle Parameterstrings Leerzeichen-separiert aneinandergehängt für den Versandt
        if( null != worker ) {
            worker.sendCommand(commandToBeSend);
            view.getRequests().appendText(commandToBeSend);
            view.getRequests().appendText("\n");
        }
    }


    /**
     * Methode wird verwendet, um den Text des ToggleButtons entsprechend seines Zustandes zu setzen.
     * Hier wird die Darstellung des Verbindungs-Buttons entsprechen dem Verbindungszustannd gesetzt.
     * Bei Verbindungsende wird die Liste der bekannten Rassen gelehrt,
     * um dem Benutzer nicht zu ermöglichen, eine andere als die dargestellte Rasse zu selektieren.
     * @param connected Status der Verbindung
     */
    private void updateConnectionToggleAppearance(boolean connected) {
        view.getToggle().setText(connected ? "disconnect" : "connect");
        view.getToggle().getStyleClass().removeAll("connection-online", "connection-offline");
        view.getToggle().getStyleClass().add(connected ? "connection-online" : "connection-offline");
        if(!connected){
            view.getBreedSelector().hide();
            view.getBreedSelector().getSelectionModel().clearSelection();
            view.getBreedSelector().setValue(null);
            allBreeds.clear();
            view.getBreedSearchField().clear();
        }
    }

    /**
     * nach erfolgtem Verbindungsaufbau ird die Liste der Hunderassen automatisch angefordert.
     */
    @Override
    public void connectionEstablished() {
        Platform.runLater(() -> {
            updateConnectionToggleAppearance(true);
            view.getRequests().setText("");
            try {
                Thread.sleep(100);
            } catch (InterruptedException ignore) {
            }
            sendCommand(LIST_BREEDS);
        });
    }

    /**
     * Bei Verbindungsende wird der Status des Verbindungsbuttons automatisch angepasst.
     */
    @Override
    public void connectionEnded() {
        Platform.runLater(() -> {
            view.getToggle().setSelected(false);
            updateConnectionToggleAppearance(false);
        });
    }


    /**
     * Diese Methode wird nach jedem Empfang einer Nachricht aufgerufen umd die Antwort in der GUI zu verarbeiten.
     * Die Socketverbindung wird in einem eigenen Thread genutzt. Dieser callback bei Empfang von Nachrichten
     * läuft im Kontext des Socket-Kommunikations-Threads.
     * Um ihn nicht zu blockieren, werden die Antworten mittels Platform.runLater() für die Bearbeitung aus dem GUI Thread vorgemerkt,
     * sodass der Socket-Thread schnell wieder zurück zu seiner Kommunikationsaufgabe kommt.
     * Hier wird aus eine Statte-Machine implementiert, denn wenn das Primary Bild einer Rasse geliefert wurde,
     * wird automatisch die Liste der Thumbnails zu dieser Rasse angefordert.
     * @param response Antwort vom Serverprozess
     * @param command Kommando, dass verwendet wurde, um die Antwort zu erzeugen. So kann die Antwort der richtigen Anfrage zugeordnet werden.
     */
    @Override
    public void responseReceived(String response, String command) {
        Platform.runLater(() -> {
            if (!view.getToggle().isSelected()) {
                return;
            }
            appendResponseLog(response, command);
            if ( command.startsWith(LIST_BREEDS)){
                updateComboBox(response);
            }else if( command.startsWith(PRIMARY) ){
                lastSelectedThumbPaths.clear();
                page = 0;
                view.getThumbnailPane().getChildren().clear();
                String selectedBreed = view.getBreedSelector().getSelectionModel().getSelectedItem();
                if (null != selectedBreed && 0 < selectedBreed.length()) {
                    sendCommand(THUMBS, selectedBreed);
                }
                if(LOAD_IMAGES_BY_PATH) {
                    drawPrimary(response);
                }else{
                    requestPrimaryImage(response);
                }

            }else if( command.startsWith(THUMBS)){
                lastSelectedThumbPaths.add(response);
                if (page == 0 && lastSelectedThumbPaths.size() <= PAGE_SIZE) {
                    if(LOAD_IMAGES_BY_PATH) {
                        insertThumbByPath(response);
                    } else {
                        requestThumbImage(response);
                    }
                }
            }else if( command.startsWith(IMAGE) ){
                drawRawImage(response, command);
            }
            else{
                view.getResponses().appendText("not handled\n");
            }
        });

    }

    /**
     * Logausgaben im Bottom Bereich wird hier gefüllt mit max 2000 Zeichen
     * @param response empfangene Daten
     * @param command gesendetes Kommando (ohne Parameter)
     */
    private void appendResponseLog(String response, String command) {
        String line;
        if (command.startsWith(IMAGE)) {
            line = "[Bilddaten: " + response.length() + " Zeichen]";
        } else if (response.length() > 2_000) {
            line = response.substring(0, 2_000) + " ... [" + response.length() + " Zeichen]";
        } else {
            line = response;
        }

        TextArea log = view.getResponses();
        int overflow = log.getLength() + line.length() + 1 - MAX_RESPONSE_LOG_CHARS;
        if (overflow > 0) {
            log.deleteText(0, Math.min(overflow, log.getLength()));
        }
        log.appendText(line + "\n");
    }

    private void requestThumbImage(String thumbPath) {
        sendCommand( IMAGE, thumbPath );
    }

    /**
     * Zeichnet das Bild der empfangenen Rohdaten in Abhängigkeit vom command in die Hauptdarstellung oder in die Thumb-View.
     * Zuvor werden die base64 encodeten Daten decoded.
     * @param base64Encoded
     * @param command
     */
    private void drawRawImage(String base64Encoded, String command) {
        boolean isPrimary = !command.contains("_thumb");
        byte[] data = Base64.getDecoder().decode(base64Encoded);
        Image image = new Image(new ByteArrayInputStream(data));
        if (isPrimary){
            view.getMainImageView().setImage(image);
        }else{

            ImageView imageView = new ImageView(image);
            imageView.setFitWidth(110);
            imageView.setFitHeight(90);
            imageView.setPreserveRatio(true);
            view.getThumbnailPane().getChildren().add(imageView);
        }
    }


    /**
     * Fordert die Rohwdaten des Bildes an, welches entweder eine StringRepresentation der Klasse DogBreed ist,
     * oder ein Dateisystempfad.
     * @param primaryDogBreedAsString String Repräsentation eines DogBreed Objektes, oder eines Dateisystempfades
     */
    private void requestPrimaryImage(String primaryDogBreedAsString) {
        String filePath = extractFilePath(primaryDogBreedAsString);
        if( null == filePath ){
            try {
                filePath = Path.of(primaryDogBreedAsString).toString();
            }catch(InvalidPathException ignore){}
        }
        if( null != filePath ){
           sendCommand(IMAGE, filePath);
        }
    }

    /**
     * Parst den Pfad aus dem DobBreed repräsentierenden String
     * @param primaryInfo String Repräsentation eines DogBreed Objektes
     * @return String des Pfades oder null
     */
    private String extractFilePath(String primaryInfo){
        // primaryInfo ist meist ein DogBreed repräsentierenden String den wir erst einmal mit RegEx den Pfad entlocken müssen
        // so sieht z.B. ein entsprechender String aus "DogBreed{breed='Saluki', image type=ORIGINAL_IMAGE, file path=C:\Users\alfa\Desktop\BreedImages\_dev\low-resolution\206-n000051-Saluki\n114866.jpg}"
        // leider kennt Java keine Raw-String wie Python, sodass man eine Menge escapen muss
        // String regex = "^DogBreed\\s*\\{.*file path=(.+)\\s*[,|\\}]$"; ist mittlerweile Attribut der Klasse
    String result=null;
        Pattern patter = Pattern.compile(REGEX_DOGBREED_PATH);
        Matcher matcher = patter.matcher(primaryInfo);
        if (matcher.find()) {
            result = matcher.group(1);
        }
        return result;
    }
    /** Die Antwort von "list breeds" enthält durch Semikolon getrennte Rassennamen. */
    private void updateComboBox(String response) {
        if (!response.isBlank()) {
            for (String breed : response.split(";")) {
                allBreeds.add(breed.strip());
            }
        }
    }

    /**
     * Primary liefert laut Interface ein DogBreed Objekt zurück.
     * In der prozessübergreifenden Kommunikation wird das Objekt zu seiner String-Repräsentation.
     * In diesem String steht der Pfad zu dem Bild, das wir darstellen wollen.
     * Da kein JSon verwendet wird, für das man fertige Bibliotheken zum Parsen verwenden könnte,
     * wird der Pfad durch einen regulären Ausdruck aus dem String extrahiert.
     * @param primaryDogBreedAsString
     */
    private void drawPrimary(String primaryDogBreedAsString) {
        String localPathStr = extractFilePath(primaryDogBreedAsString);
        if (null == localPathStr ){
            return;
        }
        Path localPath = Path.of(localPathStr);
        Image primaryImage = new Image(localPath.toUri().toString());
        ImageView primaryView = view.getMainImageView();
        primaryView.setUserData(localPath);
        primaryView.setImage(primaryImage);
    }

    /**
     * Fügt ein thumbnail der dargestellten Liste von thumbnails hinzu.
     * Das ImageView Objekt enthält das thumbnail dessen Pfad übergeben wurde.
     * Jedes SceneNode Object kann zusätzliche Daten speichern über setUserData(...).
     * Diese Funktion wird hier genutzt, um den Pfad des thumbnails das dargestellt werden wird zu speichern.
     * Diese Information nutzt der MouseHandler der verwendet wird, um den Pfad zum Originalbild des thums zu rekonstruieren
     * und es als Primärbild zu laden.
     * @param thumbPathAsString
     */
    private void insertThumbByPath(String thumbPathAsString) {
        // füge weiteres thumbnail hinzu
            Path localPath = Path.of(thumbPathAsString);
            Image thumb = new Image(localPath.toUri().toString());
            ImageView imageView = new ImageView(thumb);
            imageView.setFitWidth(110);
            imageView.setFitHeight(90);
            imageView.setPreserveRatio(true);
            imageView.setUserData(localPath);
            imageView.setOnMouseClicked(this::onThumbnailClicked);

            view.getThumbnailPane().getChildren().add(imageView);
    }

    /**
     * MouseHandler von Thumbnails.
     * Er sorgt dafür, dass das Originalbild des geklickten thumbs in der Primary Ansicht angezeigt wird,
     * indem der Pfad zu dem Originalbild aus dem Parent-Verzeichnis des aktuellen Primärbildes und dem
     * Dateinamen des Thumbs aus den UserDate des ImageView Objektes rekonstruiert.
     *
     * @param mouseEvent Clicked event
     */
    private void onThumbnailClicked(MouseEvent mouseEvent) {
        Path baseOfBreed = (Path) view.getMainImageView().getUserData();
        if(null == baseOfBreed){
            return;
        }
        baseOfBreed = baseOfBreed.getParent();
        ImageView clicked = (ImageView) mouseEvent.getSource();
        Path thumbPath = (Path) clicked.getUserData();
        String fileName = thumbPath.getFileName().toString().replace("_thumb", "");
        Path orgPath = baseOfBreed.resolve(fileName);
        requestPrimaryImage(orgPath.toString());
   }

    /**
     * Die Thumbnail Pane soll maximal PAGE_SIZE Thumbnails darstellen.
     * Da durchaus mehr als die konfigurierte Anzahl vorhanden sein können,
     * wird eine Art "pagination" verwendet.
     * Durch die Buttons next / previous werden die nächste bzw. vorherigen x Thumbnails dargestellt.
     */
    private void showThumbPage() {
        view.getThumbnailPane().getChildren().clear();

        int from = page * PAGE_SIZE;
        int to = Math.min(from + PAGE_SIZE, lastSelectedThumbPaths.size());

        for (int i = from; i < to; i++) {
            if(LOAD_IMAGES_BY_PATH) {
            insertThumbByPath(lastSelectedThumbPaths.get(i)); // erzeugt nur das ImageView
            }else {
                requestThumbImage(lastSelectedThumbPaths.get(i));
            }
        }
    }

    private void nextPage() {
        if ((page + 1) * PAGE_SIZE < lastSelectedThumbPaths.size()) {
            page++;
            showThumbPage();
        }
    }

    private void previousPage() {
        if (page > 0) {
            page--;
            showThumbPage();
        }
    }
}

