package me.myogoo.reverseterminal.client.compat;

import appeng.api.stacks.AEFluidKey;
import dev.architectury.event.CompoundEventResult;
import me.myogoo.reverseterminal.client.RTOverlay;
import me.shedaniel.math.Rectangle;
import me.shedaniel.rei.api.client.plugins.REIClientPlugin;
import me.shedaniel.rei.api.client.registry.screen.ScreenRegistry;
import me.shedaniel.rei.api.common.entry.EntryStack;
import me.shedaniel.rei.api.common.util.EntryStacks;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.Rect2i;

public abstract class RTReiPluginBase implements REIClientPlugin {
    @Override
    public void registerScreens(ScreenRegistry registry) {
        var zones = registry.exclusionZones();
        zones.register(Screen.class, (Screen screen) -> RTOverlay.hostExclusions(screen).stream()
                .map(rect -> new Rectangle(rect.getX(), rect.getY(), rect.getWidth(), rect.getHeight())).toList());
        registry.registerFocusedStack((screen, mouse) -> {
            var hit = RTOverlay.hovered(screen, mouse.x, mouse.y);
            if (hit == null) {
                return CompoundEventResult.pass();
            }
            var entry = hit.entry();
            var ingredient = entry.key() instanceof AEFluidKey fluid
                    ? fluidIngredient(fluid) : EntryStacks.of(entry.stack());
            return CompoundEventResult.interruptTrue(ingredient);
        });
        RTOverlay.setRecipeViewerAreas("rei", screen -> zones.getExclusionZones(screen).stream()
                .map(rect -> new Rect2i(rect.x, rect.y, rect.width, rect.height)).toList());
    }
    protected abstract EntryStack<?> fluidIngredient(AEFluidKey key);
}
