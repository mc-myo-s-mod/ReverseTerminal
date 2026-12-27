package me.myogoo.reverseterminal.client;

import static org.junit.jupiter.api.Assertions.*;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

class RTSearchSyncTest {
    private String text = "iron";
    private final List<String> writes = new ArrayList<>();
    private final RTViewerSearch viewer = new RTViewerSearch(() -> text, query -> {
        text = query;
        writes.add(query);
    }, () -> false);

    @Test
    void viewerEditsAndClearReachTheFieldWithoutEchoOrRepeatedCaretResets() {
        var sync = new RTSearchSync();
        var values = new ArrayList<String>();
        for (String value : List.of("iron", "iron", "금", "")) {
            text = value;
            sync.pull(viewer, query -> {
                values.add(query);
                sync.publish(viewer, query + " changed");
            });
        }
        assertEquals(List.of("iron", "금", ""), values);
        assertTrue(writes.isEmpty());
    }

    @Test
    void terminalEditsAndClearPublishOnceAndDetachingDoesNotModifyTheViewer() {
        var sync = new RTSearchSync();
        sync.publish(viewer, "diamond");
        sync.publish(viewer, "diamond");
        sync.pull(viewer, value -> fail("RT should retain its caret"));
        sync.publish(viewer, "");
        assertTrue(sync.linked());
        sync.pull(null, value -> fail("Detached viewer changed the field"));
        assertFalse(sync.linked());
        sync.publish(null, "local");
        assertEquals(List.of("diamond", ""), writes);
        text = "new";
        sync.pull(viewer, value -> assertEquals("new", value));
        assertTrue(sync.linked());
    }

    @Test
    void deferredClearUpdatesTheFieldAndViewerWithoutEcho() {
        var sync = new RTSearchSync();
        var values = new ArrayList<String>();
        sync.pull(viewer, values::add);
        sync.apply(viewer, "", query -> {
            values.add(query);
            sync.publish(viewer, query + " echo");
        });
        sync.pull(viewer, value -> fail("The local field already received the clear"));
        assertEquals(List.of("iron", ""), values);
        assertEquals(List.of(""), writes);
    }
}
