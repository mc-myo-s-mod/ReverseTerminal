package me.myogoo.reverseterminal.client;

import me.myogoo.myotus.api.client.PanelRect;

/** An inset view on the main frame with an independent scrollbar. */
record RTOptionLayout(PanelRect box, int visible, int maxScroll) {
    static final int SIDE_MARGIN = 6;
    static final int TOP = RTPanelLayout.GRID_TOP - 2;
    static final int LABEL_OFFSET = RTClientPlatform.CHECKBOX_WIDTH + 4;
    private static final int DIVIDER_TOP = 10;
    private static final int LIST_TOP = 12;
    private static final int ROW_HEIGHT = 14;
    private static final int PITCH = ROW_HEIGHT + 1;
    private static final int TRACK_WIDTH = 7;
    private static final int TRACK_GAP = 3;

    static RTOptionLayout of(PanelRect body, int count) {
        var box = new PanelRect(body.x() + SIDE_MARGIN, body.y() + TOP,
                body.width() - 2 * SIDE_MARGIN, body.height() - TOP - RTPanelLayout.FOOTER);
        int available = box.height() - LIST_TOP;
        int visible = Math.min(count, Math.max(0, (available + PITCH - ROW_HEIGHT) / PITCH));
        return new RTOptionLayout(box, visible, count - visible);
    }

    PanelRect divider() {
        return new PanelRect(box.x(), box.y() + DIVIDER_TOP, box.width(), 1);
    }

    PanelRect row(int index) {
        int reserve = maxScroll > 0 ? TRACK_WIDTH + TRACK_GAP : 0;
        return new PanelRect(box.x(), box.y() + LIST_TOP + index * PITCH,
                box.width() - reserve, ROW_HEIGHT);
    }

    PanelRect track() {
        return new PanelRect(box.right() - TRACK_WIDTH, box.y() + LIST_TOP,
                TRACK_WIDTH, box.height() - LIST_TOP);
    }
}
