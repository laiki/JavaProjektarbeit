package de.tierschutzvereinpangea.dogbreedsfx;

import javafx.application.Application;
import javafx.application.Platform;
import javafx.collections.FXCollections;
import javafx.geometry.Insets;
import javafx.geometry.Orientation;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.ListView;
import javafx.scene.control.TextField;
import javafx.scene.control.Tooltip;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;

import java.io.ByteArrayInputStream;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Consumer;

/** JavaFX browser for DogBreeds' TCP/JSON API. */
public final class DogBreedsApp extends Application {
    private final ExecutorService requests = Executors.newVirtualThreadPerTaskExecutor();
    private final TextField host = new TextField("localhost");
    private final TextField port = new TextField("8080");
    private final TextField search = new TextField();
    private final ListView<String> breeds = new ListView<>();
    private final ListView<String> thumbnails = new ListView<>();
    private final ImageView preview = new ImageView();
    private final Label selected = new Label("Rasse auswählen");
    private final Label imagePath = new Label();
    private final Label status = new Label("Host und Port eingeben, dann Verbinden wählen.");
    private final Button primary = new Button("Zufälliges Originalbild");
    private DogBreedsClient client;
    private int generation;

    @Override
    public void start(Stage stage) {
        host.setPrefColumnCount(18);
        port.setPrefColumnCount(5);
        search.setPromptText("Rasse suchen");
        search.setDisable(true);
        primary.setDisable(true);
        Button connect = new Button("Verbinden / Alle anzeigen");
        Button find = new Button("Suchen");
        find.disableProperty().bind(search.disableProperty());
        connect.setOnAction(event -> connect());
        find.setOnAction(event -> search());
        search.setOnAction(event -> search());

        HBox connection = new HBox(8, new Label("Host"), host,
                new Label("Port"), port, connect);
        connection.setAlignment(Pos.CENTER_LEFT);
        HBox filter = new HBox(8, search, find);
        HBox.setHgrow(search, Priority.ALWAYS);
        VBox top = new VBox(10, connection, filter);
        top.setPadding(new Insets(12));

        breeds.setPlaceholder(new Label("Noch keine Rassen geladen"));
        breeds.getSelectionModel().selectedItemProperty().addListener((observable, old, name) -> selectBreed(name));
        VBox breedPanel = new VBox(6, new Label("Rassen"), breeds);
        VBox.setVgrow(breeds, Priority.ALWAYS);
        breedPanel.setPrefWidth(260);

        thumbnails.setPlaceholder(new Label("Keine Vorschaubilder"));
        thumbnails.setCellFactory(view -> new ListCell<>() {
            @Override
            protected void updateItem(String path, boolean empty) {
                super.updateItem(path, empty);
                if (empty || path == null) {
                    setText(null);
                    setTooltip(null);
                } else {
                    setText(fileName(path));
                    setTooltip(new Tooltip(path));
                }
            }
        });
        thumbnails.getSelectionModel().selectedIndexProperty().addListener(
                (observable, old, index) -> showThumbnail(index.intValue()));
        thumbnails.setPrefWidth(250);

        preview.setPreserveRatio(true);
        preview.setFitWidth(560);
        preview.setFitHeight(460);
        StackPane imagePane = new StackPane(preview);
        imagePane.setMinSize(320, 260);
        imagePane.setStyle("-fx-background-color: #f0f0f0; -fx-border-color: #d0d0d0;");
        HBox images = new HBox(10, thumbnails, imagePane);
        HBox.setHgrow(imagePane, Priority.ALWAYS);
        HBox.setHgrow(thumbnails, Priority.NEVER);
        VBox.setVgrow(images, Priority.ALWAYS);
        primary.setOnAction(event -> showPrimary());
        imagePath.setWrapText(true);
        VBox detail = new VBox(8, selected, primary, images, imagePath);
        VBox.setVgrow(detail, Priority.ALWAYS);

        javafx.scene.control.SplitPane split = new javafx.scene.control.SplitPane(breedPanel, detail);
        split.setOrientation(Orientation.HORIZONTAL);
        split.setDividerPositions(0.27);
        BorderPane root = new BorderPane(split);
        root.setTop(top);
        status.setPadding(new Insets(8, 12, 8, 12));
        root.setBottom(status);
        BorderPane.setMargin(split, new Insets(0, 12, 0, 12));
        stage.setTitle("DogBreeds – Rassen und Bilder");
        stage.setScene(new Scene(root, 1050, 650));
        stage.show();
    }

    private void connect() {
        try {
            client = new DogBreedsClient(host.getText(), Integer.parseInt(port.getText().trim()));
        } catch (IllegalArgumentException e) {
            status.setText("Verbindung: " + e.getMessage());
            return;
        }
        search.setDisable(false);
        search.clear();
        loadBreeds(false);
    }

    private void search() {
        if (client != null) loadBreeds(true);
    }

    private void loadBreeds(boolean filtered) {
        DogBreedsClient current = client;
        String query = search.getText();
        breeds.getItems().clear();
        clearDetail();
        int requestGeneration = ++generation;
        status.setText(filtered && !query.isBlank() ? "Suche läuft …" : "Lade Rassen …");
        run(() -> filtered ? current.searchBreeds(query) : current.listBreeds(), names -> {
            if (requestGeneration != generation) return;
            breeds.setItems(FXCollections.observableArrayList(names));
            status.setText(names.size() + " Rassen gefunden.");
        }, requestGeneration);
    }

    private void selectBreed(String name) {
        int requestGeneration = ++generation;
        clearDetail();
        if (name == null || client == null) return;
        selected.setText(name);
        primary.setDisable(false);
        DogBreedsClient current = client;
        status.setText("Lade Vorschaubilder für " + name + " …");
        run(() -> current.thumbnails(name), paths -> {
            if (requestGeneration != generation) return;
            thumbnails.setItems(FXCollections.observableArrayList(paths));
            status.setText(paths.size() + " Vorschaubilder für " + name + ".");
            if (!paths.isEmpty()) thumbnails.getSelectionModel().selectFirst();
        }, requestGeneration);
    }

    private void showThumbnail(int index) {
        String name = breeds.getSelectionModel().getSelectedItem();
        if (index < 0 || name == null || client == null) return;
        int requestGeneration = ++generation;
        DogBreedsClient current = client;
        status.setText("Lade Vorschaubild …");
        run(() -> current.thumbnailImage(name, index), image -> {
            if (requestGeneration != generation || index != thumbnails.getSelectionModel().getSelectedIndex()) return;
            boolean displayed = display(image);
            imagePath.setText(image.path());
            if (displayed) status.setText("Vorschaubild geladen.");
        }, requestGeneration);
    }

    private void showPrimary() {
        String name = breeds.getSelectionModel().getSelectedItem();
        if (name == null || client == null) return;
        int requestGeneration = ++generation;
        DogBreedsClient current = client;
        status.setText("Lade Originalbild …");
        run(() -> current.primaryImage(name), image -> {
            if (requestGeneration != generation) return;
            boolean displayed = display(image);
            imagePath.setText(image.path());
            if (displayed) status.setText("Originalbild geladen.");
        }, requestGeneration);
    }

    private boolean display(DogBreedsClient.ImageData data) {
        Image image = new Image(new ByteArrayInputStream(data.bytes()));
        if (image.isError()) {
            preview.setImage(null);
            status.setText("Bildformat konnte nicht angezeigt werden.");
            return false;
        } else {
            preview.setImage(image);
            return true;
        }
    }

    private void clearDetail() {
        selected.setText("Rasse auswählen");
        primary.setDisable(true);
        thumbnails.getItems().clear();
        preview.setImage(null);
        imagePath.setText("");
    }

    private <T> void run(Callable<T> work, Consumer<T> success, int requestGeneration) {
        requests.submit(() -> {
            try {
                T result = work.call();
                Platform.runLater(() -> success.accept(result));
            } catch (Exception e) {
                Platform.runLater(() -> {
                    if (requestGeneration == generation) {
                        status.setText("Fehler: " + e.getMessage());
                    }
                });
            }
        });
    }

    private static String fileName(String path) {
        int separator = Math.max(path.lastIndexOf('/'), path.lastIndexOf('\\'));
        return path.substring(separator + 1);
    }

    @Override
    public void stop() {
        requests.shutdownNow();
    }

    public static void main(String[] args) {
        launch(args);
    }
}
