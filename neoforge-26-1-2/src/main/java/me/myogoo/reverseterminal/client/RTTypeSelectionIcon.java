package me.myogoo.reverseterminal.client;

import java.util.List;
import java.util.function.Supplier;

import appeng.client.gui.widgets.ToggleButton;
import appeng.util.Icon;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

final class RTTypeSelectionIcon extends ToggleButton {
    private final Supplier<List<Component>> tooltip;

    RTTypeSelectionIcon(Runnable pressed, Supplier<List<Component>> tooltip) {
        // The item/fluid-only cells in modern AE2's icon atlas are unused placeholders.
        super(Icon.BACK, Icon.TYPE_FILTER_ALL, ignored -> pressed.run());
        this.tooltip = tooltip;
    }

    static boolean shiftDown() {
        return Minecraft.getInstance().hasShiftDown();
    }

    @Override
    public List<Component> getTooltipMessage() {
        return tooltip.get();
    }
}
