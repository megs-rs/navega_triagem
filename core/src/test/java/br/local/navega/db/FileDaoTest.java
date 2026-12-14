package br.local.navega.db;

import br.local.navega.model.DirAgg;
import br.local.navega.model.FileFilter;
import br.local.navega.model.FileRecord;
import br.local.navega.model.SortColumn;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.Statement;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;

class FileDaoTest {
    @TempDir
    Path tempDir;

    @Test
    void readsStatsPagesAndDirectories() throws Exception {
        Path dbFile = createSchema("triagem-test.db");
        insert(dbFile, "/data/a/file1.pdf", "/data/a", "file1.pdf", ".pdf", "document",
            1000, "sha-1", 0, "manual", "Resumo 1", 10, "pending", null, null);
        insert(dbFile, "/data/a/file2.txt", "/data/a", "file2.txt", ".txt", "document",
            500, "sha-2", 1, null, null, null, "candidate_delete", null, "abc123def456");
        insert(dbFile, "/data/b/pic.jpg", "/data/b", "pic.jpg", ".jpg", "image",
            2000, null, 0, "foto", "Resumo 2", 90, "pending", 12.5, null);

        try (Database database = new Database(dbFile.toString())) {
            FileDao dao = new FileDao(database);
            DirectoryDao directoryDao = new DirectoryDao(database);

            Stats stats = dao.stats();
            assertEquals(3, stats.totalFiles());
            assertEquals(3500, stats.totalBytes());
            assertEquals(1, stats.duplicates());

            assertEquals(2, dao.countByParent("/data/a"));

            List<FileRecord> page = dao.pageByParent("/data/a", 10, 0);
            assertEquals(2, page.size());
            assertEquals("file1.pdf", page.get(0).filename());
            assertEquals(1000, page.get(0).sizeBytes());
            assertEquals("manual", page.get(0).aiLabel());
            assertEquals(10, page.get(0).aiUselessScore());
            assertEquals("file2.txt", page.get(1).filename());
            assertNull(page.get(1).aiLabel());
            assertNull(page.get(1).aiUselessScore());
            assertEquals("candidate_delete", page.get(1).reviewStatus());
            assertEquals("abc123def456", page.get(1).duplicateGroup());
            assertEquals(1, page.get(1).isDuplicate());

            List<DirAgg> dirs = directoryDao.allParentDirs();
            assertEquals(2, dirs.size());
            DirAgg first = dirs.get(0);
            assertEquals("/data/a", first.parentDir());
            assertEquals(2, first.fileCount());
            assertEquals(1500, first.sizeBytes());
        }
    }

    @Test
    void filtersSortsPaginatesAndListsDistinctValues() throws Exception {
        Path dbFile = createSchema("triagem-filters.db");
        insert(dbFile, "/data/a/alpha.pdf", "/data/a", "alpha.pdf", ".pdf", "document",
            1000, "sha-1", 0, "manual", "Resumo alpha", 10, "pending", null, null);
        insert(dbFile, "/data/a/beta.txt", "/data/a", "beta.txt", ".txt", "document",
            500, "sha-2", 1, null, null, null, "candidate_delete", null, "abc123");
        insert(dbFile, "/data/b/pic.jpg", "/data/b", "pic.jpg", ".jpg", "image",
            2000, null, 0, "foto", "Resumo pic", 90, "pending", 12.5, null);
        insert(dbFile, "/data/b/other.jpg", "/data/b", "other.jpg", ".jpg", "image",
            3000, "sha-3", 1, "foto", null, 20, "keep", null, "def456");
        insert(dbFile, "/data/c/report_100%.txt", "/data/c", "report_100%.txt", ".txt", "document",
            100, null, 0, "nota", null, 5, "pending", null, null);

        try (Database database = new Database(dbFile.toString())) {
            FileDao dao = new FileDao(database);

            assertEquals(5, dao.count(FileFilter.NONE, null));
            assertEquals(2, dao.count(new FileFilter("image", null, null, null, null, null, null), null));
            assertEquals(1, dao.count(new FileFilter("image", null, null, true, null, null, null), null));
            assertEquals(3, dao.count(new FileFilter(null, null, null, false, null, null, null), null));
            assertEquals(3, dao.count(new FileFilter(null, "pending", null, null, null, null, null), null));
            assertEquals(2, dao.count(new FileFilter(null, null, "foto", null, null, null, null), null));
            assertEquals(2, dao.count(new FileFilter(null, null, null, true, null, null, null), null));
            assertEquals(2, dao.count(new FileFilter(null, null, null, null, 20, null, null), null));
            assertEquals(2, dao.count(new FileFilter(null, null, null, null, null, 1500L, null), null));
            assertEquals(1, dao.count(new FileFilter(null, null, null, null, null, null, "100%"), null));
            assertEquals(1, dao.count(new FileFilter(null, null, null, null, null, null, "%"), null));
            assertEquals(1, dao.count(new FileFilter(null, null, null, null, null, null, "100%"), "/data/c"));
            assertEquals(0, dao.count(new FileFilter("image", null, null, null, null, null, null), "/data/a"));
            assertEquals(2, dao.count(new FileFilter("image", null, null, null, null, null, null), "/data/b"));

            List<FileRecord> all = dao.list(FileFilter.NONE, null, SortColumn.SIZE, false);
            assertEquals(5, all.size());

            List<FileRecord> bySize = dao.page(FileFilter.NONE, null, SortColumn.SIZE, false, 10, 0);
            assertEquals(
                List.of("other.jpg", "pic.jpg", "alpha.pdf", "beta.txt", "report_100%.txt"),
                bySize.stream().map(FileRecord::filename).toList()
            );

            List<FileRecord> byName = dao.page(
                new FileFilter("image", null, null, null, null, null, null),
                null, SortColumn.NAME, true, 10, 0
            );
            assertEquals(List.of("other.jpg", "pic.jpg"), byName.stream().map(FileRecord::filename).toList());

            List<FileRecord> page = dao.page(FileFilter.NONE, null, SortColumn.SIZE, false, 2, 2);
            assertEquals(List.of("alpha.pdf", "beta.txt"), page.stream().map(FileRecord::filename).toList());

            assertEquals(List.of("document", "image"), dao.distinctCategories());
            assertEquals(List.of("candidate_delete", "keep", "pending"), dao.distinctReviewStatuses());
            assertEquals(List.of("foto", "manual", "nota"), dao.distinctAiLabels());

            assertFalse(new FileFilter(" ", "", "  ", null, 0, 0L, "  ").active());
        }
    }

    private Path createSchema(String name) throws Exception {
        Path dbFile = tempDir.resolve(name);
        Files.createFile(dbFile);
        try (Connection connection = DriverManager.getConnection("jdbc:sqlite:" + dbFile);
             Statement statement = connection.createStatement()) {
            statement.execute("""
                CREATE TABLE files (
                    id INTEGER PRIMARY KEY AUTOINCREMENT,
                    path TEXT UNIQUE NOT NULL,
                    parent_dir TEXT NOT NULL,
                    filename TEXT NOT NULL,
                    ext TEXT NOT NULL,
                    category TEXT NOT NULL,
                    size_bytes INTEGER NOT NULL,
                    mtime REAL NOT NULL,
                    atime REAL NOT NULL,
                    sha256 TEXT,
                    is_duplicate INTEGER DEFAULT 0,
                    duplicate_group TEXT,
                    media_duration_sec REAL,
                    ai_label TEXT,
                    ai_summary TEXT,
                    ai_useless_score INTEGER,
                    review_status TEXT DEFAULT 'pending',
                    notes TEXT,
                    scanned_at TEXT NOT NULL
                )
                """);
        }
        return dbFile;
    }

    private void insert(Path dbFile, String path, String parentDir, String filename, String ext,
                        String category, long size, String sha256, int duplicate, String aiLabel,
                        String aiSummary, Integer aiScore, String status, Double duration,
                        String duplicateGroup) throws Exception {
        String sql = "INSERT INTO files (path, parent_dir, filename, ext, category, size_bytes, mtime, atime, "
            + "sha256, is_duplicate, duplicate_group, media_duration_sec, ai_label, ai_summary, "
            + "ai_useless_score, review_status, notes, scanned_at) "
            + "VALUES (?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?)";
        try (Connection connection = DriverManager.getConnection("jdbc:sqlite:" + dbFile);
             PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setString(1, path);
            ps.setString(2, parentDir);
            ps.setString(3, filename);
            ps.setString(4, ext);
            ps.setString(5, category);
            ps.setLong(6, size);
            ps.setDouble(7, 1700000000);
            ps.setDouble(8, 1700000000);
            ps.setString(9, sha256);
            ps.setInt(10, duplicate);
            ps.setString(11, duplicateGroup);
            if (duration == null) {
                ps.setNull(12, java.sql.Types.REAL);
            } else {
                ps.setDouble(12, duration);
            }
            ps.setString(13, aiLabel);
            ps.setString(14, aiSummary);
            if (aiScore == null) {
                ps.setNull(15, java.sql.Types.INTEGER);
            } else {
                ps.setInt(15, aiScore);
            }
            ps.setString(16, status);
            ps.setString(17, null);
            ps.setString(18, "2026-12-13T10:00:00");
            ps.executeUpdate();
        }
    }
}
