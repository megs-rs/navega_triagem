package br.local.navega.db;

import br.local.navega.model.FileFilter;
import br.local.navega.model.FileRecord;
import br.local.navega.model.SortColumn;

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
        return count(FileFilter.NONE, parentDir);
    }

    public List<FileRecord> pageByParent(String parentDir, int limit, int offset) {
        return page(FileFilter.NONE, parentDir, SortColumn.SIZE, false, limit, offset);
    }

    public long count(FileFilter filter, String parentDir) {
        Query query = buildQuery(normalize(filter), parentDir);
        String sql = "SELECT COUNT(*) FROM files" + query.where();
        try (PreparedStatement ps = db.connection().prepareStatement(sql)) {
            bind(ps, query.args());
            try (ResultSet rs = ps.executeQuery()) {
                rs.next();
                return rs.getLong(1);
            }
        } catch (SQLException e) {
            throw new RuntimeException(e);
        }
    }

    public List<FileRecord> list(FileFilter filter, String parentDir, SortColumn sort, boolean ascending) {
        return page(filter, parentDir, sort, ascending, Integer.MAX_VALUE, 0);
    }

    public List<FileRecord> page(FileFilter filter, String parentDir, SortColumn sort,
                                 boolean ascending, int limit, int offset) {
        Query query = buildQuery(normalize(filter), parentDir);
        SortColumn column = sort == null ? SortColumn.SIZE : sort;
        StringBuilder sql = new StringBuilder("SELECT " + COLUMNS + " FROM files" + query.where())
            .append(" ORDER BY ").append(column.sqlColumn())
            .append(ascending ? " ASC" : " DESC");
        if (column != SortColumn.NAME) {
            sql.append(", filename COLLATE NOCASE ASC");
        }
        sql.append(", id ASC LIMIT ? OFFSET ?");

        List<FileRecord> records = new ArrayList<>();
        try (PreparedStatement ps = db.connection().prepareStatement(sql.toString())) {
            bind(ps, query.args());
            int index = query.args().size() + 1;
            ps.setInt(index, Math.max(0, limit));
            ps.setInt(index + 1, Math.max(0, offset));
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

    public List<String> distinctCategories() {
        return distinct("category");
    }

    public List<String> distinctReviewStatuses() {
        return distinct("review_status");
    }

    public List<String> distinctAiLabels() {
        return distinct("ai_label");
    }

    private List<String> distinct(String column) {
        String sql = "SELECT DISTINCT " + column + " FROM files WHERE " + column
            + " IS NOT NULL AND TRIM(" + column + ") <> '' ORDER BY " + column + " COLLATE NOCASE";
        List<String> values = new ArrayList<>();
        try (Statement st = db.connection().createStatement();
             ResultSet rs = st.executeQuery(sql)) {
            while (rs.next()) {
                values.add(rs.getString(1));
            }
        } catch (SQLException e) {
            throw new RuntimeException(e);
        }
        return values;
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

    private static FileFilter normalize(FileFilter filter) {
        return filter == null ? FileFilter.NONE : filter;
    }

    private static Query buildQuery(FileFilter filter, String parentDir) {
        List<String> clauses = new ArrayList<>();
        List<Object> args = new ArrayList<>();

        String parent = parentDir == null ? null : parentDir.trim();
        if (parent != null && !parent.isEmpty()) {
            clauses.add("parent_dir = ?");
            args.add(parent);
        }
        if (filter.category() != null) {
            clauses.add("category = ?");
            args.add(filter.category());
        }
        if (filter.reviewStatus() != null) {
            clauses.add("review_status = ?");
            args.add(filter.reviewStatus());
        }
        if (filter.aiLabel() != null) {
            clauses.add("ai_label = ?");
            args.add(filter.aiLabel());
        }
        if (filter.duplicate() != null) {
            clauses.add("is_duplicate = ?");
            args.add(filter.duplicate() ? 1 : 0);
        }
        if (filter.minScore() != null) {
            clauses.add("ai_useless_score >= ?");
            args.add(filter.minScore());
        }
        if (filter.minSizeBytes() != null) {
            clauses.add("size_bytes >= ?");
            args.add(filter.minSizeBytes());
        }
        if (filter.search() != null) {
            String term = "%" + escapeLike(filter.search()) + "%";
            clauses.add("(filename LIKE ? ESCAPE '\\' OR path LIKE ? ESCAPE '\\')");
            args.add(term);
            args.add(term);
        }

        String where = clauses.isEmpty() ? "" : " WHERE " + String.join(" AND ", clauses);
        return new Query(where, List.copyOf(args));
    }

    private static void bind(PreparedStatement ps, List<Object> args) throws SQLException {
        for (int i = 0; i < args.size(); i++) {
            Object value = args.get(i);
            if (value instanceof String text) {
                ps.setString(i + 1, text);
            } else if (value instanceof Integer number) {
                ps.setInt(i + 1, number);
            } else if (value instanceof Long number) {
                ps.setLong(i + 1, number);
            } else {
                ps.setObject(i + 1, value);
            }
        }
    }

    private static String escapeLike(String value) {
        return value.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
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

    private record Query(String where, List<Object> args) {
    }
}
