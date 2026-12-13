package br.local.navega.model;

public enum SortColumn {
    NAME("filename"),
    CATEGORY("category"),
    SIZE("size_bytes"),
    STATUS("review_status"),
    AI_LABEL("ai_label"),
    SCORE("ai_useless_score"),
    DUPLICATE("is_duplicate");

    private final String sqlColumn;

    SortColumn(String sqlColumn) {
        this.sqlColumn = sqlColumn;
    }

    public String sqlColumn() {
        return sqlColumn;
    }

    public boolean defaultAscending() {
        return switch (this) {
            case SIZE, SCORE, DUPLICATE -> false;
            default -> true;
        };
    }
}
