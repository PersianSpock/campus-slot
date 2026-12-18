package com.campusslot.model;

import java.time.Duration;
import java.util.Collection;

/** A large meeting room that needs half an hour of cleanup after use. */
public final class ConferenceRoom extends Room {

    private static final Duration MAX_BOOKING = Duration.ofHours(4);
    private static final Duration CLEANUP = Duration.ofMinutes(30);

    public ConferenceRoom(Long id, String name, String building, int capacity, boolean active,
            Collection<String> equipment) {
        super(id, name, building, capacity, active, equipment);
    }

    @Override
    public RoomType type() {
        return RoomType.CONFERENCE_ROOM;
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
