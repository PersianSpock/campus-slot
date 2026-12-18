package com.campusslot.controller;

import com.campusslot.AppContext;
import com.campusslot.exception.BookingConflictException;
import com.campusslot.exception.ValidationException;
import com.campusslot.model.Booking;
import com.campusslot.model.BookingPolicy;
import com.campusslot.model.Room;
import com.campusslot.model.Student;
import com.campusslot.model.TimeSlot;
import com.campusslot.service.Suggestion;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;
import javafx.collections.FXCollections;
import javafx.scene.control.ButtonBar.ButtonData;
import javafx.scene.control.ButtonType;
import javafx.scene.control.ComboBox;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.ListView;
import javafx.scene.control.TextField;
import javafx.scene.layout.VBox;
import javafx.util.StringConverter;

/**
 * The booking form, used both to create and to reschedule a booking. When the request
 * clashes with an existing booking it offers the smart scheduling suggestions.
 */
final class BookingDialog {

    /** The longest duration offered; each room type then applies its own limit. */
    private static final Duration LONGEST_BOOKING = Duration.ofHours(4);

    private final AppContext app;
    /** The booking being rescheduled, or null when creating a new one. */
    private final Booking existing;

    private final ComboBox<Student> studentBox = new ComboBox<>();
    private final ComboBox<Room> roomBox = new ComboBox<>();
    private final DatePicker datePicker = new DatePicker();
    private final ComboBox<LocalTime> startBox = new ComboBox<>();
    private final ComboBox<Duration> durationBox = new ComboBox<>();
    private final TextField attendeesField = new TextField("1");

    private BookingDialog(AppContext app, Booking existing, LocalDate initialDate) {
        this.app = app;
        this.existing = existing;
        configureInputs(initialDate);
    }

    /** Opens the form for a new booking on {@code date}. Returns the booking if one was made. */
    static Optional<Booking> create(AppContext app, LocalDate date) {
        return new BookingDialog(app, null, date).show("New booking", "Book");
    }

    /** Opens the form to move {@code booking}. Returns the booking if it was moved. */
    static Optional<Booking> reschedule(AppContext app, Booking booking) {
        return new BookingDialog(app, booking, booking.getSlot().date())
                .show("Reschedule booking", "Reschedule");
    }

    private Optional<Booking> show(String title, String confirmText) {
        Optional<Booking> result = Ui.formDialog(title, confirmText, Ui.form(
                "Student", studentBox, "Room", roomBox, "Date", datePicker,
                "Start", startBox, "Duration", durationBox, "Attendees", attendeesField), this::submit);
        result.ifPresent(booking -> Ui.info(existing == null ? "Booking confirmed" : "Booking rescheduled",
                booking.getRoom().getName() + " (" + booking.getRoom().getBuilding() + ")\n"
                        + Ui.dateAndTime(booking.getSlot()) + "\n"
                        + booking.getStudent() + ", " + booking.getAttendees() + " attendee(s)"));
        return result;
    }

    private void configureInputs(LocalDate initialDate) {
        studentBox.setItems(FXCollections.observableArrayList(app.studentService().findActive()));
        roomBox.setItems(FXCollections.observableArrayList(app.roomService().findActive()));
        roomBox.setConverter(new StringConverter<>() {
            @Override
            public String toString(Room room) {
                return room == null ? "" : room.getName() + " - " + room.type().displayName()
                        + ", " + room.getCapacity() + " seats";
            }

            @Override
            public Room fromString(String text) {
                return null;
            }
        });

        startBox.setItems(FXCollections.observableArrayList(Stream
                .iterate(BookingPolicy.OPENING, time -> time.isBefore(BookingPolicy.CLOSING),
                        time -> time.plusMinutes(TimeSlot.INCREMENT_MINUTES))
                .toList()));
        durationBox.setItems(FXCollections.observableArrayList(Stream
                .iterate(BookingPolicy.MIN_DURATION, length -> length.compareTo(LONGEST_BOOKING) <= 0,
                        length -> length.plusMinutes(TimeSlot.INCREMENT_MINUTES))
                .toList()));
        durationBox.setConverter(new StringConverter<>() {
            @Override
            public String toString(Duration length) {
                return length == null ? "" : Ui.duration(length);
            }

            @Override
            public Duration fromString(String text) {
                return null;
            }
        });

        datePicker.setValue(initialDate);
        if (existing == null) {
            startBox.setValue(nextStart());
            durationBox.setValue(Duration.ofHours(1));
        } else {
            studentBox.setItems(FXCollections.observableArrayList(existing.getStudent()));
            roomBox.setItems(FXCollections.observableArrayList(existing.getRoom()));
            studentBox.setValue(existing.getStudent());
            roomBox.setValue(existing.getRoom());
            startBox.setValue(existing.getSlot().start().toLocalTime());
            durationBox.setValue(existing.getSlot().duration());
            attendeesField.setText(String.valueOf(existing.getAttendees()));
            studentBox.setDisable(true);
            roomBox.setDisable(true);
            attendeesField.setDisable(true);
        }
    }

    /** The next 15-minute boundary today, or opening time if the campus is closed. */
    private LocalTime nextStart() {
        LocalTime now = LocalTime.now(app.clock());
        return startBox.getItems().stream()
                .filter(time -> !time.isBefore(now))
                .findFirst()
                .orElse(BookingPolicy.OPENING);
    }

    private Optional<Booking> submit() {
        Student student = studentBox.getValue();
        Room room = roomBox.getValue();
        if (student == null || room == null || datePicker.getValue() == null
                || startBox.getValue() == null || durationBox.getValue() == null) {
            throw new ValidationException("Choose a student, a room, a date, a start time and a duration.");
        }
        int attendees = Ui.parseInt(attendeesField, "Attendees");
        LocalDateTime start = datePicker.getValue().atTime(startBox.getValue());
        TimeSlot slot = new TimeSlot(start, start.plus(durationBox.getValue()));
        try {
            return Optional.of(book(student, room, slot, attendees));
        } catch (BookingConflictException conflict) {
            return chooseAlternative(conflict, student, room, slot, attendees)
                    .map(choice -> book(student, choice.room(), choice.slot(), attendees));
        }
    }

    private Booking book(Student student, Room room, TimeSlot slot, int attendees) {
        return existing == null
                ? app.bookingService().create(student.getId(), room.getId(), slot, attendees)
                : app.bookingService().reschedule(existing.getId(), slot);
    }

    /** Shows the conflict and the ranked alternatives; returns the one the operator picks. */
    private Optional<Suggestion> chooseAlternative(BookingConflictException conflict, Student student,
                                                   Room room, TimeSlot slot, int attendees) {
        Long ignoredId = existing == null ? null : existing.getId();
        List<Suggestion> suggestions = app.schedulingService()
                .suggestAlternatives(student, room, slot, attendees, ignoredId).stream()
                // A reschedule keeps its room, so only later slots in that room apply.
                .filter(suggestion -> existing == null || suggestion.room().equals(room))
                .toList();

        Label reason = new Label(conflict.getMessage());
        reason.getStyleClass().add("form-error");
        reason.setWrapText(true);

        ListView<Suggestion> list = new ListView<>(FXCollections.observableArrayList(suggestions));
        list.setPrefSize(520, 190);
        list.setPlaceholder(Ui.placeholder("No suitable alternative is free today or tomorrow."));
        list.setCellFactory(view -> new ListCell<>() {
            @Override
            protected void updateItem(Suggestion suggestion, boolean empty) {
                super.updateItem(suggestion, empty);
                setText(empty || suggestion == null ? null
                        : describe(suggestion, getIndex() + 1, slot.date()));
            }
        });
        list.getSelectionModel().selectFirst();

        ButtonType bookSelected = new ButtonType("Book selected", ButtonData.OK_DONE);
        Dialog<ButtonType> dialog = new Dialog<>();
        dialog.setTitle("Requested slot unavailable");
        dialog.setHeaderText(room.getName() + ", " + Ui.dateAndTime(slot));
        dialog.getDialogPane().getStylesheets().addAll(Views.stylesheets());
        dialog.getDialogPane().setContent(new VBox(10, reason, new Label("Suggested alternatives"), list));
        dialog.getDialogPane().getButtonTypes().addAll(bookSelected, ButtonType.CANCEL);
        dialog.getDialogPane().lookupButton(bookSelected)
                .disableProperty().bind(list.getSelectionModel().selectedItemProperty().isNull());

        return dialog.showAndWait()
                .filter(bookSelected::equals)
                .map(button -> list.getSelectionModel().getSelectedItem());
    }

    private static String describe(Suggestion suggestion, int rank, LocalDate requestedDate) {
        TimeSlot slot = suggestion.slot();
        String when = slot.date().equals(requestedDate)
                ? Ui.timeRange(slot) : Ui.dateAndTime(slot);
        String wait = suggestion.waitingTime().isZero()
                ? "same time" : Ui.duration(suggestion.waitingTime()) + " later";
        return rank + ".  " + suggestion.room().getName() + "   " + when
                + "   (" + wait + ", " + suggestion.excessCapacity() + " spare seats)";
    }
}
