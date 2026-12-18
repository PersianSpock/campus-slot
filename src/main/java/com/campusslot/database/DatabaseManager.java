package com.campusslot.database;

import com.campusslot.exception.DataAccessException;
import com.campusslot.repository.TransactionRunner;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.function.Supplier;

/**
 * Owns the single SQLite connection of the application and its transactions.
 *
 * <p>CampusSlot is a single-operator desktop application, so one connection is enough
 * and keeps an in-memory database alive for as long as the manager is open.
 */
public final class DatabaseManager implements TransactionRunner, AutoCloseable {

    private final String url;
    private Connection connection;
    private boolean inTransaction;

    private DatabaseManager(String url) {
        this.url = url;
    }

    /** Opens the database stored in {@code file}, creating parent folders as needed. */
    public static DatabaseManager forFile(Path file) {
        try {
            Path parent = file.toAbsolutePath().getParent();
            if (parent != null) {
                Files.createDirectories(parent);
            }
        } catch (IOException e) {
            throw new DataAccessException("Could not create the database folder.", e);
        }
        return new DatabaseManager("jdbc:sqlite:" + file.toAbsolutePath());
    }

    /** Opens a private in-memory database, used by tests. */
    public static DatabaseManager inMemory() {
        return new DatabaseManager("jdbc:sqlite::memory:");
    }

    public synchronized Connection connection() {
        try {
            if (connection == null || connection.isClosed()) {
                connection = DriverManager.getConnection(url);
                try (Statement statement = connection.createStatement()) {
                    statement.execute("PRAGMA foreign_keys = ON");
                }
            }
            return connection;
        } catch (SQLException e) {
            throw new DataAccessException("Could not open the database.", e);
        }
    }

    /**
     * Runs {@code work} in one transaction: committed if it returns, rolled back if it
     * throws. A call made inside a running transaction joins it.
     */
    @Override
    public synchronized <T> T inTransaction(Supplier<T> work) {
        if (inTransaction) {
            return work.get();
        }
        Connection active = connection();
        try {
            active.setAutoCommit(false);
            inTransaction = true;
            T result = work.get();
            active.commit();
            return result;
        } catch (SQLException e) {
            rollbackQuietly(active);
            throw new DataAccessException("The transaction failed.", e);
        } catch (RuntimeException e) {
            rollbackQuietly(active);
            throw e;
        } finally {
            inTransaction = false;
            restoreAutoCommit(active);
        }
    }

    /** Writes a consistent copy of the database to {@code target}, which must not exist. */
    public synchronized void backupTo(Path target) {
        String escaped = target.toAbsolutePath().toString().replace("'", "''");
        try (Statement statement = connection().createStatement()) {
            statement.execute("VACUUM INTO '" + escaped + "'");
        } catch (SQLException e) {
            throw new DataAccessException("The backup could not be written to " + target + ".", e);
        }
    }

    @Override
    public synchronized void close() {
        try {
            if (connection != null && !connection.isClosed()) {
                connection.close();
            }
        } catch (SQLException e) {
            throw new DataAccessException("Could not close the database.", e);
        }
    }

    private static void rollbackQuietly(Connection active) {
        try {
            active.rollback();
        } catch (SQLException ignored) {
            // The original failure is the one worth reporting.
        }
    }

    private static void restoreAutoCommit(Connection active) {
        try {
            active.setAutoCommit(true);
        } catch (SQLException e) {
            throw new DataAccessException("Could not reset the database connection.", e);
        }
    }
}
