package me.myogoo.reverseterminal.client;

import java.util.ArrayList;
import java.util.Optional;

import me.myogoo.myotus.api.client.PanelPlacement;
import me.myogoo.myotus.api.client.PanelRect;

/** A minimized terminal is a compact Myotus panel, so its visual, input and viewer bounds stay identical. */
final class RTTabPlacement implements PanelPlacement {
    static final int WIDTH = 23;
    static final int HEIGHT = 14;
    private static final int GAP = 2;
    private static final PanelPlacement FALLBACK = PanelPlacement.fixed(WIDTH, HEIGHT);

    /** Absolute outer corner of the section containing the leftmost active inventory column. */
    record Edge(int left, int top) {
        static Edge inventory(PanelRect host, int slotX, int slotY) {
            // Slot origins in vanilla inventory frames are inset 8 px horizontally, 18 px below the title.
            // A stepped screen can start its leftmost column well below the bounding box of the machine.
            return new Edge(slotX < host.x() ? slotX - 8 : host.x(), Math.max(host.y(), slotY - 18));
        }
    }

    private final PanelPlacement grid;
    private Edge edge;
    private int reserved;
    private int later;
    private boolean minimized;
    private Context tabContext;

    RTTabPlacement(PanelPlacement grid) {
        this.grid = grid;
    }

    boolean minimized() { return minimized; }
    boolean hasReservations() { return reserved > 0; }
    void minimize(boolean value) { minimized = value; }

    boolean updateDock(Edge next, int total, int after) {
        if (next.equals(edge) && total == reserved && after == later) return false;
        edge = next;
        reserved = total;
        later = after;
        return true;
    }

    @Override
    public Optional<PanelRect> place(Context context) {
        if (!minimized) {
            // The automatic context already contains preceding panels. Reserve the remaining tabs
            // after accounting for real machine widgets, e.g. a Sophisticated Storage upgrade strip.
            var protectedDock = reserve(context, later);
            var panel = grid.place(protectedDock);
            if (panel.isPresent()) return panel;
            if (protectedDock != context) {
                // If protecting the preferred dock costs an entire grid, let the tabs use a fallback.
                panel = grid.place(context);
                if (panel.isPresent()) return panel;
            }
        }
        tabContext = context;
        return dock(context, edge);
    }

    @Override
    public Optional<PanelRect> restore(Context context, int x, int y) {
        // Myotus omits peer rectangles while restoring a saved drag. Protect the whole dock here.
        return minimized ? Optional.empty() : grid.restore(reserve(context, reserved), x, y);
    }

    private Context reserve(Context context, int count) {
        if (count == 0) return context;
        var occupied = new ArrayList<>(context.obstacles());
        for (int i = 0; i < count; i++) {
            var next = dock(context, edge);
            if (next.isEmpty()) break;
            occupied.add(next.get());
            context = new Context(context.viewport(), context.host(), occupied, context.allowOverlap());
        }
        return context;
    }

    boolean needsSpace() {
        return tabContext != null && grid.place(tabContext).isEmpty();
    }

    static Optional<PanelRect> dock(Context context, Edge edge) {
        int x = edge.left() - WIDTH - GAP;
        int y = Math.max(context.viewport().y(), edge.top());
        int bottom = context.viewport().bottom();
        // Myotus includes already placed panels in obstacles, in attachment order (independent of focus).
        // Advance by full occupied spans, never by one pixel per pass.
        while (x >= context.viewport().x() && y + HEIGHT <= bottom) {
            var tab = new PanelRect(x, y, WIDTH, HEIGHT);
            int next = y;
            for (var obstacle : context.obstacles()) {
                if (obstacle.padded(GAP).intersects(tab)) next = Math.max(next, obstacle.bottom() + GAP);
            }
            if (next == y) {
                if (context.fits(tab)) return Optional.of(tab);
                break;
            }
            y = next;
        }
        return FALLBACK.place(context);
    }
}
