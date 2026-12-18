package com.campusslot.repository.jdbc;

import com.campusslot.database.DatabaseManager;
import com.campusslot.repository.SettingsRepository;
import java.util.Optional;

public final class JdbcSettingsRepository extends JdbcRepository implements SettingsRepository {

    public JdbcSettingsRepository(DatabaseManager database) {
        super(database);
    }

    @Override
    public Optional<String> find(String key) {
        return queryOne("SELECT value FROM settings WHERE key = ?", row -> row.getString(1), key);
    }

    @Override
    public void put(String key, String value) {
        execute("INSERT INTO settings (key, value) VALUES (?, ?) "
                + "ON CONFLICT(key) DO UPDATE SET value = excluded.value", key, value);
    }
}
