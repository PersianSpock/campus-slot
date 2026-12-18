package com.campusslot.service;

import static com.campusslot.TestSupport.TODAY;
import static com.campusslot.TestSupport.slot;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.campusslot.AppContext;
import com.campusslot.TestSupport;
import com.campusslot.TestSupport.MutableClock;
import com.campusslot.exception.ValidationException;
import com.campusslot.model.Booking;
import com.campusslot.model.BookingPolicy;
import com.campusslot.model.Room;
import com.campusslot.model.RoomType;
import com.campusslot.model.Student;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class AnalyticsServiceTest {

    private static final double TOLERANCE = 1e-9;

    private MutableClock clock;
    private AppContext app;
    private AnalyticsService analytics;
    private Student ada;
    private Student ben;
    private Room study;
    private Room lab;

    @BeforeEach
    void setUp() {
        clock = TestSupport.clock();
        app = TestSupport.inMemoryApp(clock);
        analytics = app.analyticsService();
        ada = app.studentService().register("S1001", "Ada Park", "ada@campus.edu");
        ben = app.studentService().register("S1002", "Ben Osei", "ben@campus.edu");
        study = app.roomService().create(RoomType.STUDY_ROOM, "Study 1", "Library", 4, List.of());
        lab = app.roomService().create(RoomType.COMPUTER_LAB, "Lab, \"A\"", "Turing", 20, List.of());

        // Today: study 10-12 (2 h), lab 10-13 (3 h), lab 14-15 cancelled. Tomorrow: study 09-10 (1 h).
        app.bookingService().create(ada.getId(), study.getId(), slot("10:00", "12:00"), 2);
        app.bookingService().create(ben.getId(), lab.getId(), slot("10:00", "13:00"), 10);
        Booking cancelled = app.bookingService().create(ben.getId(), lab.getId(), slot("14:00", "15:00"), 10);
        app.bookingService().cancel(cancelled.getId());
        app.bookingService().create(ada.getId(), study.getId(), slot(TODAY.plusDays(1), "09:00", "10:00"), 2);
    }

    @AfterEach
    void tearDown() {
        app.close();
    }

    @Test
    void summaryCountsBookingsCancellationsAndUtilization() {
        ReportSummary summary = analytics.summary(TODAY, TODAY.plusDays(1));
        assertEquals(4, summary.totalBookings());
        assertEquals(3, summary.confirmedBookings());
        assertEquals(1, summary.cancelledBookings());
        assertEquals(0.25, summary.cancellationRate(), TOLERANCE);
        // 6 booked hours over 2 rooms x 12 hours x 2 days.
        assertEquals(6.0 / 48.0, summary.utilization(), TOLERANCE);
    }

    @Test
    void roomUsageIsRankedByBookingCountAndExcludesCancellations() {
        List<RoomUsage> usage = analytics.roomUsage(TODAY, TODAY.plusDays(1));
        assertEquals(List.of("Study 1", "Lab, \"A\""),
                usage.stream().map(u -> u.room().getName()).toList());
        assertEquals(2, usage.get(0).bookings());
        assertEquals(180, usage.get(0).bookedMinutes());
        assertEquals(3.0 / 24.0, usage.get(0).utilization(), TOLERANCE);
        assertEquals(1, usage.get(1).bookings());
    }

    @Test
    void peakHoursCountEveryHourABookingOccupies() {
        Map<Integer, Long> hours = analytics.peakHours(TODAY, TODAY);
        assertEquals(12, hours.size());
        assertEquals(0, hours.get(9));
        assertEquals(2, hours.get(10));
        assertEquals(2, hours.get(11));
        assertEquals(1, hours.get(12));
        assertEquals(0, hours.get(14), "the cancelled booking is ignored");
    }

    @Test
    void dailyUtilizationHasOneEntryPerDay() {
        Map<LocalDate, Double> daily = analytics.dailyUtilization(TODAY, TODAY.plusDays(2));
        assertEquals(3, daily.size());
        assertEquals(5.0 / 24.0, daily.get(TODAY), TOLERANCE);
        assertEquals(0.0, daily.get(TODAY.plusDays(2)), TOLERANCE);
    }

    @Test
    void theDashboardCountsRoomsFreeRightNowIncludingCleanup() {
        DashboardStats before = analytics.dashboard();
        assertEquals(2, before.activeRooms());
        assertEquals(2, before.activeStudents());
        assertEquals(2, before.roomsAvailableNow());
        assertEquals(2, before.bookingsToday());

        clock.set(TODAY.atTime(11, 0));
        assertEquals(0, analytics.dashboard().roomsAvailableNow());

        clock.set(TODAY.atTime(13, 0));
        assertEquals(1, analytics.dashboard().roomsAvailableNow(), "the lab is still in cleanup");

        clock.set(TODAY.atTime(13, 15));
        assertEquals(2, analytics.dashboard().roomsAvailableNow());
    }

    @Test
    void aReversedDateRangeIsRejected() {
        assertThrows(ValidationException.class, () -> analytics.summary(TODAY, TODAY.minusDays(1)));
    }

    @Test
    void theCsvExportQuotesFieldsThatNeedIt(@TempDir Path folder) throws Exception {
        Path file = folder.resolve("usage.csv");
        ReportExporter.exportRoomUsage(analytics.roomUsage(TODAY, TODAY), file);
        List<String> lines = Files.readAllLines(file);
        assertEquals("Room,Type,Building,Capacity,Bookings,Booked hours,Utilization %", lines.get(0));
        assertEquals("\"Lab, \"\"A\"\"\",Computer lab,Turing,20,1,3.00,25.0", lines.get(1));
        assertEquals("Study 1,Study room,Library,4,1,2.00,16.7", lines.get(2));
    }

    @Test
    void demoDataReplacesEverythingAndObeysTheBookingRules() {
        app.demoDataService().load();
        LocalDateTime now = LocalDateTime.now(clock);
        List<Booking> all = app.bookingRepository().findAll();

        assertEquals(12, app.roomRepository().findAll().size());
        assertEquals(16, app.studentRepository().findAll().size());
        assertTrue(all.size() > 150, "expected a substantial history, got " + all.size());
        assertTrue(all.stream().anyMatch(b -> !b.isConfirmed()));
        assertTrue(all.stream().anyMatch(b -> b.isUpcoming(now)));

        List<Booking> confirmed = all.stream().filter(Booking::isConfirmed).toList();
        for (Booking a : confirmed) {
            for (Booking b : confirmed) {
                if (a.getId() < b.getId()) {
                    boolean roomClash = a.getRoom().equals(b.getRoom()) && a.blocksRoomFor(b.getSlot());
                    boolean studentClash = a.getStudent().equals(b.getStudent())
                            && a.occupiesStudentDuring(b.getSlot());
                    assertTrue(!roomClash && !studentClash,
                            "bookings " + a.getId() + " and " + b.getId() + " clash");
                }
            }
        }
        app.studentRepository().findAll().forEach(student -> assertTrue(
                app.bookingRepository().findUpcomingByStudent(student.getId(), now).size()
                        <= BookingPolicy.MAX_UPCOMING_PER_STUDENT));
    }
}
