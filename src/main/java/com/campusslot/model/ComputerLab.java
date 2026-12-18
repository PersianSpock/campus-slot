package com.campusslot.model;

import java.time.Duration;
import java.util.Collection;

/** A room with workstations that needs a short reset between bookings. */
public final class ComputerLab extends Room {

    private static final Duration MAX_BOOKING = Duration.ofHours(3);
    private static final Duration CLEANUP = Duration.ofMinutes(15);

    public ComputerLab(Long id, String name, String building, int capacity, boolean active,
            Collection<String> equipment) {
        super(id, name, building, capacity, active, equipment);
    }

    @Override
    public RoomType type() {
        return RoomType.COMPUTER_LAB;
    }

    @Override
    public Duration maxBookingDuration() {
        return MAX_BOOKING;
    }

    @Override
    public Duration cleanupDuration() {
        return CLEANUP;
    }
}
