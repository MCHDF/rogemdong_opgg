package moe.mchdf.web;

import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;

/** The dungeon.db the plugin writes. The site only reads it, except when an admin removes entries ({@link Removal}). */
public final class Db implements AutoCloseable {

    @FunctionalInterface
    public interface Row<T> {
        T map(ResultSet rs) throws SQLException;
    }

    private final HikariDataSource pool;

    private Db(HikariDataSource pool) {
        this.pool = pool;
    }

    /** Opens the file read-only, so the site can never lock or change what the plugin writes. */
    public static Db openReadOnly(Path file) {
        HikariConfig config = base(file);
        // Opened read-only by SQLite itself; Hikari must agree, or it tries to flip the flag on an open connection.
        config.addDataSourceProperty("open_mode", "1"); // SQLITE_OPEN_READONLY
        config.setReadOnly(true);
        config.setMaximumPoolSize(4);
        return new Db(new HikariDataSource(config));
    }

    /** Opens the file for writing; only the sample-data tool uses this. */
    public static Db openWritable(Path file) {
        HikariConfig config = base(file);
        config.setMaximumPoolSize(1);
        return new Db(new HikariDataSource(config));
    }

    private static HikariConfig base(Path file) {
        HikariConfig config = new HikariConfig();
        config.setJdbcUrl("jdbc:sqlite:" + file.toAbsolutePath());
        config.setPoolName("dungeon-db");
        config.addDataSourceProperty("busy_timeout", "3000");
        return config;
    }

    public Connection connection() throws SQLException {
        return pool.getConnection();
    }

    public <T> List<T> list(String sql, Row<T> row, Object... args) {
        try (Connection c = pool.getConnection(); PreparedStatement ps = c.prepareStatement(sql)) {
            for (int i = 0; i < args.length; i++) {
                ps.setObject(i + 1, args[i]);
            }
            try (ResultSet rs = ps.executeQuery()) {
                List<T> out = new ArrayList<>();
                while (rs.next()) {
                    out.add(row.map(rs));
                }
                return out;
            }
        } catch (SQLException e) {
            throw new IllegalStateException("Query failed: " + sql, e);
        }
    }

    public <T> T one(String sql, Row<T> row, Object... args) {
        List<T> rows = list(sql, row, args);
        return rows.isEmpty() ? null : rows.getFirst();
    }

    public long count(String sql, Object... args) {
        Long value = one(sql, rs -> rs.getLong(1), args);
        return value == null ? 0 : value;
    }

    /** Runs schema.sql from the classpath, statement by statement. */
    public void createSchema() throws SQLException, IOException {
        String sql;
        try (InputStream in = Db.class.getResourceAsStream("/schema.sql")) {
            sql = new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
        try (Connection c = pool.getConnection(); Statement st = c.createStatement()) {
            st.execute("PRAGMA journal_mode = WAL");
            StringBuilder current = new StringBuilder();
            for (String line : sql.split("\n")) {
                int comment = line.indexOf("--");
                current.append(comment >= 0 ? line.substring(0, comment) : line).append('\n');
                if (line.contains(";")) {
                    String statement = current.toString().trim();
                    if (!statement.isEmpty()) {
                        st.execute(statement);
                    }
                    current.setLength(0);
                }
            }
        }
    }

    @Override
    public void close() {
        pool.close();
    }
}
