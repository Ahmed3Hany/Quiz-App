package edu.quiz.util;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;

public final class Db {
    private Db() {
    }

    public static Path databasePath() {
        String configured = System.getProperty("quiz.db");
        if (configured != null && !configured.isBlank())
            return Paths.get(configured).toAbsolutePath();
        Path cwd = Paths.get("").toAbsolutePath();
        if (Files.isDirectory(cwd.resolve("database")))
            return cwd.resolve("database/QuizApplication.accdb");
        return Paths.get("database/QuizApplication.accdb").toAbsolutePath();
    }

    public static Connection connect() throws SQLException {
        Path p = databasePath();
        if (!Files.exists(p))
            throw new SQLException(
                    "Database not found: " + p + ". Create it using database/schema.sql and the README instructions.");
        return DriverManager.getConnection("jdbc:ucanaccess://" + p);
    }
}
