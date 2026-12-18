package com.campusslot.database;

import com.campusslot.exception.DataAccessException;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.Arrays;
import java.util.List;

/** Creates the schema on first start and can empty the database again. */
public final class DatabaseInitializer {

    private static final String SCHEMA_RESOURCE = "/database/schema.sql";
    private static final List<String> TABLES_IN_DELETE_ORDER =
            List.of("bookings", "room_equipment", "rooms", "students");

    private final DatabaseManager database;

    public DatabaseInitializer(DatabaseManager database) {
        this.database = database;
    }

    /** Creates any missing tables and indexes. Safe to call on every start. */
    public void initialize() {
        List<String> statements = Arrays.stream(readSchema().split(";"))
                .map(String::trim)
                .filter(sql -> !sql.isEmpty())
                .toList();
        database.inTransaction(() -> {
            statements.forEach(this::execute);
            return null;
        });
    }

    /** Deletes every row and restarts id numbering. */
    public void clearAllData() {
        database.inTransaction(() -> {
            TABLES_IN_DELETE_ORDER.forEach(table -> execute("DELETE FROM " + table));
            execute("DELETE FROM sqlite_sequence");
            return null;
        });
    }

    private void execute(String sql) {
        try (Statement statement = database.connection().createStatement()) {
            statement.execute(sql);
        } catch (SQLException e) {
            throw new DataAccessException("Could not run a schema statement.", e);
        }
    }

    private static String readSchema() {
        try (InputStream in = DatabaseInitializer.class.getResourceAsStream(SCHEMA_RESOURCE)) {
            if (in == null) {
                throw new IllegalStateException("Missing resource " + SCHEMA_RESOURCE);
            }
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new DataAccessException("Could not read the database schema.", e);
        }
    }
}
