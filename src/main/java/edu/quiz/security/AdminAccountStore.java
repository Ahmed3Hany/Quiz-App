package edu.quiz.security;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;
import java.util.Properties;

/** Stores the local administrator outside the ERD-backed Access database. */
public final class AdminAccountStore {
    public record Account(String name, String email) {}
    private record StoredAccount(String name, String email, String passwordHash) {}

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

    /** Add an administrator only to an already provisioned installation. */
    public synchronized void addAdmin(String name, String email, char[] password) throws IOException {
        if (!isConfigured()) throw new IllegalStateException("An administrator must already be provisioned.");
        String normalizedEmail = email == null ? "" : email.trim().toLowerCase(java.util.Locale.ROOT);
        if (name == null || name.isBlank() || normalizedEmail.isBlank() || password == null || password.length < 12)
            throw new IllegalArgumentException("Enter a name, email, and password with at least 12 characters.");

        Properties properties = read();
        for (StoredAccount account : storedAccounts(properties)) {
            if (normalizedEmail.equalsIgnoreCase(account.email()))
                throw new IllegalArgumentException("An administrator with this email already exists.");
        }

        int count = Integer.parseInt(properties.getProperty("account.count", "0"));
        if (count < 0 || count >= 1000) throw new IOException("Administrator account list is invalid or full.");
        int next = count + 1;
        String prefix = "account." + next + ".";
        properties.setProperty(prefix + "name", name.trim());
        properties.setProperty(prefix + "email", normalizedEmail);
        properties.setProperty(prefix + "passwordHash", Passwords.hash(password));
        properties.setProperty("account.count", Integer.toString(next));
        write(properties);
    }

    public synchronized void updateAdmin(String currentEmail, String name, String newEmail,
            char[] newPassword) throws IOException {
        if (name == null || name.isBlank() || newEmail == null || newEmail.isBlank())
            throw new IllegalArgumentException("Enter an administrator name and email.");
        List<StoredAccount> accounts = storedAccounts(read());
        int selected = findAccount(accounts, currentEmail);
        if (selected < 0) throw new IllegalArgumentException("This administrator account no longer exists.");
        String normalizedEmail = newEmail.trim().toLowerCase(java.util.Locale.ROOT);
        for (int i = 0; i < accounts.size(); i++) {
            if (i != selected && normalizedEmail.equalsIgnoreCase(accounts.get(i).email()))
                throw new IllegalArgumentException("An administrator with this email already exists.");
        }
        String hash = accounts.get(selected).passwordHash();
        if (newPassword != null && newPassword.length > 0) {
            if (newPassword.length < 12)
                throw new IllegalArgumentException("Use a password with at least 12 characters, or leave it blank to keep the current password.");
            hash = Passwords.hash(newPassword);
        }
        accounts.set(selected, new StoredAccount(name.trim(), normalizedEmail, hash));
        Properties properties = read();
        replaceAccounts(properties, accounts);
        write(properties);
    }

    public synchronized void deleteAdmin(String email) throws IOException {
        List<StoredAccount> accounts = storedAccounts(read());
        int selected = findAccount(accounts, email);
        if (selected < 0) throw new IllegalArgumentException("This administrator account no longer exists.");
        if (accounts.size() <= 1)
            throw new IllegalStateException("The last administrator account cannot be deleted.");
        accounts.remove(selected);
        Properties properties = read();
        replaceAccounts(properties, accounts);
        write(properties);
    }

    public synchronized List<Account> accounts() throws IOException {
        return storedAccounts(read()).stream().map(a -> new Account(a.name(), a.email())).toList();
    }

    public synchronized Account authenticate(String email, char[] password) throws IOException {
        if (email == null || password == null) return null;
        String normalizedEmail = email.trim();
        for (StoredAccount account : storedAccounts(read())) {
            if (normalizedEmail.equalsIgnoreCase(account.email())
                    && Passwords.verify(password, account.passwordHash()))
                return new Account(account.name(), account.email());
        }
        return null;
    }

    public synchronized boolean verify(String email, char[] password) throws IOException {
        return authenticate(email, password) != null;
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

    private List<StoredAccount> storedAccounts(Properties properties) throws IOException {
        List<StoredAccount> accounts = new ArrayList<>();
        String primaryEmail = properties.getProperty("email", "").trim();
        String primaryHash = properties.getProperty("passwordHash", "");
        if (!primaryEmail.isBlank() && !primaryHash.isBlank())
            accounts.add(new StoredAccount(properties.getProperty("name", "Administrator"), primaryEmail, primaryHash));
        int count;
        try { count = Integer.parseInt(properties.getProperty("account.count", "0")); }
        catch (NumberFormatException ex) { throw new IOException("Administrator account list is invalid.", ex); }
        if (count < 0 || count > 1000) throw new IOException("Administrator account list is invalid.");
        for (int i = 1; i <= count; i++) {
            String prefix = "account." + i + ".";
            String email = properties.getProperty(prefix + "email", "").trim();
            String hash = properties.getProperty(prefix + "passwordHash", "");
            if (!email.isBlank() && !hash.isBlank())
                accounts.add(new StoredAccount(properties.getProperty(prefix + "name", "Administrator"), email, hash));
        }
        return accounts;
    }

    private static int findAccount(List<StoredAccount> accounts, String email) {
        if (email == null) return -1;
        for (int i = 0; i < accounts.size(); i++)
            if (email.trim().equalsIgnoreCase(accounts.get(i).email())) return i;
        return -1;
    }

    private void replaceAccounts(Properties properties, List<StoredAccount> accounts) {
        properties.remove("name");
        properties.remove("email");
        properties.remove("passwordHash");
        properties.remove("account.count");
        properties.keySet().removeIf(key -> key.toString().startsWith("account."));
        StoredAccount primary = accounts.get(0);
        properties.setProperty("name", primary.name());
        properties.setProperty("email", primary.email());
        properties.setProperty("passwordHash", primary.passwordHash());
        int additionalCount = accounts.size() - 1;
        properties.setProperty("account.count", Integer.toString(additionalCount));
        for (int i = 1; i < accounts.size(); i++) {
            StoredAccount account = accounts.get(i);
            String prefix = "account." + i + ".";
            properties.setProperty(prefix + "name", account.name());
            properties.setProperty(prefix + "email", account.email());
            properties.setProperty(prefix + "passwordHash", account.passwordHash());
        }
    }

    private void write(Properties properties) throws IOException {
        Files.createDirectories(file.getParent());
        Path temp = Files.createTempFile(file.getParent(), "admin-", ".tmp");
        try (OutputStream out = Files.newOutputStream(temp)) {
            properties.store(out, "Quiz Application administrator credentials. Passwords are PBKDF2 hashed.");
        }
        try {
            Files.move(temp, file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        } catch (java.nio.file.AtomicMoveNotSupportedException ex) {
            Files.move(temp, file, StandardCopyOption.REPLACE_EXISTING);
        } finally {
            Files.deleteIfExists(temp);
        }
    }
}
