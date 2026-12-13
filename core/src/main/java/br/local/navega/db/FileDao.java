package br.local.navega.db;

import br.local.navega.model.FileRecord;

import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;

public final class FileDao {
    private static final String COLUMNS =
        "id, path, parent_dir, filename, ext, category, size_bytes, mtime, atime, sha256, "
            + "is_duplicate, duplicate_group, media_duration_sec, ai_label, ai_summary, "
            + "ai_useless_score, review_status, notes, scanned_at";

    private final Database db;

    public FileDao(Database db) {
        this.db = db;
    }

    public long countByParent(String parentDir) {
        try (PreparedStatement ps = db.connection().prepareStatement("SELECT COUNT(*) FROM files WHERE parent_dir = ?")) {
            ps.setString(1, parentDir);
            try (ResultSet rs = ps.executeQuery()) {
                rs.next();
                return rs.getLong(1);
            }
        } catch (SQLException e) {
            throw new RuntimeException(e);
        }
    }

    public List<FileRecord> pageByParent(String parentDir, int limit, int offset) {
        String sql = "SELECT " + COLUMNS + " FROM files WHERE parent_dir = ? "
            + "ORDER BY size_bytes DESC, filename ASC LIMIT ? OFFSET ?";
        List<FileRecord> records = new ArrayList<>();
        try (PreparedStatement ps = db.connection().prepareStatement(sql)) {
            ps.setString(1, parentDir);
            ps.setInt(2, limit);
            ps.setInt(3, offset);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    records.add(map(rs));
                }
            }
        } catch (SQLException e) {
            throw new RuntimeException(e);
        }
        return records;
    }

    public Stats stats() {
        try (Statement st = db.connection().createStatement();
             ResultSet rs = st.executeQuery(
                 "SELECT COUNT(*), COALESCE(SUM(size_bytes),0), COALESCE(SUM(is_duplicate),0) FROM files")) {
            rs.next();
            return new Stats(rs.getLong(1), rs.getLong(2), rs.getLong(3));
        } catch (SQLException e) {
            throw new RuntimeException(e);
        }
    }

    private static FileRecord map(ResultSet rs) throws SQLException {
        Double duration = null;
        Object durationValue = rs.getObject("media_duration_sec");
        if (durationValue instanceof Number number) {
            duration = number.doubleValue();
        }
        Integer score = null;
        Object scoreValue = rs.getObject("ai_useless_score");
        if (scoreValue instanceof Number number) {
            score = number.intValue();
        }
        return new FileRecord(
            rs.getLong("id"),
            rs.getString("path"),
            rs.getString("parent_dir"),
            rs.getString("filename"),
            rs.getString("ext"),
            rs.getString("category"),
            rs.getLong("size_bytes"),
            rs.getDouble("mtime"),
            rs.getDouble("atime"),
            rs.getString("sha256"),
            rs.getInt("is_duplicate"),
            rs.getString("duplicate_group"),
            duration,
            rs.getString("ai_label"),
            rs.getString("ai_summary"),
            score,
            rs.getString("review_status"),
            rs.getString("notes"),
            rs.getString("scanned_at")
        );
    }
}
