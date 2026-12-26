package me.myogoo.reverseterminal.server;

import java.util.function.Consumer;

import appeng.integration.modules.curios.CuriosIntegration;
import appeng.menu.locator.ItemMenuHostLocator;
import appeng.menu.locator.MenuLocators;
import net.minecraft.server.level.ServerPlayer;

final class RTWirelessCurios {
    private RTWirelessCurios() {
    }

    static void find(ServerPlayer player, Consumer<ItemMenuHostLocator> sink) {
        var curios = player.getCapability(CuriosIntegration.ITEM_HANDLER);
        if (curios == null) return;
        for (int slot = 0; slot < curios.getSlots(); slot++) {
            if (!curios.getStackInSlot(slot).isEmpty()) sink.accept(MenuLocators.forCurioSlot(slot));
        }
    }
}
