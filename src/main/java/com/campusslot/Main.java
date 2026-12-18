package com.campusslot;

import com.campusslot.controller.Views;
import com.campusslot.database.DatabaseManager;
import java.nio.file.Path;
import java.time.Clock;
import javafx.application.Application;
import javafx.scene.Scene;
import javafx.stage.Stage;

/**
 * JavaFX entry point. The database lives in {@code data/campusslot.db} under the working
 * directory unless the {@code campusslot.db} system property names another file.
 */
public class Main extends Application {

    private static final String DATABASE_PROPERTY = "campusslot.db";
    private static final String DEFAULT_DATABASE = "data/campusslot.db";

    private AppContext app;

    @Override
    public void start(Stage stage) {
        Path databaseFile = Path.of(System.getProperty(DATABASE_PROPERTY, DEFAULT_DATABASE));
        app = new AppContext(DatabaseManager.forFile(databaseFile), Clock.systemDefaultZone());

        Views.useTheme(app.settingsService().theme());
        Scene scene = new Scene(Views.load("main", app), 1180, 760);
        Views.apply(scene);
        stage.setTitle("CampusSlot");
        stage.setMinWidth(980);
        stage.setMinHeight(640);
        stage.setScene(scene);
        stage.show();
    }

    @Override
    public void stop() {
        if (app != null) {
            app.close();
        }
    }

    public static void main(String[] args) {
        launch(args);
    }
}
