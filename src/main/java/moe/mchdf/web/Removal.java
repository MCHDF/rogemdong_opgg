package moe.mchdf.web;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import org.sqlite.SQLiteConfig;
import org.sqlite.SQLiteOpenMode;

import java.nio.file.Path;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.ResultSetMetaData;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Takes entries out of dungeon.db, for the site's admins. This is the only thing the site ever writes there, over a
 * connection of its own that is open just for that moment; every page reads over the read-only one.
 *
 * An entry still going on is left alone, because the plugin is writing it. The rows that go are first copied as JSON
 * into removed_entries, a table of the site's own, so that a mistake can be undone by hand.
 */
final class Removal {

    /** The tables that hold an entry's rows besides "entries" itself. Older files have no entry_powers. */
    private static final List<String> PARTS = List.of("entry_players", "boss_fights", "entry_powers");

    private static final Gson GSON = new GsonBuilder().serializeNulls().create();

    /** Removes the finished ones among the entries, all or none, and returns the ids that went. */
    static List<Long> remove(Path file, Collection<Long> ids, Model.Account by) throws SQLException {
        SQLiteConfig config = new SQLiteConfig();
        config.resetOpenMode(SQLiteOpenMode.CREATE);
        config.setBusyTimeout(5_000);
        config.setTransactionMode(SQLiteConfig.TransactionMode.IMMEDIATE); // Waits for the plugin's write, then keeps it out.
        List<Long> removed = new ArrayList<>();
        try (Connection c = config.createConnection("jdbc:sqlite:" + file)) {
            c.setAutoCommit(false);
            try {
                update(c, """
                        CREATE TABLE IF NOT EXISTS removed_entries (
                            entry_id   INTEGER PRIMARY KEY,
                            removed_at INTEGER NOT NULL,
                            removed_by TEXT    NOT NULL,
                            data       TEXT    NOT NULL
                        )""");
                List<String> parts = new ArrayList<>();
                for (String table : PARTS) {
                    if (!rows(c, "SELECT 1 FROM sqlite_master WHERE type = 'table' AND name = ?", table).isEmpty()) {
                        parts.add(table);
                    }
                }
                for (long id : ids) {
                    var entry = rows(c, "SELECT * FROM entries WHERE id = ? AND ended_at IS NOT NULL", id);
                    if (entry.isEmpty()) {
                        continue;
                    }
                    Map<String, Object> copy = new LinkedHashMap<>();
                    copy.put("entries", entry);
                    for (String table : parts) {
                        copy.put(table, rows(c, "SELECT * FROM " + table + " WHERE entry_id = ?", id));
                    }
                    update(c, "INSERT OR REPLACE INTO removed_entries (entry_id, removed_at, removed_by, data) VALUES (?, ?, ?, ?)",
                            id, System.currentTimeMillis(), by.id() + " " + by.username(), GSON.toJson(copy));
                    for (String table : parts) {
                        update(c, "DELETE FROM " + table + " WHERE entry_id = ?", id);
                    }
                    update(c, "DELETE FROM entries WHERE id = ?", id);
                    removed.add(id);
                }
                c.commit();
            } catch (SQLException | RuntimeException e) {
                c.rollback();
                throw e;
            }
        }
        return removed;
    }

    private static List<Map<String, Object>> rows(Connection c, String sql, Object... args) throws SQLException {
        try (PreparedStatement ps = prepare(c, sql, args); ResultSet rs = ps.executeQuery()) {
            ResultSetMetaData columns = rs.getMetaData();
            List<Map<String, Object>> out = new ArrayList<>();
            while (rs.next()) {
                Map<String, Object> row = new LinkedHashMap<>();
                for (int i = 1; i <= columns.getColumnCount(); i++) {
                    row.put(columns.getColumnName(i), rs.getObject(i));
                }
                out.add(row);
            }
            return out;
        }
    }

    private static void update(Connection c, String sql, Object... args) throws SQLException {
        try (PreparedStatement ps = prepare(c, sql, args)) {
            ps.executeUpdate();
        }
    }

    private static PreparedStatement prepare(Connection c, String sql, Object... args) throws SQLException {
        PreparedStatement ps = c.prepareStatement(sql);
        for (int i = 0; i < args.length; i++) {
            ps.setObject(i + 1, args[i]);
        }
        return ps;
    }

    private Removal() {
    }
}
