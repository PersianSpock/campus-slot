package com.campusslot;

import com.campusslot.database.DatabaseManager;
import com.campusslot.model.TimeSlot;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZoneOffset;

/** Shared fixtures: a fixed "now" and an application wired to an in-memory database. */
public final class TestSupport {

    /** Monday 14 December 2026. */
    public static final LocalDate TODAY = LocalDate.of(2026, 12, 14);
    public static final LocalDateTime NOW = TODAY.atTime(9, 0);

    private TestSupport() {
    }

    /** A clock that tests can move forward. */
    public static final class MutableClock extends Clock {

        private LocalDateTime now;

        public MutableClock(LocalDateTime now) {
            this.now = now;
        }

        public void set(LocalDateTime moment) {
            now = moment;
        }

        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return now.toInstant(ZoneOffset.UTC);
        }
    }

    public static MutableClock clock() {
        return new MutableClock(NOW);
    }

    public static AppContext inMemoryApp(Clock clock) {
        return new AppContext(DatabaseManager.inMemory(), clock);
    }

    /** A slot today. */
    public static TimeSlot slot(String start, String end) {
        return slot(TODAY, start, end);
    }

    public static TimeSlot slot(LocalDate date, String start, String end) {
        return TimeSlot.of(date, LocalTime.parse(start), LocalTime.parse(end));
    }
}
