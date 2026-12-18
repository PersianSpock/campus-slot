package com.campusslot.controller;

import com.campusslot.AppContext;
import com.campusslot.service.ReportExporter;
import com.campusslot.service.ReportSummary;
import com.campusslot.service.RoomUsage;
import java.io.File;
import java.time.LocalDate;
import java.util.List;
import java.util.Locale;
import javafx.collections.FXCollections;
import javafx.fxml.FXML;
import javafx.scene.chart.BarChart;
import javafx.scene.chart.XYChart;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Label;
import javafx.scene.control.TableView;
import javafx.stage.FileChooser;

/** Reports: figures for a date range, room usage, peak hours and CSV export. */
public class ReportsController {

    private static final int DEFAULT_RANGE_DAYS = 30;

    private final AppContext app;

    @FXML private DatePicker fromPicker;
    @FXML private DatePicker toPicker;
    @FXML private Label rangeError;
    @FXML private Label totalValue;
    @FXML private Label cancellationValue;
    @FXML private Label utilizationValue;
    @FXML private TableView<RoomUsage> usageTable;
    @FXML private BarChart<String, Number> peakChart;

    public ReportsController(AppContext app) {
        this.app = app;
    }

    @FXML
    private void initialize() {
        usageTable.getColumns().setAll(List.of(
                Ui.column("Room", 150, usage -> usage.room().getName()),
                Ui.column("Type", 130, usage -> usage.room().type().displayName()),
                Ui.column("Bookings", 80, usage -> String.valueOf(usage.bookings())),
                Ui.column("Booked hours", 100,
                        usage -> String.format(Locale.ENGLISH, "%.1f", usage.bookedMinutes() / 60.0)),
                Ui.column("Utilization", 90, usage -> Ui.percent(usage.utilization()))));
        usageTable.setPlaceholder(Ui.placeholder("No rooms to report on."));

        LocalDate today = LocalDate.now(app.clock());
        fromPicker.setValue(today.minusDays(DEFAULT_RANGE_DAYS - 1));
        toPicker.setValue(today);
        fromPicker.valueProperty().addListener((obs, old, date) -> refresh());
        toPicker.valueProperty().addListener((obs, old, date) -> refresh());
        refresh();
    }

    @FXML
    private void exportCsv() {
        FileChooser chooser = new FileChooser();
        chooser.setTitle("Export room usage");
        chooser.setInitialFileName("room-usage-" + fromPicker.getValue() + "-to-" + toPicker.getValue() + ".csv");
        chooser.getExtensionFilters().add(new FileChooser.ExtensionFilter("CSV files", "*.csv"));
        File target = chooser.showSaveDialog(usageTable.getScene().getWindow());
        if (target != null) {
            Ui.attempt(() -> {
                ReportExporter.exportRoomUsage(usageTable.getItems(), target.toPath());
                Ui.info("Report exported", "Saved to " + target.getAbsolutePath());
            });
        }
    }

    private void refresh() {
        LocalDate from = fromPicker.getValue();
        LocalDate to = toPicker.getValue();
        if (from == null || to == null || to.isBefore(from)) {
            rangeError.setText("The end date must not be before the start date.");
            return;
        }
        rangeError.setText("");

        ReportSummary summary = app.analyticsService().summary(from, to);
        totalValue.setText(String.valueOf(summary.totalBookings()));
        cancellationValue.setText(Ui.percent(summary.cancellationRate()));
        utilizationValue.setText(Ui.percent(summary.utilization()));
        usageTable.setItems(FXCollections.observableArrayList(app.analyticsService().roomUsage(from, to)));

        XYChart.Series<String, Number> series = new XYChart.Series<>();
        app.analyticsService().peakHours(from, to).forEach((hour, count) ->
                series.getData().add(new XYChart.Data<>(String.format("%02d:00", hour), count)));
        peakChart.getData().setAll(List.of(series));
    }
}
