package com.campusslot.repository;

import java.util.Optional;

/** Stores application preferences as key-value pairs. */
public interface SettingsRepository {

    Optional<String> find(String key);

    /** Stores {@code value}, replacing any value already stored for {@code key}. */
    void put(String key, String value);
}
