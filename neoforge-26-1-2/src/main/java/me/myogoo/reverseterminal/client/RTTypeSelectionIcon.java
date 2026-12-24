package me.myogoo.reverseterminal.client;

import java.util.List;

import appeng.client.gui.widgets.ToggleButton;
import appeng.util.Icon;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

final class RTTypeSelectionIcon extends ToggleButton {
    RTTypeSelectionIcon(Runnable pressed) {
        // The item/fluid-only cells in modern AE2's icon atlas are unused placeholders.
        super(Icon.BACK, Icon.TYPE_FILTER_ALL, ignored -> pressed.run());
    }

    static boolean shiftDown() {
        return Minecraft.getInstance().hasShiftDown();
    }

    @Override
    public List<Component> getTooltipMessage() {
        return RTToolbarTypes.tooltip();
    }
}
