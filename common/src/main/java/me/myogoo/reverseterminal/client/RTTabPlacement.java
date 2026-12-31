package me.myogoo.reverseterminal.client;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.Predicate;

import me.myogoo.myotus.api.client.PanelPlacement;
import me.myogoo.myotus.api.client.PanelRect;

/** A minimized terminal is a compact Myotus panel, so its visual, input and viewer bounds stay identical. */
final class RTTabPlacement implements PanelPlacement {
    static final int WIDTH = 20;
    static final int HEIGHT = 20;
    private static final int GAP = 1;
    private static final PanelPlacement FALLBACK = PanelPlacement.fixed(WIDTH, HEIGHT);

    /** Dock anchor: tab right edge (left) and starting top edge (top). */
    record Edge(int left, int top) {
        private static final int ATTACH_GAP = 8;

        static Edge resolve(PanelRect host, Iterable<PanelRect> areas) {
            int left = host.x();
            int top = host.y();
            boolean shifted = false;
            while (true) {
                int tabX = left - (shifted ? GAP : 0) - WIDTH;
                var tab = new PanelRect(tabX, top, WIDTH, HEIGHT);
                int nextLeft = left;
                int blockerTop = Integer.MAX_VALUE;
                for (var area : areas) {
                    if (area.width() <= 0 || area.height() <= 0) continue;
                    if (area.x() >= left) continue;
                    // Only follow elements attached to the host's left side, not distant HUD/viewer chrome.
                    if (area.right() < left - ATTACH_GAP || area.right() > host.right()) continue;
                    if (!area.padded(GAP).intersects(tab)) continue;
                    if (area.x() < nextLeft) nextLeft = area.x();
                    if (area.y() < blockerTop) blockerTop = area.y();
                }
                if (nextLeft == left) {
                    return new Edge(shifted ? left - GAP : left, top);
                }
                left = nextLeft;
                top = blockerTop;
                shifted = true;
            }
        }
    }

    private final PanelPlacement grid;
    private Edge edge;
    private int reserved;
    private int later;
    private List<PanelRect> movedTabs = List.of();
    private boolean minimized;
    private boolean tabPosition;
    private PanelRect pendingTab;
    private PanelRect preferredTab;
    private Context tabContext;

    RTTabPlacement(PanelPlacement grid) {
        this.grid = grid;
    }

    // A lone panel always uses the class key, even if the original network went offline.
    static String screenKey(Class<?> screenClass, int route, Predicate<String> inUse) {
        String key = screenClass.getName();
        return inUse.test(key) ? key + "/route/" + route : key;
    }

    boolean usingTabPosition() { return tabPosition; }
    PanelRect preferredTab() { return preferredTab; }

    void useTabPosition(boolean value) {
        tabPosition = value;
        pendingTab = null;
        preferredTab = null;
    }

    boolean minimized() { return minimized; }
    boolean hasReservations() { return reserved > 0 || !movedTabs.isEmpty(); }
    void minimize(boolean value) { minimized = value; }

    boolean updateDock(Edge next, int total, int after, List<PanelRect> moved) {
        if (next.equals(edge) && total == reserved && after == later && movedTabs.equals(moved)) return false;
        movedTabs = List.copyOf(moved);
        edge = next;
        reserved = total;
        later = after;
        return true;
    }

    @Override
    public Optional<PanelRect> place(Context context) {
        // Only consume a restore from this layout. Myotus skips restore when a
        // preference is reset or its origin no longer fits the viewport.
        var saved = pendingTab;
        pendingTab = null;
        preferredTab = null;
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
        preferredTab = saved;
        if (saved != null && context.fits(saved)) return Optional.of(saved);
        return dock(context, edge);
    }

    @Override
    public Optional<PanelRect> restore(Context context, int x, int y) {
        // Myotus restores the host-relative offset before adding peers. Defer the tab
        // choice to place() so we respect earlier panels and can re-expand on resize.
        if (tabPosition) {
            var tab = new PanelRect(x, y, WIDTH, HEIGHT);
            pendingTab = context.fits(tab) ? tab : null;
            return Optional.empty();
        }
        // Myotus omits peer rectangles while restoring a saved drag. Protect the whole dock here.
        return minimized ? Optional.empty() : grid.restore(reserve(context, reserved), x, y);
    }

    private Context reserve(Context context, int count) {
        if (count == 0 && movedTabs.isEmpty()) return context;
        var occupied = new ArrayList<>(context.obstacles());
        // A moved tab has priority over the default dock, but can yield the only space for a grid.
        for (var tab : movedTabs) {
            if (context.fits(tab)) occupied.add(tab);
        }
        if (occupied.size() > context.obstacles().size()) {
            context = new Context(context.viewport(), context.host(), occupied, context.allowOverlap());
        }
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
        int x = edge.left() - WIDTH;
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
