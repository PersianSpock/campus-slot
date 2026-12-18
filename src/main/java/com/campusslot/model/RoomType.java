package com.campusslot.model;

import java.util.Collection;

/** The kinds of room, each able to create its own {@link Room} subclass. */
public enum RoomType {
    STUDY_ROOM("Study room", StudyRoom::new),
    COMPUTER_LAB("Computer lab", ComputerLab::new),
    CONFERENCE_ROOM("Conference room", ConferenceRoom::new);

    /** Constructor shape shared by every room subclass. */
    @FunctionalInterface
    private interface RoomFactory {
        Room create(Long id, String name, String building, int capacity, boolean active,
                    Collection<String> equipment);
    }

    private final String displayName;
    private final RoomFactory factory;

    RoomType(String displayName, RoomFactory factory) {
        this.displayName = displayName;
        this.factory = factory;
    }

    public String displayName() {
        return displayName;
    }

    /** Creates a room of this type. {@code id} is null for a room that is not yet stored. */
    public Room create(Long id, String name, String building, int capacity, boolean active,
                       Collection<String> equipment) {
        return factory.create(id, name, building, capacity, active, equipment);
    }

    @Override
    public String toString() {
        return displayName;
    }
}
