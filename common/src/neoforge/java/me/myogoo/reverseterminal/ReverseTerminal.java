package me.myogoo.reverseterminal;

import me.myogoo.reverseterminal.client.RTPanelConfigPlatform;
import me.myogoo.reverseterminal.network.RTNetwork;
import me.myogoo.reverseterminal.part.RTParts;
import me.myogoo.reverseterminal.part.RTUpgrades;
import me.myogoo.reverseterminal.server.RTSessions;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerContainerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.UseItemOnBlockEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

@Mod(ReverseTerminal.MOD_ID)
public final class ReverseTerminal {
    public static final String MOD_ID = "reverseterminal";

    public ReverseTerminal(IEventBus modBus, ModContainer container) {
        RTPanelConfigPlatform.register(container);
        RTParts.register(modBus);
        RTUpgrades.register(modBus);
        modBus.addListener(RTNetwork::register);
        var bus = NeoForge.EVENT_BUS;
        bus.addListener(EventPriority.LOWEST, true, ReverseTerminal::useBlock);
        bus.addListener((PlayerContainerEvent.Open e) -> RTSessions.open(e.getEntity(), e.getContainer()));
        bus.addListener((PlayerContainerEvent.Close e) -> RTSessions.close(e.getEntity(), e.getContainer()));
        bus.addListener((PlayerEvent.PlayerLoggedOutEvent e) -> RTSessions.logout(e.getEntity()));
        bus.addListener((ServerTickEvent.Post e) -> {
            var server = e.getServer();
            RTSessions.tick(server.getCurrentSmoothedTickTime(), server.tickRateManager().millisecondsPerTick(),
                    e::hasTime);
        });
        bus.addListener((ServerStoppedEvent e) -> RTSessions.stop());
    }

    private static void useBlock(UseItemOnBlockEvent event) {
        if (event.getPlayer() instanceof ServerPlayer player) {
            boolean block = !event.isCanceled() && event.getUsePhase() == UseItemOnBlockEvent.UsePhase.BLOCK;
            var context = event.getUseOnContext();
            RTSessions.interaction(player, event.getHand(), block ? new BlockHitResult(context.getClickLocation(),
                    context.getClickedFace(), event.getPos(), context.isInside()) : null);
        }
    }
}
