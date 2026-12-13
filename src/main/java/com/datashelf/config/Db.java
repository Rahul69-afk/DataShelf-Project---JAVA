package com.datashelf.config;

import java.sql.Connection;
import java.sql.SQLException;

import javax.sql.DataSource;

import com.datashelf.exception.DatabaseException;
import org.springframework.stereotype.Component;

/**
 * Thin JDBC helper.
 *
 * <p>Every DAO method takes an open {@link Connection}; this class is the only place
 * that borrows a connection from the pool and closes it (try-with-resources), so no
 * connection can leak back into the pool half-configured.</p>
 *
 * <ul>
 *   <li>{@link #read(SqlWork)} - one connection for a read-only unit of work.</li>
 *   <li>{@link #inTransaction(SqlWork)} - setAutoCommit(false), commit on success,
 *       rollback on any failure (SQLException or runtime exception).</li>
 * </ul>
 */
@Component
public class Db {

    private final DataSource dataSource;

    public Db(DataSource dataSource) {
        this.dataSource = dataSource;
    }

    /** Runs read-only work on a single pooled connection and closes it afterwards. */
    public <T> T read(SqlWork<T> work) {
        try (Connection connection = dataSource.getConnection()) {
            return work.run(connection);
        } catch (SQLException e) {
            throw new DatabaseException("Database read failed: " + e.getMessage(), e);
        }
    }

    /**
     * Runs work inside a single JDBC transaction.
     *
     * <p>Auto-commit is switched off before the work starts and switched back on before
     * the connection returns to the pool. On SQL errors and runtime exceptions the
     * transaction is rolled back, so a half-written dataset (metadata without columns,
     * or a rating average computed from a review that was never saved) is impossible.</p>
     */
    public <T> T inTransaction(SqlWork<T> work) {
        try (Connection connection = dataSource.getConnection()) {
            boolean previousAutoCommit = connection.getAutoCommit();
            connection.setAutoCommit(false);
            try {
                T result = work.run(connection);
                connection.commit();
                return result;
            } catch (SQLException | RuntimeException e) {
                connection.rollback();
                throw e;
            } finally {
                connection.setAutoCommit(previousAutoCommit);
            }
        } catch (SQLException e) {
            throw new DatabaseException("Database transaction failed: " + e.getMessage(), e);
        }
    }

    /** A unit of work that may throw SQLException (checked, as java.sql requires). */
    @FunctionalInterface
    public interface SqlWork<T> {
        T run(Connection connection) throws SQLException;
    }
}
