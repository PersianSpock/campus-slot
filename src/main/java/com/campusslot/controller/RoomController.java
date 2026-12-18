package com.campusslot.controller;

import com.campusslot.AppContext;
import com.campusslot.exception.ValidationException;
import com.campusslot.model.Booking;
import com.campusslot.model.Room;
import com.campusslot.model.RoomType;
import com.campusslot.service.RoomFilter;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import javafx.collections.FXCollections;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonType;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Dialog;
import javafx.scene.control.ListView;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.layout.VBox;

/** Room management: search, filter, create, edit, archive and per-room schedules. */
public class RoomController {

    private static final String ALL_BUILDINGS = "All buildings";

    private final AppContext app;

    @FXML private TextField searchField;
    @FXML private ComboBox<RoomType> typeFilter;
    @FXML private ComboBox<String> buildingFilter;
    @FXML private TextField capacityFilter;
    @FXML private CheckBox archivedFilter;
    @FXML private TableView<Room> table;
    @FXML private Button editButton;
    @FXML private Button archiveButton;
    @FXML private Button scheduleButton;

    public RoomController(AppContext app) {
        this.app = app;
    }

    @FXML
    private void initialize() {
        table.getColumns().setAll(List.of(
                Ui.column("Name", 150, Room::getName),
                Ui.column("Type", 130, room -> room.type().displayName()),
                Ui.column("Building", 140, Room::getBuilding),
                Ui.column("Capacity", 80, room -> String.valueOf(room.getCapacity())),
                Ui.column("Max booking", 100, room -> Ui.duration(room.maxBookingDuration())),
                Ui.column("Cleanup", 80, room -> Ui.duration(room.cleanupDuration())),
                Ui.column("Equipment", 230, room -> String.join(", ", room.getEquipment())),
                Ui.column("Status", 90, room -> room.isActive() ? "Active" : "Archived")));
        table.setPlaceholder(Ui.placeholder("No rooms match. Add a room or clear the filters."));

        typeFilter.setItems(FXCollections.observableArrayList(RoomType.values()));
        typeFilter.setPromptText("All types");
        reloadBuildings();

        searchField.textProperty().addListener((obs, old, text) -> refresh());
        capacityFilter.textProperty().addListener((obs, old, text) -> refresh());
        typeFilter.valueProperty().addListener((obs, old, type) -> refresh());
        buildingFilter.valueProperty().addListener((obs, old, building) -> refresh());
        archivedFilter.selectedProperty().addListener((obs, old, selected) -> refresh());

        var selected = table.getSelectionModel().selectedItemProperty();
        editButton.disableProperty().bind(selected.isNull());
        archiveButton.disableProperty().bind(selected.isNull());
        scheduleButton.disableProperty().bind(selected.isNull());
        selected.addListener((obs, old, room) ->
                archiveButton.setText(room != null && !room.isActive() ? "Restore" : "Archive"));
        refresh();
    }

    @FXML
    private void clearFilters() {
        searchField.clear();
        capacityFilter.clear();
        typeFilter.setValue(null);
        buildingFilter.setValue(ALL_BUILDINGS);
        archivedFilter.setSelected(false);
    }

    @FXML
    private void newRoom() {
        showForm(null);
    }

    @FXML
    private void editRoom() {
        showForm(table.getSelectionModel().getSelectedItem());
    }

    @FXML
    private void toggleArchived() {
        Room room = table.getSelectionModel().getSelectedItem();
        if (!room.isActive()) {
            Ui.attempt(() -> app.roomService().restore(room.getId()));
        } else if (Ui.confirm("Archive " + room.getName() + "?",
                "The room can no longer be booked. Its booking history is kept.")) {
            Ui.attempt(() -> app.roomService().archive(room.getId()));
        }
        refresh();
    }

    @FXML
    private void viewSchedule() {
        Room room = table.getSelectionModel().getSelectedItem();
        DatePicker date = new DatePicker(LocalDate.now(app.clock()));
        ListView<String> bookings = new ListView<>();
        bookings.setPrefSize(420, 240);
        bookings.setPlaceholder(Ui.placeholder("No bookings on this day."));
        Runnable load = () -> bookings.setItems(FXCollections.observableArrayList(
                app.bookingService().roomSchedule(room.getId(), date.getValue()).stream()
                        .map(RoomController::describe)
                        .toList()));
        date.valueProperty().addListener((obs, old, day) -> load.run());
        load.run();

        Dialog<ButtonType> dialog = new Dialog<>();
        dialog.setTitle("Schedule");
        dialog.setHeaderText(room.getName() + " - " + room.type().displayName());
        dialog.getDialogPane().getStylesheets().addAll(Views.stylesheets());
        dialog.getDialogPane().setContent(new VBox(10, date, bookings));
        dialog.getDialogPane().getButtonTypes().add(ButtonType.CLOSE);
        dialog.showAndWait();
    }

    private static String describe(Booking booking) {
        return Ui.timeRange(booking.getSlot()) + "   " + booking.getStudent()
                + ", " + booking.getAttendees() + " attendee(s)";
    }

    /** Opens the room form; {@code room} is null when creating. */
    private void showForm(Room room) {
        ComboBox<RoomType> type = new ComboBox<>(FXCollections.observableArrayList(RoomType.values()));
        TextField name = new TextField();
        TextField building = new TextField();
        TextField capacity = new TextField();
        TextField equipment = new TextField();
        equipment.setPromptText("Comma separated, e.g. Projector, Whiteboard");
        equipment.setPrefColumnCount(26);
        if (room != null) {
            type.setValue(room.type());
            type.setDisable(true);
            name.setText(room.getName());
            building.setText(room.getBuilding());
            capacity.setText(String.valueOf(room.getCapacity()));
            equipment.setText(String.join(", ", room.getEquipment()));
        }

        Ui.formDialog(room == null ? "New room" : "Edit room", "Save", Ui.form(
                "Type", type, "Name", name, "Building", building,
                "Capacity", capacity, "Equipment", equipment), () -> {
            if (type.getValue() == null) {
                throw new ValidationException("Choose a room type.");
            }
            int seats = Ui.parseInt(capacity, "Capacity");
            List<String> items = Arrays.asList(equipment.getText().split(","));
            return Optional.of(room == null
                    ? app.roomService().create(type.getValue(), name.getText(), building.getText(), seats, items)
                    : app.roomService().update(room.getId(), name.getText(), building.getText(), seats, items));
        }).ifPresent(saved -> {
            reloadBuildings();
            refresh();
        });
    }

    private void reloadBuildings() {
        String current = buildingFilter.getValue();
        List<String> options = new ArrayList<>(List.of(ALL_BUILDINGS));
        options.addAll(app.roomService().buildings());
        buildingFilter.setItems(FXCollections.observableArrayList(options));
        buildingFilter.setValue(options.contains(current) ? current : ALL_BUILDINGS);
    }

    private void refresh() {
        Integer minCapacity = null;
        try {
            if (!capacityFilter.getText().isBlank()) {
                minCapacity = Integer.parseInt(capacityFilter.getText().trim());
            }
            capacityFilter.getStyleClass().remove("invalid");
        } catch (NumberFormatException e) {
            if (!capacityFilter.getStyleClass().contains("invalid")) {
                capacityFilter.getStyleClass().add("invalid");
            }
        }
        String building = ALL_BUILDINGS.equals(buildingFilter.getValue()) ? null : buildingFilter.getValue();
        table.setItems(FXCollections.observableArrayList(app.roomService().search(new RoomFilter(
                searchField.getText(), typeFilter.getValue(), building, minCapacity,
                archivedFilter.isSelected()))));
    }
}
