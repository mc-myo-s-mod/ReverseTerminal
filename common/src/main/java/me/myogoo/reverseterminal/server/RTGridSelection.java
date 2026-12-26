package me.myogoo.reverseterminal.server;

import me.myogoo.reverseterminal.network.RTUpdate;

/** Physical slots are visited first. An open storage menu suppresses only card-backed routes. */
final class RTGridSelection {
    private RTGridSelection() {}

    static <G> boolean accepts(G grid, G displayed, G[] selected, int index) {
        if (grid == null || index >= RTUpdate.FIRST_WIRELESS && grid == displayed) return false;
        for (int i = 0; i < index; i++) {
            if (selected[i] == grid) return false;
        }
        return true;
    }
}
