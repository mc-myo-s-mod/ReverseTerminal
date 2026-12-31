package me.myogoo.reverseterminal.mixin;

import java.util.Set;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import me.myogoo.reverseterminal.client.compat.RTJeiGridCounter;
import mezz.jei.common.util.ImmutableRect2i;
import mezz.jei.gui.overlay.ingredients.IngredientGridLayout;

@Pseudo
@Mixin(targets = "mezz.jei.gui.overlay.ingredients.IngredientGridLayout", remap = false, priority = 900)
abstract class JeiIngredientGridLayoutMixin {
    // PR #4675 removes this particular call. Leave JEI in charge when it is absent,
    // and never intercept the real slot list used for drawing or handling input.
    @Inject(method = "calculateAvailableSlotCount(Lmezz/jei/common/util/ImmutableRect2i;Ljava/util/Set;)I",
            at = @At(value = "INVOKE", target = "Lmezz/jei/gui/overlay/ingredients/IngredientGridLayout;"
                    + "calculateSlots(Lmezz/jei/common/util/ImmutableRect2i;Ljava/util/Set;"
                    + "Lmezz/jei/common/util/ImmutablePoint2i;I)Ljava/util/List;"),
            cancellable = true, require = 0, expect = 0, allow = 1)
    private static void reverseterminal$countAvailableSlots(ImmutableRect2i area, Set<ImmutableRect2i> exclusions,
            CallbackInfoReturnable<Integer> result) {
        result.setReturnValue(RTJeiGridCounter.count(area, exclusions,
                IngredientGridLayout.INGREDIENT_WIDTH, IngredientGridLayout.INGREDIENT_HEIGHT));
    }
}
