package me.myogoo.reverseterminal.client;

import me.myogoo.myotus.api.client.PanelRect;

/** The part's two arrows inside the cable-colored core of a 20 px button. */
final class RTTabIcon {
    // Horizontal runs of the upper arrow inside the 14 px core. Rotate 180° for its mate.
    private static final int[][] ARROW = {
            {3, 0, 7}, {4, 1, 6}, {5, 2, 5}, {4, 3, 6}, {3, 4, 4}, {8, 4, 2},
            {2, 5, 4}, {9, 5, 1}, {1, 6, 4}, {0, 7, 4}, {0, 8, 3}, {0, 9, 3},
            {1, 10, 2}, {2, 11, 1}
    };

    private RTTabIcon() {}

    static void draw(RTOverlayGraphics graphics, PanelRect bounds, int cable, boolean hover) {
        int x = bounds.x(), y = bounds.y();
        int accent = 0xff000000 | cable;
        int light = tint(cable, 0x58, 205);
        int shine = tint(cable, 0xc4, 86);
        graphics.fill(bounds, hover ? light : RTClientPlatform.TAB_EDGE);
        graphics.fill(new PanelRect(x + 1, y + 1, 18, 18), RTClientPlatform.TAB_SHADOW);
        graphics.fill(new PanelRect(x + 1, y + 1, 17, 17), RTClientPlatform.TAB_HIGHLIGHT);
        graphics.fill(new PanelRect(x + 2, y + 2, 16, 16), hover ? light : accent);
        graphics.fill(new PanelRect(x + 3, y + 3, 14, 14), tint(cable, 4, 124));
        for (var run : ARROW) {
            int dx = run[0], dy = run[1], width = run[2];
            graphics.fill(new PanelRect(x + 3 + dx, y + 3 + dy, width, 1), hover ? 0xffffffff : shine);
            graphics.fill(new PanelRect(x + 17 - dx - width, y + 16 - dy, width, 1), light);
        }
    }

    // Keep both arrows legible on black, white and uncolored fluix cables as well.
    private static int tint(int rgb, int floor, int scale) {
        int result = 0xff000000;
        for (int shift = 0; shift <= 16; shift += 8) {
            int channel = (rgb >>> shift) & 255;
            result |= Math.min(255, floor + channel * scale / 255) << shift;
        }
        return result;
    }
}
