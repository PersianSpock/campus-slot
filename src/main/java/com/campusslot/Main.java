package com.campusslot;

import javafx.application.Application;
import javafx.scene.Scene;
import javafx.scene.control.Label;
import javafx.scene.layout.StackPane;
import javafx.stage.Stage;

/** JavaFX entry point for CampusSlot. */
public class Main extends Application {

    @Override
    public void start(Stage stage) {
        stage.setTitle("CampusSlot");
        stage.setScene(new Scene(new StackPane(new Label("CampusSlot")), 1100, 720));
        stage.show();
    }

    public static void main(String[] args) {
        launch(args);
    }
}
