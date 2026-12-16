package de.tierschutzvereinpangea.dogvision.gui;
import javafx.application.Application;
import javafx.scene.Scene;
import javafx.stage.Stage;

import java.util.Objects;

/**
 * Diese Klasse erzeugt die Objekte die den Inhalt des Fensters und die Steuerung der darin enthaltenen Elemente übernehmen
 *
 */
public class DogBreedGUI extends Application{

    @Override
    public void start(Stage primaryStage) throws Exception {
        DogBreedMainView mainView = new DogBreedMainView();
        new DogBreedMainController(mainView);

        Scene scene = new Scene(mainView.getRoot(), 1040, 720);
        scene.getStylesheets().add(Objects.requireNonNull(
                getClass().getResource("dog-breed.css"), "Stylesheet dog-breed.css fehlt"
        ).toExternalForm());

        primaryStage.setTitle("Dog Breed Explorer");
        primaryStage.setMinWidth(800);
        primaryStage.setMinHeight(560);
        primaryStage.setScene(scene);
        primaryStage.show();
    }

    public static void main(String[] args) {
        launch(DogBreedGUI.class);
    }
}
