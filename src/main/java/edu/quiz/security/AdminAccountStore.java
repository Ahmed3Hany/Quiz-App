package edu.quiz.security;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Properties;

/** Stores the local administrator outside the ERD-backed Access database. */
public final class AdminAccountStore {
    private final Path file;

    public AdminAccountStore() {
        this(Path.of("config", "admin.properties").toAbsolutePath());
    }

    public AdminAccountStore(Path file) {
        this.file = file.toAbsolutePath();
    }

    public boolean isConfigured() {
        return Files.isRegularFile(file);
    }

    public String email() throws IOException {
        return read().getProperty("email", "");
    }

    public synchronized void create(String name, String email, char[] password) throws IOException {
        if (isConfigured()) throw new IllegalStateException("Administrator is already configured.");
        Properties p = new Properties();
        p.setProperty("name", name.trim());
        p.setProperty("email", email.trim().toLowerCase(java.util.Locale.ROOT));
        p.setProperty("passwordHash", Passwords.hash(password));
        Files.createDirectories(file.getParent());
        Path temp = Files.createTempFile(file.getParent(), "admin-", ".tmp");
        try (OutputStream out = Files.newOutputStream(temp)) {
            p.store(out, "Quiz Application local administrator. Password is PBKDF2 hashed.");
        }
        try {
            Files.move(temp, file, StandardCopyOption.ATOMIC_MOVE);
        } catch (java.nio.file.AtomicMoveNotSupportedException e) {
            Files.move(temp, file);
        } finally {
            Files.deleteIfExists(temp);
        }
    }

    public synchronized boolean verify(String email, char[] password) throws IOException {
        Properties p = read();
        String expectedEmail = p.getProperty("email", "");
        String hash = p.getProperty("passwordHash", "");
        return email != null && email.trim().equalsIgnoreCase(expectedEmail)
                && Passwords.verify(password, hash);
    }

    public synchronized String name() throws IOException {
        return read().getProperty("name", "Administrator");
    }

    private Properties read() throws IOException {
        Properties p = new Properties();
        if (!Files.isRegularFile(file)) return p;
        try (InputStream in = Files.newInputStream(file)) { p.load(in); }
        return p;
    }
}
