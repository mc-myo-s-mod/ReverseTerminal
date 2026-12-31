package me.myogoo.reverseterminal.client.compat;

import java.util.BitSet;
import java.util.Set;

import mezz.jei.common.util.ImmutableRect2i;

/** Temporary backport of mezz/JustEnoughItems#4675 for the list-based grid scorer. */
public final class RTJeiGridCounter {
    // JEI checks each complete slot rectangle expanded by two pixels on every side.
    private static final int PADDING = 2;

    private RTJeiGridCounter() {}

    public static int count(ImmutableRect2i area, Set<ImmutableRect2i> exclusions, int cellWidth, int cellHeight) {
        if (area.isEmpty()) return 0;
        // The last slot in each direction still has its full dimensions even when partially visible.
        int columns = 1 + (area.width() - 1) / cellWidth;
        int rows = 1 + (area.height() - 1) / cellHeight;
        int total = columns * rows;
        if (exclusions.isEmpty()) return total;

        BitSet blocked = null;
        for (var rect : exclusions) {
            if (rect.isEmpty()) continue;
            // Expand the exclusion instead of each slot. Right/bottom edges are exclusive.
            long left = (long) rect.x() - area.x() - PADDING;
            long top = (long) rect.y() - area.y() - PADDING;
            long right = left + rect.width() + 2 * PADDING;
            long bottom = top + rect.height() + 2 * PADDING;
            if (right <= 0 || bottom <= 0 || left >= (long) columns * cellWidth || top >= (long) rows * cellHeight) {
                continue;
            }
            int firstColumn = (int) (Math.max(0, left) / cellWidth);
            int firstRow = (int) (Math.max(0, top) / cellHeight);
            int endColumn = (int) Math.min(columns, 1 + (right - 1) / cellWidth);
            int endRow = (int) Math.min(rows, 1 + (bottom - 1) / cellHeight);

            if (blocked == null) blocked = new BitSet(total);
            for (int row = firstRow; row < endRow; row++) {
                int offset = row * columns;
                blocked.set(offset + firstColumn, offset + endColumn);
            }
        }
        return blocked == null ? total : total - blocked.cardinality();
    }
}
