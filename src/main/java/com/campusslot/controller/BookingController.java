package com.campusslot.controller;

import com.campusslot.AppContext;
import com.campusslot.model.Booking;
import com.campusslot.model.BookingPolicy;
import com.campusslot.model.Room;
import com.campusslot.model.TimeSlot;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import javafx.beans.binding.Bindings;
import javafx.beans.binding.BooleanBinding;
import javafx.collections.FXCollections;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Label;
import javafx.scene.control.TableView;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.ColumnConstraints;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.Priority;

/** Booking management: the daily calendar, the booking list, and create, reschedule and cancel. */
public class BookingController {

    private static final int ROOM_COLUMN_WIDTH = 130;
    private static final int SLOTS_PER_HOUR = 60 / TimeSlot.INCREMENT_MINUTES;
    private static final int SLOT_COUNT =
            (int) (BookingPolicy.operatingMinutesPerDay() / TimeSlot.INCREMENT_MINUTES);

    private final AppContext app;

    @FXML private DatePicker datePicker;
    @FXML private CheckBox allDatesBox;
    @FXML private GridPane calendar;
    @FXML private TableView<Booking> table;
    @FXML private Button rescheduleButton;
    @FXML private Button cancelButton;

    public BookingController(AppContext app) {
        this.app = app;
    }

    @FXML
    private void initialize() {
        table.getColumns().setAll(List.of(
                Ui.column("When", 240, booking -> Ui.dateAndTime(booking.getSlot())),
                Ui.column("Room", 150, booking -> booking.getRoom().getName()),
                Ui.column("Student", 220, booking -> booking.getStudent().toString()),
                Ui.column("Attendees", 90, booking -> String.valueOf(booking.getAttendees())),
                Ui.column("Status", 100, booking -> Ui.status(booking, now()))));
        table.setPlaceholder(Ui.placeholder("No bookings to show. Use New booking to add one."));

        BooleanBinding notUpcoming = Bindings.createBooleanBinding(() -> {
            Booking booking = table.getSelectionModel().getSelectedItem();
            return booking == null || !booking.isUpcoming(now());
        }, table.getSelectionModel().selectedItemProperty());
        rescheduleButton.disableProperty().bind(notUpcoming);
        cancelButton.disableProperty().bind(notUpcoming);

        calendar.getColumnConstraints().add(new ColumnConstraints(ROOM_COLUMN_WIDTH));
        for (int i = 0; i < SLOT_COUNT; i++) {
            ColumnConstraints slot = new ColumnConstraints();
            slot.setMinWidth(4);
            slot.setPrefWidth(16);
            slot.setHgrow(Priority.ALWAYS);
            calendar.getColumnConstraints().add(slot);
        }

        datePicker.setValue(LocalDate.now(app.clock()));
        datePicker.valueProperty().addListener((obs, old, date) -> refresh());
        allDatesBox.selectedProperty().addListener((obs, old, selected) -> refresh());
        refresh();
    }

    @FXML
    private void previousDay() {
        datePicker.setValue(datePicker.getValue().minusDays(1));
    }

    @FXML
    private void nextDay() {
        datePicker.setValue(datePicker.getValue().plusDays(1));
    }

    @FXML
    private void today() {
        datePicker.setValue(LocalDate.now(app.clock()));
    }

    @FXML
    private void newBooking() {
        BookingDialog.create(app, datePicker.getValue()).ifPresent(this::showDayOf);
    }

    @FXML
    private void rescheduleBooking() {
        BookingDialog.reschedule(app, table.getSelectionModel().getSelectedItem()).ifPresent(this::showDayOf);
    }

    @FXML
    private void cancelBooking() {
        Booking booking = table.getSelectionModel().getSelectedItem();
        if (Ui.confirm("Cancel this booking?", booking.getRoom().getName() + ", "
                + Ui.dateAndTime(booking.getSlot()) + "\n" + booking.getStudent())) {
            Ui.attempt(() -> app.bookingService().cancel(booking.getId()));
            refresh();
        }
    }

    /** Jumps to the day of a booking that was just made or moved. */
    private void showDayOf(Booking booking) {
        if (booking.getSlot().date().equals(datePicker.getValue())) {
            refresh();
        } else {
            datePicker.setValue(booking.getSlot().date());
        }
    }

    private void refresh() {
        List<Booking> dayBookings = app.bookingService().findOn(datePicker.getValue());
        table.setItems(FXCollections.observableArrayList(
                allDatesBox.isSelected() ? app.bookingService().findAll() : dayBookings));
        drawCalendar(dayBookings);
    }

    /** Draws one row per active room: green when free, amber when reserved, grey during cleanup. */
    private void drawCalendar(List<Booking> dayBookings) {
        calendar.getChildren().clear();
        for (int hour = 0; hour < SLOT_COUNT / SLOTS_PER_HOUR; hour++) {
            Label label = new Label(BookingPolicy.OPENING.plusHours(hour).format(Ui.TIME));
            label.getStyleClass().add("calendar-hour");
            calendar.add(label, 1 + hour * SLOTS_PER_HOUR, 0, SLOTS_PER_HOUR, 1);
        }

        List<Room> rooms = app.roomService().findActive();
        for (int i = 0; i < rooms.size(); i++) {
            Room room = rooms.get(i);
            int row = i + 1;
            Label name = new Label(room.getName());
            name.getStyleClass().add("calendar-room");
            calendar.add(name, 0, row);
            calendar.add(block("slot-free", null), 1, row, SLOT_COUNT, 1);

            dayBookings.stream()
                    .filter(booking -> booking.isConfirmed() && booking.getRoom().equals(room))
                    .forEach(booking -> addBooking(booking, row));
        }
        if (rooms.isEmpty()) {
            calendar.add(Ui.placeholder("No active rooms. Add rooms on the Rooms screen."), 0, 1, SLOT_COUNT + 1, 1);
        }
    }

    private void addBooking(Booking booking, int row) {
        TimeSlot slot = booking.getSlot();
        int start = slotIndex(slot.start());
        int length = slotsIn(slot.duration());
        Label reserved = block("slot-booked", booking.getStudent().getName());
        Tooltip.install(reserved, new Tooltip(Ui.timeRange(slot) + "\n" + booking.getStudent()
                + "\n" + booking.getAttendees() + " attendee(s)"));
        calendar.add(reserved, 1 + start, row, length, 1);

        // Cleanup may run past closing time; only the part inside opening hours is drawn.
        int cleanup = Math.min(slotsIn(booking.getRoom().cleanupDuration()), SLOT_COUNT - start - length);
        if (cleanup > 0) {
            Label cleaning = block("slot-cleanup", null);
            Tooltip.install(cleaning, new Tooltip("Cleanup"));
            calendar.add(cleaning, 1 + start + length, row, cleanup, 1);
        }
    }

    private static Label block(String styleClass, String text) {
        Label block = new Label(text);
        block.getStyleClass().addAll("slot", styleClass);
        block.setMinWidth(0);
        block.setMaxWidth(Double.MAX_VALUE);
        return block;
    }

    private static int slotIndex(LocalDateTime moment) {
        return slotsIn(Duration.between(moment.toLocalDate().atTime(BookingPolicy.OPENING), moment));
    }

    private static int slotsIn(Duration duration) {
        return (int) (duration.toMinutes() / TimeSlot.INCREMENT_MINUTES);
    }

    private LocalDateTime now() {
        return LocalDateTime.now(app.clock());
    }
}
