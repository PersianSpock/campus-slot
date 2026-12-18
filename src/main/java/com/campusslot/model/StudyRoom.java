package com.campusslot.model;

import java.time.Duration;
import java.util.Collection;

/** A small room for individual or group study: short bookings, no cleanup. */
public final class StudyRoom extends Room {

    private static final Duration MAX_BOOKING = Duration.ofHours(2);
    private static final Duration CLEANUP = Duration.ZERO;

    public StudyRoom(Long id, String name, String building, int capacity, boolean active,
            Collection<String> equipment) {
        super(id, name, building, capacity, active, equipment);
    }

    @Override
    public RoomType type() {
        return RoomType.STUDY_ROOM;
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
