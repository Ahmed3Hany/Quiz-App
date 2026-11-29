package edu.quiz.security;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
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

    /**
     * Compatibility shim for older source copies that still contain AdminSetupFrame.
     * Self-service administrator provisioning is intentionally disabled.
     */
    @Deprecated
    public synchronized void create(String name, String email, char[] password) throws IOException {
        throw new IllegalStateException("Administrator setup is disabled. Provision the administrator before deployment.");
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
