package com.campusslot.controller;

import com.campusslot.AppContext;
import com.campusslot.model.Booking;
import com.campusslot.model.Student;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import javafx.collections.FXCollections;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Dialog;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;

/** Student management: search, register, edit, activate, deactivate and booking history. */
public class StudentController {

    private final AppContext app;

    @FXML private TextField searchField;
    @FXML private TableView<Student> table;
    @FXML private Button editButton;
    @FXML private Button activeButton;
    @FXML private Button historyButton;

    public StudentController(AppContext app) {
        this.app = app;
    }

    @FXML
    private void initialize() {
        table.getColumns().setAll(List.of(
                Ui.column("Student no.", 120, Student::getStudentNo),
                Ui.column("Name", 220, Student::getName),
                Ui.column("Email", 280, Student::getEmail),
                Ui.column("Status", 100, student -> student.isActive() ? "Active" : "Inactive")));
        table.setPlaceholder(Ui.placeholder("No students found. Register a student to get started."));

        searchField.textProperty().addListener((obs, old, text) -> refresh());
        var selected = table.getSelectionModel().selectedItemProperty();
        editButton.disableProperty().bind(selected.isNull());
        activeButton.disableProperty().bind(selected.isNull());
        historyButton.disableProperty().bind(selected.isNull());
        selected.addListener((obs, old, student) ->
                activeButton.setText(student != null && !student.isActive() ? "Activate" : "Deactivate"));
        refresh();
    }

    @FXML
    private void registerStudent() {
        showForm(null);
    }

    @FXML
    private void editStudent() {
        showForm(table.getSelectionModel().getSelectedItem());
    }

    @FXML
    private void toggleActive() {
        Student student = table.getSelectionModel().getSelectedItem();
        if (!student.isActive()) {
            Ui.attempt(() -> app.studentService().activate(student.getId()));
        } else if (Ui.confirm("Deactivate " + student.getName() + "?",
                "The student can no longer make bookings. Their booking history is kept.")) {
            Ui.attempt(() -> app.studentService().deactivate(student.getId()));
        }
        refresh();
    }

    @FXML
    private void viewHistory() {
        Student student = table.getSelectionModel().getSelectedItem();
        LocalDateTime now = LocalDateTime.now(app.clock());
        TableView<Booking> history = new TableView<>(FXCollections.observableArrayList(
                app.studentService().bookingHistory(student.getId())));
        history.getColumns().setAll(List.of(
                Ui.column("When", 240, booking -> Ui.dateAndTime(booking.getSlot())),
                Ui.column("Room", 150, booking -> booking.getRoom().getName()),
                Ui.column("Attendees", 80, booking -> String.valueOf(booking.getAttendees())),
                Ui.column("Status", 100, booking -> Ui.status(booking, now))));
        history.setPlaceholder(Ui.placeholder("This student has not made any bookings."));
        history.setPrefSize(600, 320);

        Dialog<ButtonType> dialog = new Dialog<>();
        dialog.setTitle("Booking history");
        dialog.setHeaderText(student.toString());
        dialog.getDialogPane().getStylesheets().addAll(Views.stylesheets());
        dialog.getDialogPane().setContent(history);
        dialog.getDialogPane().getButtonTypes().add(ButtonType.CLOSE);
        dialog.showAndWait();
    }

    /** Opens the student form; {@code student} is null when registering. */
    private void showForm(Student student) {
        TextField number = new TextField();
        TextField name = new TextField();
        TextField email = new TextField();
        email.setPrefColumnCount(24);
        if (student != null) {
            number.setText(student.getStudentNo());
            number.setDisable(true);
            name.setText(student.getName());
            email.setText(student.getEmail());
        }
        Ui.formDialog(student == null ? "Register student" : "Edit student", "Save",
                Ui.form("Student no.", number, "Name", name, "Email", email),
                () -> Optional.of(student == null
                        ? app.studentService().register(number.getText(), name.getText(), email.getText())
                        : app.studentService().update(student.getId(), name.getText(), email.getText())))
                .ifPresent(saved -> refresh());
    }

    private void refresh() {
        table.setItems(FXCollections.observableArrayList(app.studentService().search(searchField.getText())));
    }
}
