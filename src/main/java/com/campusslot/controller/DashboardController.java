package com.campusslot.controller;

import com.campusslot.AppContext;
import com.campusslot.model.Booking;
import com.campusslot.service.DashboardStats;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;
import javafx.collections.FXCollections;
import javafx.fxml.FXML;
import javafx.scene.chart.BarChart;
import javafx.scene.chart.XYChart;
import javafx.scene.control.Label;
import javafx.scene.control.TableView;

/** The overview screen: headline figures, the week's utilization and upcoming reservations. */
public class DashboardController {

    private static final int UPCOMING_LIMIT = 8;
    private static final int CHART_DAYS = 7;
    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("EEE d", Locale.ENGLISH);

    private final AppContext app;

    @FXML private Label roomsValue;
    @FXML private Label studentsValue;
    @FXML private Label availableValue;
    @FXML private Label todayValue;
    @FXML private Label utilizationValue;
    @FXML private BarChart<String, Number> utilizationChart;
    @FXML private TableView<Booking> upcomingTable;

    public DashboardController(AppContext app) {
        this.app = app;
    }

    @FXML
    private void initialize() {
        upcomingTable.getColumns().setAll(List.of(
                Ui.column("When", 240, booking -> Ui.dateAndTime(booking.getSlot())),
                Ui.column("Room", 170, booking -> booking.getRoom().getName()),
                Ui.column("Student", 220, booking -> booking.getStudent().toString()),
                Ui.column("Attendees", 90, booking -> String.valueOf(booking.getAttendees()))));
        upcomingTable.setPlaceholder(Ui.placeholder("No upcoming reservations. Use New booking to add one."));
        refresh();
    }

    @FXML
    private void newBooking() {
        BookingDialog.create(app, LocalDate.now(app.clock())).ifPresent(booking -> refresh());
    }

    private void refresh() {
        DashboardStats stats = app.analyticsService().dashboard();
        roomsValue.setText(String.valueOf(stats.activeRooms()));
        studentsValue.setText(String.valueOf(stats.activeStudents()));
        availableValue.setText(String.valueOf(stats.roomsAvailableNow()));
        todayValue.setText(String.valueOf(stats.bookingsToday()));
        utilizationValue.setText(Ui.percent(stats.utilizationToday()));

        LocalDate today = LocalDate.now(app.clock());
        XYChart.Series<String, Number> series = new XYChart.Series<>();
        app.analyticsService().dailyUtilization(today.minusDays(CHART_DAYS - 1), today)
                .forEach((day, share) -> series.getData().add(new XYChart.Data<>(day.format(DAY), share * 100)));
        utilizationChart.getData().setAll(List.of(series));

        upcomingTable.setItems(FXCollections.observableArrayList(
                app.bookingService().findUpcoming().stream().limit(UPCOMING_LIMIT).toList()));
    }
}
