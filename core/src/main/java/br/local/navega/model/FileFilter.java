package br.local.navega.model;

public record FileFilter(
    String category,
    String reviewStatus,
    String aiLabel,
    Boolean duplicate,
    Integer minScore,
    Long minSizeBytes,
    String search
) {
    public static final FileFilter NONE = new FileFilter(null, null, null, null, null, null, null);

    public FileFilter {
        category = blankToNull(category);
        reviewStatus = blankToNull(reviewStatus);
        aiLabel = blankToNull(aiLabel);
        if (minScore != null && minScore <= 0) {
            minScore = null;
        }
        if (minSizeBytes != null && minSizeBytes <= 0) {
            minSizeBytes = null;
        }
        search = blankToNull(search);
    }

    public boolean active() {
        return category != null
            || reviewStatus != null
            || aiLabel != null
            || duplicate != null
            || minScore != null
            || minSizeBytes != null
            || search != null;
    }

    private static String blankToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
