package br.local.navega.db;

import br.local.navega.model.DirAgg;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;

public final class DirectoryDao {
    private final Database db;

    public DirectoryDao(Database db) {
        this.db = db;
    }

    public List<DirAgg> allParentDirs() {
        List<DirAgg> dirs = new ArrayList<>();
        String sql = "SELECT parent_dir, COUNT(*), COALESCE(SUM(size_bytes),0) "
            + "FROM files GROUP BY parent_dir ORDER BY parent_dir";
        try (Statement st = db.connection().createStatement();
             ResultSet rs = st.executeQuery(sql)) {
            while (rs.next()) {
                dirs.add(new DirAgg(rs.getString(1), rs.getLong(2), rs.getLong(3)));
            }
        } catch (SQLException e) {
            throw new RuntimeException(e);
        }
        return dirs;
    }
}
