package me.myogoo.reverseterminal.client.compat;

import java.util.List;

import appeng.api.stacks.AEFluidKey;
import dev.emi.emi.api.EmiEntrypoint;
import dev.emi.emi.api.EmiPlugin;
import dev.emi.emi.api.EmiRegistry;
import dev.emi.emi.api.stack.EmiStack;
import dev.emi.emi.api.stack.EmiStackInteraction;
import dev.emi.emi.api.widget.Bounds;
import me.myogoo.reverseterminal.client.RTOverlay;
import net.minecraft.client.renderer.Rect2i;

@EmiEntrypoint
public final class RTEmiPlugin implements EmiPlugin {
    @Override
    public void register(EmiRegistry registry) {
        RTOverlay.setRecipeViewerAreas("emi", screen -> List.of(
                new Rect2i(0, 0, screen.width, 18),
                new Rect2i(0, screen.height - 24, 46, 24)));
        registry.addGenericExclusionArea((screen, consumer) -> {
            for (var rect : RTOverlay.hostExclusions(screen)) {
                consumer.accept(new Bounds(rect.getX(), rect.getY(), rect.getWidth(), rect.getHeight()));
            }
        });
        registry.addGenericStackProvider((screen, x, y) -> {
            var hit = RTOverlay.hovered(screen, x, y);
            if (hit == null) {
                return EmiStackInteraction.EMPTY;
            }
            var entry = hit.entry();
            var ingredient = entry.key() instanceof AEFluidKey fluid
                    ? RTEmiFluids.ingredient(fluid) : EmiStack.of(entry.stack());
            // Keep recipe/use shortcuts, but the RT slot owns all mouse buttons.
            return new EmiStackInteraction(ingredient, null, false);
        });
    }
}
