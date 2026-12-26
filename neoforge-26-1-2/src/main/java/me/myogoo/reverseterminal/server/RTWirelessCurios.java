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
        CuriosIntegration.forEachStack(player, (type, slot, stack) -> {
            if (!stack.isEmpty()) sink.accept(MenuLocators.forCurioSlot(type, slot));
        });
    }
}
