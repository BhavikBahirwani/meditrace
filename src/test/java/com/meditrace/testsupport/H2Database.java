package com.meditrace.testsupport;

import com.meditrace.exception.DataAccessException;
import com.meditrace.util.ConnectionProvider;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * A fresh in-memory H2 database in MySQL compatibility mode, created from
 * {@code src/test/resources/h2/schema.sql}. Every instance gets its own database name, so
 * tests never see each other's rows.
 */
public final class H2Database implements ConnectionProvider {

    private static final AtomicInteger COUNTER = new AtomicInteger();

    private final String url;
    /** Held open so the in-memory database lives as long as this object. */
    private final Connection keepAlive;

    private H2Database(String url) throws SQLException {
        this.url = url;
        this.keepAlive = DriverManager.getConnection(url, "sa", "");
    }

    /**
     * Creates a new empty database with the MediTrace tables.
     *
     * @return the database, usable as a {@link ConnectionProvider}
     */
    public static H2Database create() {
        String url = "jdbc:h2:mem:meditrace" + COUNTER.incrementAndGet()
                + ";MODE=MySQL;DATABASE_TO_LOWER=TRUE;NON_KEYWORDS=VALUE";
        try {
            H2Database db = new H2Database(url);
            db.runScript("/h2/schema.sql");
            return db;
        } catch (SQLException | IOException e) {
            throw new IllegalStateException("Could not create H2 test database", e);
        }
    }

    @Override
    public Connection getConnection() throws DataAccessException {
        try {
            return DriverManager.getConnection(url, "sa", "");
        } catch (SQLException e) {
            throw new DataAccessException("H2 connection failed", e);
        }
    }

    /**
     * Runs one SQL statement directly (for test setup or simulated tampering).
     *
     * @param sql the statement
     * @return the update count
     */
    public int execute(String sql) {
        try (Statement st = keepAlive.createStatement()) {
            return st.executeUpdate(sql);
        } catch (SQLException e) {
            throw new IllegalStateException("SQL failed: " + sql, e);
        }
    }

    /**
     * Reads a single number, e.g. {@code SELECT COUNT(*) ...}.
     *
     * @param sql the query
     * @return the first column of the first row
     */
    public long queryLong(String sql) {
        try (Statement st = keepAlive.createStatement(); var rs = st.executeQuery(sql)) {
            rs.next();
            return rs.getLong(1);
        } catch (SQLException e) {
            throw new IllegalStateException("Query failed: " + sql, e);
        }
    }

    /**
     * Reads a single text value.
     *
     * @param sql the query
     * @return the first column of the first row
     */
    public String queryString(String sql) {
        try (Statement st = keepAlive.createStatement(); var rs = st.executeQuery(sql)) {
            rs.next();
            return rs.getString(1);
        } catch (SQLException e) {
            throw new IllegalStateException("Query failed: " + sql, e);
        }
    }

    private void runScript(String resource) throws IOException, SQLException {
        try (InputStream in = H2Database.class.getResourceAsStream(resource)) {
            if (in == null) {
                throw new IOException(resource + " not on the test classpath");
            }
            String script = new String(in.readAllBytes(), StandardCharsets.UTF_8);
            StringBuilder sql = new StringBuilder();
            for (String line : script.split("\\R")) {
                if (!line.trim().startsWith("--")) {
                    sql.append(line).append('\n');
                }
            }
            try (Statement st = keepAlive.createStatement()) {
                for (String statement : sql.toString().split(";")) {
                    if (!statement.isBlank()) {
                        st.execute(statement);
                    }
                }
            }
        }
    }
}
