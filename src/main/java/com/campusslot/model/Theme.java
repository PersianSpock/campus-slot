package com.campusslot.model;

import java.util.Arrays;

/** The colour scheme of the application. */
public enum Theme {
    LIGHT("Light"),
    DARK("Dark");

    private final String displayName;

    Theme(String displayName) {
        this.displayName = displayName;
    }

    /** The theme stored as {@code name}, or {@link #LIGHT} if the value is missing or unknown. */
    public static Theme fromStored(String name) {
        return Arrays.stream(values())
                .filter(theme -> theme.name().equals(name))
                .findFirst()
                .orElse(LIGHT);
    }

    @Override
    public String toString() {
        return displayName;
    }
}
