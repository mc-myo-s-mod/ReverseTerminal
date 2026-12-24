package me.myogoo.reverseterminal.client;

import java.util.Optional;

import me.myogoo.myotus.api.client.PanelPlacement;
import me.myogoo.myotus.api.client.PanelRect;
import me.myogoo.reverseterminal.client.RTPanelLayout.Placement;
import me.myogoo.reverseterminal.client.RTPanelSizes.Size;

/** Myotus captures the pointer and owns movement. RT only changes the grid at its current origin. */
final class RTPanelResizeController implements PanelPlacement {
    private record Drag(double x, double y, PanelRect origin, Size start) {}

    private RTPanelConfig config;
    private int maxRows;
    private Size preferred;
    private PanelPlacement grid;
    private Context context;
    private Drag drag;
    private Size target;
    private boolean interrupted;
    private PanelRect preview;
    private PanelRect localAnchor;

    RTPanelResizeController(RTPanelConfig config, int maxRows, Size preferred) {
        this.preferred = preferred;
        configure(config, maxRows);
    }

    boolean configure(RTPanelConfig config, int styleRows) {
        int rows = Math.min(config.maxRows(), styleRows);
        if (config.equals(this.config) && maxRows == rows) return false;
        this.config = config;
        maxRows = rows;
        cancel();
        grid = RTPanelLayout.grid(config, maxRows, preferred);
        return true;
    }

    boolean enabled() { return config.resizable(); }
    boolean active() { return drag != null; }

    @Override
    public Optional<PanelRect> place(Context context) {
        if (active()) return preview(context);
        if (this.context != null && (!context.viewport().equals(this.context.viewport())
                || !context.host().equals(this.context.host()))) localAnchor = null;
        this.context = context;
        if (preferred != null) {
            // A panel that was only resized has no Myotus move offset. Leave room to grow
            // back into the initial footprint on the next open, even to the left of a machine.
            var anchor = localAnchor != null ? localAnchor
                    : RTPanelLayout.grid(config, maxRows, null).place(context).orElse(null);
            if (anchor != null) {
                var atOrigin = grid.restore(context, anchor.x(), anchor.y());
                if (localAnchor != null && atOrigin.isPresent()) return atOrigin;
                if (atOrigin.isPresent() && size(atOrigin.get()).equals(preferred)) return atOrigin;
            }
        }
        return grid.place(context);
    }

    @Override
    public Optional<PanelRect> restore(Context context, int x, int y) {
        if (active()) return preview(context);
        this.context = context;
        // Myotus has a saved move offset. Let it take precedence over the local resize origin.
        localAnchor = null;
        return grid.restore(context, x, y);
    }

    private Optional<PanelRect> preview(Context context) {
        if (!this.context.viewport().equals(context.viewport()) || !this.context.host().equals(context.host())) {
            interrupted = true;
        }
        this.context = context;
        if (!context.fits(preview)) {
            interrupted = true;
            // A tab opened or the viewport changed during a gesture. Never change sides.
            var origin = drag.origin();
            var smaller = RTPanelLayout.grid(config, maxRows, size(preview))
                    .restore(context, origin.x(), origin.y());
            if (smaller.isEmpty()) return Optional.empty();
            preview = smaller.get();
        }
        return Optional.of(preview);
    }

    private static Size size(PanelRect bounds) {
        var current = Placement.in(bounds);
        return new Size(current.columns(), current.rows());
    }

    void begin(PanelRect bounds, double x, double y) {
        if (!enabled() || context == null) return;
        interrupted = false;
        preview = bounds;
        target = size(bounds);
        drag = new Drag(x, y, bounds, target);
    }

    // Return true only if Myotus needs to lay out a different grid.
    boolean dragTo(double x, double y) {
        if (!active() || interrupted) return false;
        int columns = dimension(drag.start().columns(), x - drag.x(), config.minColumns(), config.maxColumns());
        int rows = dimension(drag.start().rows(), y - drag.y(), Math.min(config.minRows(), maxRows), maxRows);
        if (columns == target.columns() && rows == target.rows()) return false;
        target = new Size(columns, rows);

        // Shrinks free space first. Advance from the last valid grid independently on
        // each axis so a blocked edge cannot suppress growth along the other edge.
        var last = size(preview);
        int w = Math.min(columns, last.columns());
        int h = Math.min(rows, last.rows());
        while (w < columns && fits(w + 1, h)) w++;
        while (h < rows && fits(w, h + 1)) h++;
        if (w == last.columns() && h == last.rows()) return false;
        preview = RTPanelLayout.anchored(context, drag.origin(), w, h, maxRows);
        return true;
    }

    private boolean fits(int columns, int rows) {
        return context.fits(RTPanelLayout.anchored(context, drag.origin(), columns, rows, maxRows));
    }

    private static int dimension(int start, double delta, int min, int max) {
        return (int) Math.max(min, Math.min(max, start + Math.rint(delta / RTPanelLayout.CELL)));
    }

    /** Commit only the axes the player actually changed. Preserve temporarily restricted preferences. */
    Size finish() {
        if (!active()) return null;
        var start = drag.start();
        var end = size(preview);
        cancel();
        if (interrupted || end.equals(start)) return null;
        localAnchor = preview;
        preferred = new Size(preferred != null && start.columns() == end.columns() ? preferred.columns() : end.columns(),
                preferred != null && start.rows() == end.rows() ? preferred.rows() : end.rows());
        grid = RTPanelLayout.grid(config, maxRows, preferred);
        return preferred;
    }

    void cancel() {
        drag = null;
    }

    void reset() {
        cancel();
        preferred = null;
        localAnchor = null;
        grid = RTPanelLayout.grid(config, maxRows, null);
    }
}
