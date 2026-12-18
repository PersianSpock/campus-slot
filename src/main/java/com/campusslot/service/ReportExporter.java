package com.campusslot.service;

import com.campusslot.exception.CampusSlotException;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/** Writes report data as CSV. */
public final class ReportExporter {

    private static final String HEADER =
            "Room,Type,Building,Capacity,Bookings,Booked hours,Utilization %";

    private ReportExporter() {
    }

    public static void exportRoomUsage(List<RoomUsage> usage, Path target) {
        List<String> lines = new ArrayList<>();
        lines.add(HEADER);
        usage.stream().map(ReportExporter::toLine).forEach(lines::add);
        try {
            Files.write(target, lines, StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new CampusSlotException("The report could not be written to " + target + ".", e);
        }
    }

    private static String toLine(RoomUsage usage) {
        return Stream.of(
                        usage.room().getName(),
                        usage.room().type().displayName(),
                        usage.room().getBuilding(),
                        String.valueOf(usage.room().getCapacity()),
                        String.valueOf(usage.bookings()),
                        String.format(Locale.ROOT, "%.2f", usage.bookedMinutes() / 60.0),
                        String.format(Locale.ROOT, "%.1f", usage.utilization() * 100))
                .map(ReportExporter::escape)
                .collect(Collectors.joining(","));
    }

    /** Quotes a field that contains a comma, a quote or a line break. */
    private static String escape(String field) {
        if (field.contains(",") || field.contains("\"") || field.contains("\n")) {
            return "\"" + field.replace("\"", "\"\"") + "\"";
        }
        return field;
    }
}
