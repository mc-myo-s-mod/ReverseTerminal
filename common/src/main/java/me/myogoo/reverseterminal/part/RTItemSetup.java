package me.myogoo.reverseterminal.part;

import appeng.api.upgrades.Upgrades;
import me.myogoo.myotus.api.MyotusAPI;
import me.myogoo.reverseterminal.server.RTWireless;

final class RTItemSetup {
    private RTItemSetup() {}

    // Myotus retains suppliers, so register once during common setup, not on each tab rebuild.
    static void register(boolean wireless) {
        var tab = MyotusAPI.creativeTabs();
        tab.registerCreativeTabItem(RTParts.REVERSE_TERMINAL);
        if (wireless) {
            RTWireless.setup(RTParts.REVERSE_TERMINAL_CARD.get());
            tab.registerCreativeTabItem(RTParts.REVERSE_TERMINAL_CARD);
        }

        var inductionCard = RTUpgrades.card();
        if (inductionCard != null) Upgrades.add(inductionCard, RTParts.REVERSE_TERMINAL.get(), 1);
    }
}
