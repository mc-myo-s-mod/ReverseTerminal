package me.myogoo.reverseterminal.client;

/** Client limits for a full terminal grid. Screen space and AE2 style can impose lower limits. */
public record RTPanelConfig(boolean resizable, int minColumns, int minRows, int maxColumns, int maxRows) {
    static final int MIN_COLUMNS = RTPanelMetrics.MIN_COLUMNS;
    static final int MIN_ROWS = 3;
    private static final int DEFAULT_MAX_COLUMNS = 9;
    private static final int DEFAULT_MAX_ROWS = 8;
    static final int MAX_DIMENSION = 32;
    static final RTPanelConfig DEFAULT = new RTPanelConfig(true, MIN_COLUMNS, MIN_ROWS, DEFAULT_MAX_COLUMNS,
            DEFAULT_MAX_ROWS);

    public RTPanelConfig {
        maxColumns = validated(restoreColumns(maxColumns), MIN_COLUMNS, DEFAULT_MAX_COLUMNS);
        maxRows = validated(maxRows, MIN_ROWS, DEFAULT_MAX_ROWS);
        minColumns = Math.min(maxColumns, validated(minColumns, MIN_COLUMNS, MIN_COLUMNS));
        minRows = Math.min(maxRows, validated(minRows, MIN_ROWS, MIN_ROWS));
    }

    public static RTPanelConfig current() {
        return RTPanelConfigPlatform.current();
    }

    // Only the old three-column minimum needs migration. Reject other invalid sizes as before.
    static int restoreColumns(int columns) {
        return columns == 3 ? MIN_COLUMNS : columns;
    }

    private static int validated(int value, int minimum, int fallback) {
        return value >= minimum && value <= MAX_DIMENSION ? value : fallback;
    }
}
