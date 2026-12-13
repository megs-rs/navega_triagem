package br.local.navega.model;

import java.util.ArrayList;
import java.util.List;

public final class DirNode {
    private final String path;
    private final String name;
    private final List<DirNode> children = new ArrayList<>();
    private long directFiles;
    private long directSize;
    private long totalFiles;
    private long totalSize;

    public DirNode(String path, String name) {
        this.path = path;
        this.name = name;
    }

    public String path() {
        return path;
    }

    public String name() {
        return name;
    }

    public List<DirNode> children() {
        return children;
    }

    public long directFiles() {
        return directFiles;
    }

    public long directSize() {
        return directSize;
    }

    public long totalFiles() {
        return totalFiles;
    }

    public long totalSize() {
        return totalSize;
    }

    public void addDirect(long files, long size) {
        directFiles += files;
        directSize += size;
    }

    public void computeTotals() {
        totalFiles = directFiles;
        totalSize = directSize;
        for (DirNode child : children) {
            child.computeTotals();
            totalFiles += child.totalFiles;
            totalSize += child.totalSize;
        }
    }

    public DirNode child(String childPath, String childName) {
        for (DirNode child : children) {
            if (child.path.equals(childPath)) {
                return child;
            }
        }
        DirNode child = new DirNode(childPath, childName);
        children.add(child);
        return child;
    }

    public String displayName() {
        return name + " (" + totalFiles + ")";
    }
}
