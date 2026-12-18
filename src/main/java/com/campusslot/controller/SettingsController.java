package com.campusslot.controller;

import com.campusslot.AppContext;
import com.campusslot.exception.ValidationException;
import java.io.File;
import java.time.LocalDate;
import javafx.fxml.FXML;
import javafx.scene.control.Label;
import javafx.stage.FileChooser;

/** Settings: database backup and demonstration data. */
public class SettingsController {

    private final AppContext app;

    @FXML private Label statusLabel;

    public SettingsController(AppContext app) {
        this.app = app;
    }

    @FXML
    private void backupDatabase() {
        FileChooser chooser = new FileChooser();
        chooser.setTitle("Save database backup");
        chooser.setInitialFileName("campusslot-backup-" + LocalDate.now(app.clock()) + ".db");
        chooser.getExtensionFilters().add(new FileChooser.ExtensionFilter("SQLite database", "*.db"));
        File target = chooser.showSaveDialog(statusLabel.getScene().getWindow());
        if (target == null) {
            return;
        }
        Ui.attempt(() -> {
            // The save dialog has already asked before replacing an existing file.
            if (target.exists() && !target.delete()) {
                throw new ValidationException("The existing file " + target + " could not be replaced.");
            }
            app.database().backupTo(target.toPath());
            statusLabel.setText("Backup saved to " + target.getAbsolutePath());
        });
    }

    @FXML
    private void loadDemoData() {
        if (Ui.confirm("Replace all data with demonstration data?",
                "Every room, student and booking currently stored will be deleted. This cannot be undone.")) {
            Ui.attempt(() -> {
                app.demoDataService().load();
                statusLabel.setText("Demonstration data loaded.");
            });
        }
    }
}
