package br.local.navega.db;

import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;

public final class Database implements AutoCloseable {
    private final String path;
    private final Connection connection;

    public Database(String path) throws SQLException {
        Path file = Path.of(path);
        if (!Files.exists(file)) {
            throw new SQLException("Arquivo de banco não encontrado: " + path);
        }
        if (!Files.isReadable(file)) {
            throw new SQLException("Arquivo de banco sem permissão de leitura: " + path);
        }
        this.path = file.toAbsolutePath().normalize().toString();
        this.connection = DriverManager.getConnection("jdbc:sqlite:" + this.path);
        boolean ok = false;
        try {
            try (Statement st = connection.createStatement()) {
                st.execute("PRAGMA busy_timeout=5000");
                st.execute("PRAGMA journal_mode=WAL");
                st.execute("PRAGMA synchronous=NORMAL");
            }
            try (Statement st = connection.createStatement()) {
                st.executeQuery("SELECT 1 FROM files LIMIT 1").close();
            }
            ok = true;
        } finally {
            if (!ok) {
                try {
                    connection.close();
                } catch (SQLException ignored) {
                    // ignore
                }
            }
        }
    }

    public Connection connection() {
        return connection;
    }

    public String path() {
        return path;
    }

    @Override
    public void close() {
        try {
            connection.close();
        } catch (SQLException ignored) {
            // ignore
        }
    }
}
