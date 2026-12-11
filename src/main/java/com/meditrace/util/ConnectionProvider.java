package com.meditrace.util;

import com.meditrace.exception.DataAccessException;

import java.sql.Connection;

/**
 * Supplies JDBC connections to DAOs and services.
 * <p>
 * In the running application this is {@link DBConnection} (MySQL, settings from
 * {@code db.properties}). Tests pass a lambda that opens an in-memory H2 database, or a
 * Mockito mock, so the same DAO and service code can be exercised without MySQL.
 * (Dependency injection without a framework: the dependency is a constructor argument.)
 */
@FunctionalInterface
public interface ConnectionProvider {

    /**
     * Opens a new connection. The caller must close it (try-with-resources).
     *
     * @return an open JDBC connection
     * @throws DataAccessException if the database cannot be reached
     */
    Connection getConnection() throws DataAccessException;

    /**
     * The production provider: the {@link DBConnection} singleton, resolved lazily on each
     * call so that merely constructing a DAO never touches {@code db.properties}.
     *
     * @return a provider backed by MySQL
     */
    static ConnectionProvider mysql() {
        return () -> DBConnection.getInstance().getConnection();
    }
}
