package de.tierschutzvereinpangea.dogvision.gui;

import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Parent;
import javafx.scene.control.Label;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;

public class DogBreedMainView {
    private final BorderPane root = new BorderPane();

    public DogBreedMainView() {
        createTop();

    }
    public Parent getRoot(){ return root; }
    private void createTop(){
        HBox top = new HBox(  new Label("Dog Breed lister") );
        top.setAlignment(Pos.CENTER);
        top.setPadding( new Insets(10));
        root.setTop(top);
    }
}
