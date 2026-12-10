package de.tierschutzvereinpangea.dogvision.gui;

import javafx.application.Platform;
import javafx.beans.Observable;
import javafx.beans.value.ObservableValue;
import javafx.event.ActionEvent;
import javafx.scene.control.ToggleButton;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;


import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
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
    private DogBreedMainView view;
    private DogBreedClientSocketThread worker;
    private final static String LIST_BREEDS = "list breeds";
    private final static String PRIMARY = "primary";
    private final static String THUMBS = "thumbs";

    private String lastCommandSend = "";
    private String lastSelectedPrimaryInfo;
    private List<String> lastSelectedThumbPaths = new ArrayList<>();
    private static final int PAGE_SIZE = 10;
    private int page = 0;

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
        view.getBreedSelector()
                .getSelectionModel()
                .selectedItemProperty()
                .addListener(this::onBreedSelected);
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

    private void sendCommand(String... cmds) {
        String cmd = cmds[0]; // erster String ist immer das Kommando selbs, nachfolgende Strings sind Parameter

        switch (cmd) {
            case LIST_BREEDS -> view.getBreedSelector().getItems().clear();
        }

        String commandToBeSend = String.join(" ", cmds);  // alle Parameterstrings Leerzeichen-separiert aneinandergehängt für den Versandt
        worker.sendCommand(commandToBeSend);
        lastCommandSend = cmd;
        view.getRequests().appendText(commandToBeSend);
        view.getRequests().appendText("\n");
    }


    /**
     * Methode wird verwendet, um den Text des ToggleButtons entsprechend seines Zustandes zu setzen.
     *
     * @param connected Status der Verbindung
     */
    private void updateConnectionToggleAppearance(boolean connected) {
        view.getToggle().setText(connected ? "disconnect" : "connect");
        view.getToggle().setStyle(connected
                ? "-fx-background-color: red;"
                : "-fx-background-color: gray;");
    }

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

    @Override
    public void connectionEnded() {
        Platform.runLater(() -> {
            view.getToggle().setSelected(false);
            updateConnectionToggleAppearance(false);
        });
    }

    @Override
    public void responseReceived(String response) {
        Platform.runLater(() -> {
            view.getResponses().appendText(response);
            view.getResponses().appendText("\n");
            switch (lastCommandSend) {
                case LIST_BREEDS -> updateComboBox(response);
                case PRIMARY -> {
                    lastSelectedPrimaryInfo = response;
                    lastSelectedThumbPaths.clear();
                    page = 0;
                    view.getThumbnailPane().getChildren().clear();
                    String selectedBreed = view.getBreedSelector().getSelectionModel().getSelectedItem();
                    if (null != selectedBreed && 0 < selectedBreed.length()) {
                        sendCommand(THUMBS, selectedBreed);
                    }
                    drawPrimary(response);
                }
                case THUMBS -> {
                    lastSelectedThumbPaths.add(response);
                    if (page == 0 && lastSelectedThumbPaths.size() <= PAGE_SIZE) {
                        insertThumb(response);
                    }
                }
                default -> view.getResponses().appendText("not handled\n");
            }
        });
    }

    /**
     * Die Antwort vom Server ist ein String mit allen bekannten Hunderassen, die durch ein leerzeichen getrennt werden
     * zu Ändern, ein anderes Trennzeichen verwenden, um Leerzeichen in Rassennamen zu ermöglichen
     *
     * @param str alle im Datensatz bekannten Hunderassen getrennt durch Separator (" ")
     */
    private void updateComboBox(String str) {
        for (String element : str.split("\s")) {  // split by whitespace character
            view.getBreedSelector().getItems().add(element);
        }
    }

    private void drawPrimary(String primaryDogBreedAsString) {
        if (!primaryDogBreedAsString.equals(this.lastSelectedPrimaryInfo)) {
            throw new RuntimeException("missmatch in synchronizing primary DogBreed infomraiton");
        }
        // hier bild laden und in die dafür vorgesehene Fläche zeichnen
        // allerdings haben wir einen DogBreed repräsentierenden String den wir erst einmal mit RegEx den Pfad entlocken müssen
        // so sieht z.B. ein entsprechender String aus        DogBreed{breed='Saluki', image type=ORIGINAL_IMAGE, file path=C:\Users\alfa\Desktop\BreedImages\_dev\low-resolution\206-n000051-Saluki\n114866.jpg}
        // leider kennnt Java keine Raw-String wie Python so dass man eine Menge escapen muss
        String regex = "^DogBreed\\s*\\{.*file path=(.+)\\s*[,|\\}]$";

        Pattern patter = Pattern.compile(regex);
        Matcher matcher = patter.matcher(primaryDogBreedAsString);
        if (matcher.find()) {
            Path localPath = Path.of(matcher.group(1));
            Image primaryImage = new Image(localPath.toUri().toString());
            view.getMainImageView().setImage(primaryImage);
        }
    }

    private void insertThumb(String thumbPathAsString) {
//        if (10 >= lastSelectedThumbPaths.size()) {
            // füge weiteres thumbnail hinzu
            Path localPath = Path.of(thumbPathAsString);
            Image thumb = new Image(localPath.toUri().toString());
            ImageView imageView = new ImageView(thumb);
            imageView.setFitWidth(110);
            imageView.setFitHeight(90);
            imageView.setPreserveRatio(true);

            view.getThumbnailPane().getChildren().add(imageView);
//        }

    }

    private void showThumbPage() {
        view.getThumbnailPane().getChildren().clear();

        int from = page * PAGE_SIZE;
        int to = Math.min(from + PAGE_SIZE, lastSelectedThumbPaths.size());

        for (int i = from; i < to; i++) {
            insertThumb(lastSelectedThumbPaths.get(i)); // erzeugt nur das ImageView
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
