package com.campusslot;

import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class SetupTest {

    @Test
    void junitIsWired() {
        assertTrue(Runtime.version().feature() >= 21, "CampusSlot requires Java 21 or newer");
    }
}
