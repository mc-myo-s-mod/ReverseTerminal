package me.myogoo.reverseterminal.client;

import java.util.List;

import net.minecraft.network.chat.Component;

/** Frame-local text for the topmost Myotus panel. */
abstract class RTPanelTooltip {
    private List<Component> lines = List.of();

    final void tooltip(Component line) {
        tooltip(List.of(line));
    }

    final void tooltip(List<Component> lines) {
        this.lines = lines;
    }

    final List<Component> tooltip() {
        return lines;
    }
}
