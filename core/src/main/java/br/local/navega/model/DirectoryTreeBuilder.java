package br.local.navega.model;

import java.util.List;

public final class DirectoryTreeBuilder {
    private DirectoryTreeBuilder() {
    }

    public static DirNode build(List<DirAgg> dirs) {
        DirNode root = new DirNode("/", "/");
        for (DirAgg agg : dirs) {
            String parentDir = normalize(agg.parentDir());
            if (parentDir.isEmpty()) {
                continue;
            }
            String[] parts = parentDir.split("/");
            DirNode current = root;
            StringBuilder prefix = new StringBuilder();
            for (String part : parts) {
                if (part.isEmpty()) {
                    continue;
                }
                prefix.append('/').append(part);
                current = current.child(prefix.toString(), part);
            }
            current.addDirect(agg.fileCount(), agg.sizeBytes());
        }
        root.computeTotals();
        return root;
    }

    public static String normalize(String path) {
        if (path == null) {
            return "";
        }
        String normalized = path.replace('\\', '/');
        while (normalized.length() > 1 && normalized.endsWith("/")) {
            normalized = normalized.substring(0, normalized.length() - 1);
        }
        return normalized;
    }
}
