package com.campusslot.controller;

import com.campusslot.AppContext;
import java.time.LocalDate;
import javafx.fxml.FXML;
import javafx.scene.control.Label;
import javafx.scene.control.ToggleButton;
import javafx.scene.layout.StackPane;

/** The application shell: header, sidebar navigation and the content area. */
public class MainController {

    private final AppContext app;

    @FXML private Label dateLabel;
    @FXML private StackPane content;
    @FXML private ToggleButton dashboardButton;
    @FXML private ToggleButton roomsButton;
    @FXML private ToggleButton studentsButton;
    @FXML private ToggleButton bookingsButton;
    @FXML private ToggleButton reportsButton;
    @FXML private ToggleButton settingsButton;

    public MainController(AppContext app) {
        this.app = app;
    }

    @FXML
    private void initialize() {
        dateLabel.setText(LocalDate.now(app.clock()).format(Ui.DATE));
        showDashboard();
    }

    @FXML
    private void showDashboard() {
        show("dashboard", dashboardButton);
    }

    @FXML
    private void showRooms() {
        show("rooms", roomsButton);
    }

    @FXML
    private void showStudents() {
        show("students", studentsButton);
    }

    @FXML
    private void showBookings() {
        show("bookings", bookingsButton);
    }

    @FXML
    private void showReports() {
        show("reports", reportsButton);
    }

    @FXML
    private void showSettings() {
        show("settings", settingsButton);
    }

    /** Reloads the screen each time, so it always shows current data. */
    private void show(String view, ToggleButton button) {
        button.setSelected(true);
        content.getChildren().setAll(Views.load(view, app));
    }
}
