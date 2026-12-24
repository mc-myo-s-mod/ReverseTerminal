package me.myogoo.reverseterminal.client.compat;

import com.mojang.logging.LogUtils;
import dev.architectury.event.events.client.ClientGuiEvent;
import me.myogoo.reverseterminal.client.RTClientState;
import me.shedaniel.rei.api.client.REIRuntime;
import me.shedaniel.rei.api.client.gui.compat.GuiGraphics;
import me.shedaniel.rei.api.client.registry.screen.ScreenRegistry;
import net.minecraft.client.Minecraft;
import net.minecraft.world.InteractionResult;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.p3pp3rf1y.sophisticatedcore.client.gui.StorageScreenBase;

/**
 * SophisticatedCore 26.1.2 can emit only the container foreground event. REI then
 * skips both its background draw and its fallback, leaving a fresh overlay at 0x0.
 * Supply the missing draw before Myotus renders the panels. REI still handles all input.
 */
final class RTReiStorageRenderer {
    private static boolean registered;
    private static boolean background;
    private static boolean foreground;
    private static boolean failed;

    private RTReiStorageRenderer() {}

    static synchronized void register() {
        if (registered) return;
        registered = true;
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, RTReiStorageRenderer::begin);
        ClientGuiEvent.RENDER_CONTAINER_BACKGROUND.register((screen, graphics, x, y, time) -> background = true);
        ClientGuiEvent.RENDER_CONTAINER_FOREGROUND.register((screen, graphics, x, y, time) -> foreground = true);
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, RTReiStorageRenderer::finish);
    }

    private static void begin(ScreenEvent.Render.Pre event) {
        background = foreground = false;
    }

    private static void finish(ScreenEvent.Render.Post event) {
        if (failed || background || !foreground || !(event.getScreen() instanceof StorageScreenBase<?> screen)) return;
        var client = Minecraft.getInstance();
        if (client.screen != screen || client.player == null || client.player.containerMenu != screen.getMenu()
                || !RTClientState.active(screen.getMenu().containerId)) return;
        try {
            var rei = REIRuntime.getInstance();
            if (rei.getPreviousScreen() != screen || !rei.isOverlayVisible() || !usesDefaultRenderer(screen)) return;
            rei.getOverlay().ifPresent(overlay -> overlay.render(GuiGraphics.of(event.getGuiGraphics()),
                    event.getMouseX(), event.getMouseY(), event.getPartialTick()));
        } catch (RuntimeException | LinkageError error) {
            failed = true;
            LogUtils.getLogger().warn("Could not draw REI on a Sophisticated storage screen", error);
        }
    }

    private static boolean usesDefaultRenderer(StorageScreenBase<?> screen) {
        InteractionResult decision = InteractionResult.PASS;
        int providers = 0;
        // REI registers one default provider. Leave custom renderers and vetoes alone.
        for (var decider : ScreenRegistry.getInstance().getDeciders(screen)) {
            if (decision == InteractionResult.PASS) decision = decider.shouldScreenBeOverlaid(screen);
            if (decider.getRendererProvider() != null && ++providers > 1) return false;
        }
        return providers == 1 && decision.consumesAction();
    }
}
