package me.myogoo.reverseterminal.client;

import java.util.Objects;
import java.util.function.Consumer;

/** The viewer has no common change event. Poll it, but publish RT edits only from the field's responder. */
final class RTSearchSync {
    private RTViewerSearch source;
    private String lastQuery;
    private boolean receiving;

    boolean linked() {
        return source != null;
    }

    void pull(RTViewerSearch viewer, Consumer<String> field) {
        if (viewer == null) {
            source = null;
            lastQuery = null;
            return;
        }
        String query = Objects.requireNonNullElse(viewer.read().get(), "");
        if (source == viewer && query.equals(lastQuery)) return;
        source = viewer;
        lastQuery = query;
        receive(field, query);
    }

    /** Apply an explicit opening or crafting-return query to both ends of the link. */
    void apply(RTViewerSearch viewer, String query, Consumer<String> field) {
        if (viewer == null) return;
        publish(viewer, query);
        receive(field, query);
    }

    private void receive(Consumer<String> field, String query) {
        receiving = true;
        try {
            field.accept(query);
        } finally {
            receiving = false;
        }
    }

    void publish(RTViewerSearch viewer, String query) {
        if (receiving || viewer == null) return;
        source = viewer;
        lastQuery = query;
        if (!query.equals(viewer.read().get())) viewer.write().accept(query);
    }
}
