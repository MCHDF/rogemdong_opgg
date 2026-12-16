package moe.mchdf.web;

import java.nio.file.Files;
import java.nio.file.Path;

/**
 * The plugin's dungeon.db, opened when it can be. The site starts even when the file is missing or unreadable,
 * shows a notice meanwhile, and picks the file up on a later request without a restart.
 */
final class Records implements AutoCloseable {

    /** Thrown by {@link #stats()} while the records cannot be read. */
    static final class Unavailable extends RuntimeException {
        Unavailable(String message, Throwable cause) {
            super(message, cause);
        }
    }

    /** How long to wait after a failed open before trying again, so a missing file is not probed on every request. */
    private static final long RETRY_MS = 5_000L;

    private final Path file;
    private volatile Stats stats;
    private Db db;
    private long nextTry;
    private Unavailable lastFailure;

    Records(Path file) {
        this.file = file.toAbsolutePath();
    }

    Path file() {
        return file;
    }

    /** The open records, or {@link Unavailable} when the file is missing or cannot be opened. */
    Stats stats() {
        Stats open = stats;
        return open != null ? open : open();
    }

    private synchronized Stats open() {
        if (stats != null) {
            return stats;
        }
        long now = System.currentTimeMillis();
        if (now < nextTry && lastFailure != null) {
            throw lastFailure;
        }
        nextTry = now + RETRY_MS;
        Unavailable failure;
        if (!Files.exists(file)) {
            failure = new Unavailable("dungeon.db not found at " + file
                    + ". Set MCUTIL_DB, or run `gradle seed` for sample data.", null);
        } else {
            try {
                db = Db.openReadOnly(file);
                stats = new Stats(db);
                System.err.println("Opened " + file);
                lastFailure = null;
                return stats;
            } catch (RuntimeException e) {
                failure = new Unavailable("Cannot open " + file + ": " + e.getMessage(), e);
            }
        }
        if (lastFailure == null || !lastFailure.getMessage().equals(failure.getMessage())) {
            System.err.println(failure.getMessage() + " Showing the notice page until it can be read.");
        }
        lastFailure = failure;
        throw failure;
    }

    @Override
    public synchronized void close() {
        if (db != null) {
            db.close();
        }
    }
}
