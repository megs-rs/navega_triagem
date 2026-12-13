package br.local.navega.db;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.sql.SQLException;

import static org.junit.jupiter.api.Assertions.assertThrows;

class DatabaseTest {
    @TempDir
    Path tempDir;

    @Test
    void refusesMissingDatabaseFile() {
        Path missing = tempDir.resolve("nao-existe.db");
        assertThrows(SQLException.class, () -> new Database(missing.toString()));
    }
}
