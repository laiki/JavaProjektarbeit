package de.tierschutzvereinpangea.dogvision.gui;

import javafx.geometry.HPos;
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
 * Die Logik / die Funktion der widgets wird von einer Controller Klasse gesteuert die hir nicht bekannt ist.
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

    Label title = new Label("Dog Breed lister");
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
    public DogBreedMainView() {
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
//        GridPane topBar = new GridPane();
//        topBar.setPadding(new Insets(8, 20,8, 20));
//        ColumnConstraints left = new ColumnConstraints(100);
//        ColumnConstraints middle = new ColumnConstraints();
//        middle.setHgrow(Priority.ALWAYS);
//        ColumnConstraints right = new ColumnConstraints(100);
//        topBar.getColumnConstraints().addAll(left, middle, right);
//
//        topBar.add(title, 1, 0);
//        topBar.add(toggle, 2, 0);
//        GridPane.setHalignment(title, HPos.CENTER);
//        GridPane.setHalignment(toggle, HPos.RIGHT);
//
        StackPane topBar = new StackPane(title, toggle);
        StackPane.setAlignment(title, Pos.CENTER);
        StackPane.setAlignment(toggle, Pos.CENTER_RIGHT);
        StackPane.setMargin(toggle, new Insets(0, 20, 0, 0));

        root.setTop(topBar);
    }
    private void createLeft(){
        Region spacer = new Region();
        VBox content = new VBox(8, breedSelector, spacer, breedSearchField);
        content.setPadding(new Insets(8));
        content.setMinWidth(0);
        content.setMaxWidth(Double.MAX_VALUE);
        content.setFillWidth(true);
        VBox.setVgrow(spacer, Priority.ALWAYS);
        breedSelector.setMinHeight(20);
        breedSelector.setMinWidth(0);
        breedSelector.setMaxWidth(Double.MAX_VALUE);
        breedSearchField.setPromptText("Rasse suchen");
        breedSearchField.setMinWidth(0);
        breedSearchField.setMaxWidth(Double.MAX_VALUE);

        Region grip = new Region();
        grip.setMinWidth(8);
        grip.setPrefWidth(8);
        grip.setMaxWidth(8);
        grip.setCursor(Cursor.H_RESIZE);
        grip.setStyle("-fx-background-color: #999999;");

        leftContainer = new HBox(content, grip);
        leftContainer.setPrefWidth(50);
        leftContainer.setMinWidth(0);
        leftContainer.setStyle("-fx-border-color: gray; -fx-border-width: 1;");
        HBox.setHgrow(content, Priority.ALWAYS);

        grip.setOnMousePressed(this::beginLeftResize);
        grip.setOnMouseDragged(this::resizeLeft);

        root.setLeft(leftContainer);
    }
    private void createCenter(){
        StackPane imageArea = new StackPane(mainImageView);

        mainImageView.setPreserveRatio(true);
        mainImageView.fitWidthProperty().bind(imageArea.widthProperty());
        mainImageView.fitHeightProperty().bind(imageArea.heightProperty());

        thumbnailPane.setPadding(new Insets(8));
        thumbnailPane.setHgap(8);
        thumbnailPane.setVgap(8);
        thumbnailPane.setPrefTileWidth(120);
        thumbnailPane.setPrefTileHeight(90);

        ScrollPane gallery = new ScrollPane(thumbnailPane);
        gallery.setFitToWidth(true);

        SplitPane center = new SplitPane(imageArea, gallery);
        center.setOrientation(Orientation.VERTICAL);
        center.setDividerPositions(0.7);

        imageArea.setMinHeight(0);
        gallery.setMinHeight(0);
        root.setCenter(center);
    }

    private void createRight() {
        VBox navigation = new VBox(8, previousButton, nextButton);
        navigation.setAlignment(Pos.BOTTOM_CENTER);

        BorderPane rightPanel = new BorderPane();
        rightPanel.setPadding(new Insets(8));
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
                Math.max(50, Math.min(newWidth, maxWidth))
        );
    }
    private void createBottom(){
        requests.setEditable(false);
        requests.setWrapText(true);
        responses.setEditable(false);
        responses.setWrapText(true);
        SplitPane horizontal = new SplitPane(new StackPane(requests), new StackPane(responses));
        horizontal.setOrientation(Orientation.HORIZONTAL);
        horizontal.setDividerPositions(0.5);

        HBox box = new HBox(horizontal);
        HBox.setHgrow(horizontal, Priority.ALWAYS);
        box.setPadding(new Insets(8));
        box.setStyle("-fx-border-color: gray; -fx-border-width: 1;");

        SplitPane vertical = new SplitPane(box);
        vertical.setOrientation(Orientation.VERTICAL);
        vertical.setDividerPositions(0.7);

        Region grip = new Region();
        grip.setMinHeight(8);
        grip.setPrefHeight(8);
        grip.setMaxHeight(8);
        grip.setCursor(Cursor.V_RESIZE);
        grip.setStyle("-fx-background-color: #999999;");

        bottomContainer = new VBox(grip, vertical);
        bottomContainer.setPrefHeight(0);
        VBox.setVgrow(vertical, Priority.ALWAYS);
        vertical.setMaxHeight(Double.MAX_VALUE);

        grip.setOnMousePressed(this::beginBottomResize);
        grip.setOnMouseDragged(this::resizeBottom);

        requests.setMinHeight(0);
        responses.setMinHeight(0);
        horizontal.setMinHeight(0);
        box.setMinHeight(0);
        vertical.setMinHeight(0);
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
