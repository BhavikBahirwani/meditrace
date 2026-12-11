package com.meditrace.testsupport;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * Runs the project's MySQL scripts ({@code sql/seed.sql}, {@code sql/demo_tamper.sql}) on an H2
 * test database, so the demo data itself is tested. Full-line {@code --} comments and the
 * {@code USE meditrace;} line are skipped; statements end with a semicolon at the end of a line.
 */
public final class SeedLoader {

    /** The demo data script, relative to the project root (Maven's working directory). */
    public static final Path SEED = Path.of("sql", "seed.sql");
    /** Marker line before the generated digital-signature section of seed.sql. */
    public static final String SIGNATURE_MARKER = "-- ==== digital signatures";

    private SeedLoader() {
    }

    /**
     * Splits a script into statements.
     *
     * @param script the SQL text
     * @return statements without the trailing semicolon
     */
    public static List<String> statements(String script) {
        List<String> result = new ArrayList<>();
        StringBuilder current = new StringBuilder();
        for (String line : script.split("\\R")) {
            String trimmed = line.trim();
            if (trimmed.startsWith("--") || trimmed.isEmpty() || trimmed.toUpperCase().startsWith("USE ")) {
                continue;
            }
            current.append(line).append('\n');
            if (trimmed.endsWith(";")) {
                String sql = current.toString().trim();
                result.add(sql.substring(0, sql.length() - 1));
                current.setLength(0);
            }
        }
        return result;
    }

    /**
     * Runs a script file on the database.
     *
     * @param db     the H2 database
     * @param script path of the script
     * @throws IOException if the file cannot be read
     */
    public static void run(H2Database db, Path script) throws IOException {
        for (String sql : statements(Files.readString(script, StandardCharsets.UTF_8))) {
            db.execute(sql);
        }
    }
}
