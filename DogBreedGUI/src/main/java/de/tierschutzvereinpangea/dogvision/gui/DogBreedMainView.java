package de.tierschutzvereinpangea.dogvision.gui;

import javafx.geometry.Insets;
import javafx.geometry.Orientation;
import javafx.geometry.Pos;
import javafx.scene.Cursor;
import javafx.scene.Parent;
import javafx.scene.control.*;
import javafx.scene.image.ImageView;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.*;

/**
 * Diese Klasse erzeugt Instanzen der darzustellenden Widgets und platziert sie.
 * Die Logik / die Funktion der widgets wird von einer Controller-Klasse gesteuert die hir nicht bekannt ist.
 * Damit die Controller Klasse auf Properties und Aktivitäten der Widgets Zugriff bekommt,
 * werden die veränderbaren Widgets über Getter z.V. gestellt.
 */
public class DogBreedMainView {
    //************ Attributes ***************/
    // top
    private final BorderPane root = new BorderPane();

    public ComboBox<String> getBreedSelector() {
        return breedSelector;
    }

    Label title = new Label("Dog Breed Explorer");
    ToggleButton toggle = new ToggleButton("placeholder");
    // left
    private HBox leftContainer;
    private double dragStartX;
    private double dragStartWidth;
    private ComboBox<String> breedSelector = new ComboBox<>();
    private final TextField breedSearchField = new TextField();
    // center
    private final ImageView mainImageView = new ImageView();
    private final TilePane thumbnailPane = new TilePane();
    // right
    private final Button previousButton = new Button("Previous");
    private final Button nextButton = new Button("Next");
    // bottom
    private VBox bottomContainer;
    private double dragStartY;
    private double dragStartHeight;
    TextArea requests = new TextArea();
    TextArea responses = new TextArea();

    public ImageView getMainImageView() {
        return mainImageView;
    }

    public TilePane getThumbnailPane() {
        return thumbnailPane;
    }

    public Button getNextButton() {
        return nextButton;
    }

    public Button getPreviousButton() {
        return previousButton;
    }

    public TextField getBreedSearchField() {
        return breedSearchField;
    }

    //********** Methods ****************/

    /**
     * ruft die einzelnen Methoden auf, die die BorderPane füllen.
     * So werden top, left, center, right und bottom Flächen separat generiert
     */
    public DogBreedMainView() {
        root.getStyleClass().add("app-root");
        //top
        createTop();
        // left
        createLeft();

        //center
        createCenter();

        // right
        createRight();

        // bottom
        createBottom();
    }

    public Parent getRoot(){ return root; }

    private void createTop(){
        Label subtitle = new Label("Rassen und Bilder entdecken");
        title.getStyleClass().add("app-title");
        subtitle.getStyleClass().add("app-subtitle");
        toggle.getStyleClass().add("connection-button");

        VBox heading = new VBox(2, title, subtitle);
        heading.setAlignment(Pos.CENTER);

        StackPane topBar = new StackPane(heading, toggle);
        topBar.getStyleClass().add("top-bar");
        topBar.setPrefHeight(78);
        StackPane.setAlignment(toggle, Pos.CENTER_RIGHT);
        StackPane.setMargin(toggle, new Insets(0, 22, 0, 0));

        root.setTop(topBar);
    }
    private void createLeft(){
        Label sectionTitle = new Label("RASSEN");
        sectionTitle.getStyleClass().add("eyebrow");
        Label selectorLabel = new Label("Rasse auswählen");
        selectorLabel.getStyleClass().add("field-label");
        Label searchLabel = new Label("SUCHE");
        searchLabel.getStyleClass().add("eyebrow");

        Region spacer = new Region();
        VBox searchBox = new VBox(8, searchLabel, breedSearchField);
        VBox content = new VBox(10, sectionTitle, selectorLabel, breedSelector, spacer, searchBox);
        content.getStyleClass().add("sidebar-content");
        content.setPadding(new Insets(20, 16, 18, 16));
        content.setMinWidth(0);
        content.setMaxWidth(Double.MAX_VALUE);
        content.setFillWidth(true);
        VBox.setVgrow(spacer, Priority.ALWAYS);
        breedSelector.getStyleClass().add("breed-selector");
        breedSelector.setMinHeight(20);
        breedSelector.setMinWidth(0);
        breedSelector.setMaxWidth(Double.MAX_VALUE);
        breedSearchField.getStyleClass().add("breed-search");
        breedSearchField.setPromptText("Rasse suchen");
        breedSearchField.setMinWidth(0);
        breedSearchField.setMaxWidth(Double.MAX_VALUE);

        Region grip = new Region();
        grip.setMinWidth(8);
        grip.setPrefWidth(8);
        grip.setMaxWidth(8);
        grip.setCursor(Cursor.H_RESIZE);
        grip.getStyleClass().add("resize-grip-horizontal");

        leftContainer = new HBox(content, grip);
        leftContainer.getStyleClass().add("sidebar");
        leftContainer.setPrefWidth(220);
        leftContainer.setMinWidth(140);
        HBox.setHgrow(content, Priority.ALWAYS);

        grip.setOnMousePressed(this::beginLeftResize);
        grip.setOnMouseDragged(this::resizeLeft);

        root.setLeft(leftContainer);
    }
    private void createCenter(){
        Label imagePlaceholder = new Label("Wähle eine Rasse aus, um ein Bild zu sehen");
        imagePlaceholder.getStyleClass().add("image-placeholder");
        imagePlaceholder.visibleProperty().bind(mainImageView.imageProperty().isNull());
        StackPane imageArea = new StackPane(mainImageView, imagePlaceholder);
        imageArea.getStyleClass().add("image-stage");

        mainImageView.setPreserveRatio(true);
        mainImageView.setSmooth(true);
        mainImageView.fitWidthProperty().bind(imageArea.widthProperty());
        mainImageView.fitHeightProperty().bind(imageArea.heightProperty());
        imageArea.setMinSize(0, 0);
        imageArea.setPrefSize(0, 0);

        thumbnailPane.setPadding(new Insets(8));
        thumbnailPane.getStyleClass().add("thumbnail-grid");
        thumbnailPane.setHgap(8);
        thumbnailPane.setVgap(8);
        thumbnailPane.setPrefTileWidth(120);
        thumbnailPane.setPrefTileHeight(90);

        ScrollPane gallery = new ScrollPane(thumbnailPane);
        gallery.getStyleClass().add("thumbnail-scroll");
        gallery.setFitToWidth(true);
        gallery.setMinHeight(0);

        Label galleryTitle = new Label("THUMBNAILS");
        galleryTitle.getStyleClass().add("eyebrow");
        VBox gallerySection = new VBox(10, galleryTitle, gallery);
        gallerySection.getStyleClass().add("gallery-section");
        gallerySection.setMinHeight(0);
        VBox.setVgrow(gallery, Priority.ALWAYS);

        SplitPane center = new SplitPane(imageArea, gallerySection);
        center.getStyleClass().add("center-split");
        center.setOrientation(Orientation.VERTICAL);
        center.setDividerPositions(0.65);

        root.setCenter(center);
    }

    private void createRight() {
        Label navigationTitle = new Label("GALERIE");
        navigationTitle.getStyleClass().add("eyebrow");
        VBox navigation = new VBox(8, previousButton, nextButton);
        navigation.setAlignment(Pos.BOTTOM_CENTER);
        previousButton.getStyleClass().add("navigation-button");
        nextButton.getStyleClass().addAll("navigation-button", "navigation-button-primary");
        previousButton.setMaxWidth(Double.MAX_VALUE);
        nextButton.setMaxWidth(Double.MAX_VALUE);

        BorderPane rightPanel = new BorderPane();
        rightPanel.getStyleClass().add("navigation-panel");
        rightPanel.setPadding(new Insets(20, 12, 18, 12));
        rightPanel.setTop(navigationTitle);
        rightPanel.setBottom(navigation);

        root.setRight(rightPanel);
    }
    private void beginLeftResize(MouseEvent event) {
        dragStartX = event.getScreenX();
        dragStartWidth = leftContainer.getWidth();
    }

    private void resizeLeft(MouseEvent event) {
        double newWidth = dragStartWidth + event.getScreenX() - dragStartX;
        double maxWidth = root.getWidth() - 50;

        leftContainer.setPrefWidth(
                Math.max(140, Math.min(newWidth, maxWidth))
        );
    }
    private void createBottom(){
        requests.setEditable(false);
        requests.setWrapText(true);
        requests.getStyleClass().add("log-area");
        responses.setEditable(false);
        responses.setWrapText(true);
        responses.getStyleClass().add("log-area");

        Label requestLabel = new Label("ANFRAGEN");
        requestLabel.getStyleClass().add("eyebrow");
        VBox requestPanel = new VBox(8, requestLabel, requests);
        requestPanel.getStyleClass().add("log-panel");
        VBox.setVgrow(requests, Priority.ALWAYS);

        Label responseLabel = new Label("ANTWORTEN");
        responseLabel.getStyleClass().add("eyebrow");
        VBox responsePanel = new VBox(8, responseLabel, responses);
        responsePanel.getStyleClass().add("log-panel");
        VBox.setVgrow(responses, Priority.ALWAYS);

        SplitPane horizontal = new SplitPane(requestPanel, responsePanel);
        horizontal.getStyleClass().add("log-split");
        horizontal.setOrientation(Orientation.HORIZONTAL);
        horizontal.setDividerPositions(0.5);

        HBox box = new HBox(horizontal);
        box.getStyleClass().add("console-content");
        HBox.setHgrow(horizontal, Priority.ALWAYS);
        box.setPadding(new Insets(0, 12, 12, 12));

        Label consoleTitle = new Label("KOMMUNIKATION");
        consoleTitle.getStyleClass().add("eyebrow");
        HBox consoleHeader = new HBox(consoleTitle);
        consoleHeader.getStyleClass().add("console-header");
        consoleHeader.setPadding(new Insets(12, 16, 8, 16));

        Region grip = new Region();
        grip.setMinHeight(8);
        grip.setPrefHeight(8);
        grip.setMaxHeight(8);
        grip.setCursor(Cursor.V_RESIZE);
        grip.getStyleClass().add("resize-grip-vertical");

        bottomContainer = new VBox(grip, consoleHeader, box);
        bottomContainer.getStyleClass().add("console-panel");
        bottomContainer.setPrefHeight(220);
        VBox.setVgrow(box, Priority.ALWAYS);
        box.setMaxHeight(Double.MAX_VALUE);

        grip.setOnMousePressed(this::beginBottomResize);
        grip.setOnMouseDragged(this::resizeBottom);

        requests.setMinHeight(0);
        responses.setMinHeight(0);
        horizontal.setMinHeight(0);
        box.setMinHeight(0);
        root.setBottom(bottomContainer);
    }
    private void beginBottomResize(MouseEvent event) {
        dragStartY = event.getScreenY();
        dragStartHeight = bottomContainer.getHeight();
    }

    private void resizeBottom(MouseEvent event) {
        double newHeight = dragStartHeight + dragStartY - event.getScreenY();
        double maxHeight = root.getHeight()
                - root.getTop().getBoundsInParent().getHeight() - 120;

        bottomContainer.setPrefHeight(
                Math.max(0, Math.min(newHeight, maxHeight))

        );
    }
    //******* getter *********/
    public ToggleButton getToggle() {
        return toggle;
    }

    public TextArea getRequests() {
        return requests;
    }

    public TextArea getResponses() {
        return responses;
    }
}
