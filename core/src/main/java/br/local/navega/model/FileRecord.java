package br.local.navega.model;

public record FileRecord(
    long id,
    String path,
    String parentDir,
    String filename,
    String ext,
    String category,
    long sizeBytes,
    double mtime,
    double atime,
    String sha256,
    int isDuplicate,
    String duplicateGroup,
    Double mediaDurationSec,
    String aiLabel,
    String aiSummary,
    Integer aiUselessScore,
    String reviewStatus,
    String notes,
    String scannedAt
) {
    public boolean duplicate() {
        return isDuplicate == 1;
    }
}
