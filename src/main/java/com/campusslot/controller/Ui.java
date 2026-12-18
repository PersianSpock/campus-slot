package com.campusslot.controller;

import com.campusslot.exception.CampusSlotException;
import com.campusslot.exception.ValidationException;
import com.campusslot.model.Booking;
import com.campusslot.model.TimeSlot;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.Optional;
import java.util.function.Function;
import java.util.function.Supplier;
import javafx.application.Platform;
import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.event.ActionEvent;
import javafx.scene.Node;
import javafx.scene.control.Alert;
import javafx.scene.control.Alert.AlertType;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonBar.ButtonData;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TextField;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.VBox;

/** Formatting, table and dialog helpers shared by the controllers. */
final class Ui {

    static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("EEE, d MMM yyyy", Locale.ENGLISH);
    static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm");

    private Ui() {
    }

    static String timeRange(TimeSlot slot) {
        return slot.start().format(TIME) + " - " + slot.end().format(TIME);
    }

    static String dateAndTime(TimeSlot slot) {
        return slot.date().format(DATE) + ", " + timeRange(slot);
    }

    static String duration(Duration duration) {
        long hours = duration.toHours();
        int minutes = duration.toMinutesPart();
        if (hours == 0) {
            return minutes + " min";
        }
        return minutes == 0 ? hours + " h" : hours + " h " + minutes + " min";
    }

    static String percent(double fraction) {
        return String.format(Locale.ENGLISH, "%.1f%%", fraction * 100);
    }

    /** The stored status, or "Completed" for a confirmed booking that has ended. */
    static String status(Booking booking, LocalDateTime now) {
        if (!booking.isConfirmed()) {
            return "Cancelled";
        }
        return booking.isUpcoming(now) ? "Confirmed" : "Completed";
    }

    static <T> TableColumn<T, String> column(String title, double width, Function<T, String> value) {
        TableColumn<T, String> column = new TableColumn<>(title);
        column.setPrefWidth(width);
        column.setCellValueFactory(cell -> new ReadOnlyStringWrapper(value.apply(cell.getValue())));
        return column;
    }

    static Label placeholder(String text) {
        Label label = new Label(text);
        label.getStyleClass().add("empty-state");
        return label;
    }

    static int parseInt(TextField field, String name) {
        try {
            return Integer.parseInt(field.getText().trim());
        } catch (NumberFormatException e) {
            throw new ValidationException(name + " must be a whole number.");
        }
    }

    /** A two-column form: labels on the left, inputs on the right. */
    static GridPane form(Object... labelsAndInputs) {
        GridPane grid = new GridPane();
        grid.getStyleClass().add("form");
        for (int i = 0; i < labelsAndInputs.length; i += 2) {
            grid.addRow(i / 2, new Label((String) labelsAndInputs[i]), (Node) labelsAndInputs[i + 1]);
        }
        return grid;
    }

    /**
     * Shows a form dialog that stays open until {@code onSubmit} succeeds.
     *
     * @param onSubmit returns the result, or empty to keep the dialog open; a
     *                 {@link CampusSlotException} it throws is shown inline under the form
     */
    static <T> Optional<T> formDialog(String title, String confirmText, Node form,
                                      Supplier<Optional<T>> onSubmit) {
        Label error = new Label();
        error.getStyleClass().add("form-error");
        error.setWrapText(true);
        error.setMaxWidth(380);
        error.managedProperty().bind(error.textProperty().isNotEmpty());

        ButtonType confirm = new ButtonType(confirmText, ButtonData.OK_DONE);
        Dialog<ButtonType> dialog = new Dialog<>();
        dialog.setTitle(title);
        dialog.setHeaderText(null);
        dialog.getDialogPane().getStylesheets().addAll(Views.stylesheets());
        dialog.getDialogPane().setContent(new VBox(12, form, error));
        // A dialog does not resize itself when its content grows, so without this the
        // error message would push the buttons out of the window.
        error.textProperty().addListener((obs, old, text) ->
                Platform.runLater(() -> dialog.getDialogPane().getScene().getWindow().sizeToScene()));
        dialog.getDialogPane().getButtonTypes().addAll(confirm, ButtonType.CANCEL);

        Object[] result = new Object[1];
        Button confirmButton = (Button) dialog.getDialogPane().lookupButton(confirm);
        confirmButton.addEventFilter(ActionEvent.ACTION, event -> {
            try {
                Optional<T> outcome = onSubmit.get();
                if (outcome.isPresent()) {
                    result[0] = outcome.get();
                    return;
                }
            } catch (CampusSlotException e) {
                error.setText(e.getMessage());
            }
            event.consume();
        });
        dialog.showAndWait();
        @SuppressWarnings("unchecked")
        T value = (T) result[0];
        return Optional.ofNullable(value);
    }

    /** Runs an action and reports a failure in an error dialog instead of crashing. */
    static void attempt(Runnable action) {
        try {
            action.run();
        } catch (CampusSlotException e) {
            alert(AlertType.ERROR, "Something went wrong", e.getMessage());
        }
    }

    static void info(String title, String message) {
        alert(AlertType.INFORMATION, title, message);
    }

    static boolean confirm(String title, String message) {
        Alert alert = new Alert(AlertType.CONFIRMATION, message, ButtonType.OK, ButtonType.CANCEL);
        alert.setTitle(title);
        alert.setHeaderText(title);
        alert.getDialogPane().getStylesheets().addAll(Views.stylesheets());
        return alert.showAndWait().filter(ButtonType.OK::equals).isPresent();
    }

    private static void alert(AlertType type, String title, String message) {
        Alert alert = new Alert(type, message, ButtonType.OK);
        alert.setTitle(title);
        alert.setHeaderText(title);
        alert.getDialogPane().getStylesheets().addAll(Views.stylesheets());
        alert.showAndWait();
    }
}
