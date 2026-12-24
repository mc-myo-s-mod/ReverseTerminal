package me.myogoo.reverseterminal.client;

import java.util.Optional;

import me.myogoo.myotus.api.client.PanelPlacement;
import me.myogoo.myotus.api.client.PanelRect;
import me.myogoo.reverseterminal.client.RTPanelSizes.Size;

/** RT sizes the grid. Myotus owns free space, tie-breaking, dragging and restoration. */
final class RTPanelLayout {
    static final int CELL = 18;
    static final int GRID_TOP = 22;
    static final int FOOTER = 9; // 5px dotted grip above the 4px lower bevel
    static final int SEARCH_TOP = 5;
    static final int SEARCH_HEIGHT = 12;
    static final int HEADER_BUTTON_TOP = SEARCH_TOP - 1;
    static final int HEADER_BUTTON_HEIGHT = SEARCH_HEIGHT + 2;
    static final int CHROME = GRID_TOP + FOOTER;
    private static final int TOOLBAR_HEIGHT = RTToolbar.FULL_HEIGHT;
    static final int INSET = 4;
    private static final int RIGHT_INSET = INSET + RTClientPlatform.CONTENT_RIGHT_MARGIN;
    private static final int SCROLL_WIDTH = 7;
    private static final int SCROLL_GAP = 2;
    private static final int RESERVED_WIDTH = RTToolbar.OUTSIDE_WIDTH + INSET + RIGHT_INSET + SCROLL_GAP + SCROLL_WIDTH;

    private RTPanelLayout() {}

    static PanelPlacement grid(int maxRows) {
        return grid(RTPanelConfig.DEFAULT, maxRows, null);
    }

    static PanelPlacement grid(RTPanelConfig config, int maxRows, Size preferred) {
        int minRows = Math.min(config.minRows(), maxRows);
        int columnLimit = preferred == null ? config.maxColumns()
                : Math.max(config.minColumns(), Math.min(config.maxColumns(), preferred.columns()));
        int rowLimit = preferred == null ? maxRows : Math.max(minRows, Math.min(maxRows, preferred.rows()));
        return PanelPlacement.greedy(4, 5, 2, space -> {
            int columns = Math.min(columnLimit, (space.width() - RESERVED_WIDTH) / CELL);
            int rows = Math.min(rowLimit, (space.height() - CHROME) / CELL);
            if (columns < config.minColumns() || rows < minRows) return Optional.empty();
            int height = CHROME + rows * CELL;
            // In the three-row style the fourth button can be taller than the grid.
            // Reserve the whole bar if possible, otherwise let the bar scroll.
            if (maxRows == RTPanelConfig.MIN_ROWS && space.height() >= TOOLBAR_HEIGHT) {
                height = Math.max(height, TOOLBAR_HEIGHT);
            }
            return Optional.of(new PanelPlacement.Fit(RESERVED_WIDTH + columns * CELL, height, (long) columns * rows));
        });
    }

    // Keep the full toolbar in AE2 Small. A vertically resizable grid always moves in 18px steps.
    static PanelRect anchored(PanelPlacement.Context context, PanelRect origin, int columns, int rows, int maxRows) {
        int width = RESERVED_WIDTH + columns * CELL;
        int height = CHROME + rows * CELL;
        if (maxRows == RTPanelConfig.MIN_ROWS && height < TOOLBAR_HEIGHT) {
            var padded = new PanelRect(origin.x(), origin.y(), width, TOOLBAR_HEIGHT);
            if (context.fits(padded)) return padded;
        }
        return new PanelRect(origin.x(), origin.y(), width, height);
    }

    record Placement(PanelRect body, int columns, int rows) {
        static Placement in(PanelRect bounds) {
            var body = new PanelRect(bounds.x() + RTToolbar.OUTSIDE_WIDTH, bounds.y(),
                    bounds.width() - RTToolbar.OUTSIDE_WIDTH, bounds.height());
            return new Placement(body, (bounds.width() - RESERVED_WIDTH) / CELL, (bounds.height() - CHROME) / CELL);
        }

        PanelRect craftingTab() {
            return new PanelRect(body.x() + RTPanelMetrics.TAB_X, body.y() + RTPanelMetrics.TAB_Y,
                    RTPanelMetrics.TAB_WIDTH, RTPanelMetrics.TAB_HEIGHT);
        }

        PanelRect searchField() {
            int left = Math.max(body.x() + (columns == RTPanelConfig.MIN_COLUMNS ? 22 : 24),
                    craftingTab().right() + (RTOverlayGraphics.SHOW_MOVE_DOTS ? 1 : 3));
            int width = Math.min(128, moveGrip().x() - left);
            return new PanelRect(left, body.y() + SEARCH_TOP, width, SEARCH_HEIGHT);
        }

        PanelRect moveGrip() {
            int width = columns == RTPanelConfig.MIN_COLUMNS ? 6 : 8;
            return new PanelRect(minimizeButton().x() - width, body.y() + 1, width, 19);
        }

        PanelRect minimizeButton() {
            int width = RTOverlayGraphics.SHOW_MOVE_DOTS && columns > RTPanelConfig.MIN_COLUMNS
                    ? 14 : SEARCH_HEIGHT;
            int rightMargin = (RTOverlayGraphics.SHOW_MOVE_DOTS ? 4 : 3) + 2
                    + RTClientPlatform.CONTENT_RIGHT_MARGIN + RTClientPlatform.MINIMIZE_RIGHT_MARGIN;
            return new PanelRect(body.right() - width - rightMargin, body.y() + SEARCH_TOP,
                    width, SEARCH_HEIGHT);
        }

        PanelRect cell(int index) {
            return new PanelRect(body.x() + INSET + (index % columns) * CELL,
                    body.y() + GRID_TOP + (index / columns) * CELL, CELL, CELL);
        }

        PanelRect resizeGrip() {
            // Include the outer corner so the whole grip remains draggable.
            return new PanelRect(body.right() - 10, body.bottom() - FOOTER, 10, FOOTER);
        }

        PanelRect track() {
            return new PanelRect(body.right() - RIGHT_INSET - SCROLL_WIDTH, body.y() + GRID_TOP,
                    SCROLL_WIDTH, rows * CELL);
        }
    }
}
