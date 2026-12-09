package de.tierschutzvereinpangea.dogvision.gui;
import javafx.application.Application;
import javafx.scene.Scene;
import javafx.stage.Stage;

public class DogBreedGUI extends Application{


    @Override
    public void start(Stage primaryStage) throws Exception {
        DogBreedMainView mainView = new DogBreedMainView();

        primaryStage.setTitle("Projektarbeit");
        primaryStage.setScene( new Scene(mainView.getRoot(), 600, 600) );
        primaryStage.show();
    }

    public static void main(String[] args) {
        launch();
    }
}
