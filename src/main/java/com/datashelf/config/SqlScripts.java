package com.datashelf.config;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;

import org.springframework.core.io.ClassPathResource;

/**
 * Tiny SQL script runner for schema.sql and sample-data.sql.
 *
 * <p>The scripts are split on ';' and executed one statement at a time. They are trusted
 * project files with no values from users, so a plain {@link Statement} is used here; every
 * query that carries user input uses a PreparedStatement. Keep ';' out of string literals in
 * these scripts.</p>
 */
public final class SqlScripts {

    private SqlScripts() {
    }

    /** Runs a script from the working folder first, then from the classpath. */
    public static void run(Db db, String name) {
        String script = read(name);
        List<String> statements = split(script);
        db.inTransaction(connection -> {
            try (Statement statement = connection.createStatement()) {
                for (String sql : statements) {
                    statement.execute(sql);
                }
            }
            return null;
        });
    }

    public static List<String> split(String script) {
        StringBuilder withoutComments = new StringBuilder();
        for (String line : script.split("\\R")) {
            String trimmed = line.trim();
            if (trimmed.startsWith("--") || trimmed.startsWith("#")) {
                continue;
            }
            withoutComments.append(line).append('\n');
        }
        List<String> statements = new ArrayList<>();
        for (String part : withoutComments.toString().split(";")) {
            String sql = part.trim();
            if (!sql.isEmpty()) {
                statements.add(sql);
            }
        }
        return statements;
    }

    private static String read(String name) {
        Path inProject = Path.of(name);
        try {
            if (Files.isReadable(inProject)) {
                return Files.readString(inProject, StandardCharsets.UTF_8);
            }
            ClassPathResource resource = new ClassPathResource(name);
            try (InputStream in = resource.getInputStream()) {
                return new String(in.readAllBytes(), StandardCharsets.UTF_8);
            }
        } catch (IOException e) {
            throw new IllegalStateException("Cannot read SQL script " + name, e);
        }
    }
}
