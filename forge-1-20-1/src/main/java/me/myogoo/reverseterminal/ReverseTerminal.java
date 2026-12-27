package me.myogoo.reverseterminal;

import me.myogoo.reverseterminal.client.RTPanelConfigPlatform;
import me.myogoo.reverseterminal.network.RTNetwork;
import me.myogoo.reverseterminal.part.RTParts;
import me.myogoo.reverseterminal.part.RTUpgrades;
import me.myogoo.reverseterminal.server.RTSessions;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerContainerEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;

@Mod(ReverseTerminal.MOD_ID)
public final class ReverseTerminal {
    public static final String MOD_ID = "reverseterminal";

    public ReverseTerminal(FMLJavaModLoadingContext context) {
        RTPanelConfigPlatform.register(context);
        RTParts.register(context.getModEventBus());
        RTUpgrades.register(context.getModEventBus());
        RTNetwork.register();
        var bus = MinecraftForge.EVENT_BUS;
        bus.addListener(EventPriority.LOWEST, true, ReverseTerminal::useBlock);
        bus.addListener((PlayerContainerEvent.Open e) -> RTSessions.open(e.getEntity(), e.getContainer()));
        bus.addListener((PlayerContainerEvent.Close e) -> RTSessions.close(e.getEntity(), e.getContainer()));
        bus.addListener((PlayerEvent.PlayerLoggedOutEvent e) -> RTSessions.logout(e.getEntity()));
        bus.addListener((TickEvent.ServerTickEvent e) -> {
            if (e.phase == TickEvent.Phase.END) {
                RTSessions.tick(e.getServer().getAverageTickTime(), 50.0f, e::haveTime);
            }
        });
        bus.addListener((ServerStoppedEvent e) -> RTSessions.stop());
    }

    private static void useBlock(PlayerInteractEvent.RightClickBlock event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            RTSessions.interaction(player, event.getHand(), event.isCanceled() ? null : event.getHitVec());
        }
    }
}
