package br.local.navega.model;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

class DirectoryTreeBuilderTest {
    @Test
    void buildsHierarchyAndAggregatesTotals() {
        List<DirAgg> dirs = List.of(
            new DirAgg("/data/a/b", 2, 100),
            new DirAgg("/data/a/c", 1, 50),
            new DirAgg("/data/a", 1, 10)
        );

        DirNode root = DirectoryTreeBuilder.build(dirs);

        assertEquals(4, root.totalFiles());
        assertEquals(160, root.totalSize());

        DirNode a = find(root, "/data/a");
        assertNotNull(a);
        assertEquals(1, a.directFiles());
        assertEquals(4, a.totalFiles());
        assertEquals(160, a.totalSize());

        DirNode b = find(root, "/data/a/b");
        assertNotNull(b);
        assertEquals(2, b.directFiles());
        assertEquals(2, b.totalFiles());

        DirNode c = find(root, "/data/a/c");
        assertNotNull(c);
        assertEquals(1, c.totalFiles());
    }

    private DirNode find(DirNode node, String path) {
        if (node.path().equals(path)) {
            return node;
        }
        for (DirNode child : node.children()) {
            DirNode found = find(child, path);
            if (found != null) {
                return found;
            }
        }
        return null;
    }
}
