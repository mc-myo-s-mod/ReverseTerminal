package me.myogoo.reverseterminal.server;

import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Consumer;

import appeng.api.networking.IGrid;
import appeng.api.networking.energy.IEnergySource;
import appeng.api.util.AEColor;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/** Keep WTLib classes out of the normal part and menu paths when the add-on is absent. */
public abstract class RTWireless extends RTAccess {
    private static boolean enabled;

    final ServerPlayer player;
    final ItemStack stack;
    final long locatorId = ThreadLocalRandom.current().nextLong();

    RTWireless(ServerPlayer player, ItemStack stack) {
        this.player = player;
        this.stack = stack;
    }

    static boolean enabled() { return enabled; }

    public static void setup(Item card) {
        RTWirelessPlatform.register(card);
        enabled = true;
    }

    static void discover(ServerPlayer player, Consumer<RTWireless> sink) {
        if (enabled) RTWirelessPlatform.find(player, sink);
    }

    static RTWireless activeCrafting(ServerPlayer player, long locatorId) {
        return RTSessions.craftingWireless(player, locatorId);
    }

    @Override
    final Object identity() {
        return stack;
    }

    @Override
    final int color() {
        return AEColor.TRANSPARENT.mediumVariant;
    }

    abstract IEnergySource energy();

    @Override
    final IEnergySource energy(IGrid grid) {
        return energy();
    }
}
