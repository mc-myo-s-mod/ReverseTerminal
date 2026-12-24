package me.myogoo.reverseterminal.client.compat;

import java.util.Collection;
import java.util.Optional;

import appeng.api.stacks.AEFluidKey;
import me.myogoo.reverseterminal.client.RTOverlay;
import me.myogoo.reverseterminal.client.RTViewerSearch;
import mezz.jei.api.IModPlugin;
import mezz.jei.api.JeiPlugin;
import mezz.jei.api.constants.VanillaTypes;
import mezz.jei.api.gui.handlers.IGlobalGuiHandler;
import mezz.jei.api.helpers.IPlatformFluidHelper;
import mezz.jei.api.registration.IGuiHandlerRegistration;
import mezz.jei.api.runtime.IClickableIngredient;
import mezz.jei.api.runtime.IIngredientManager;
import mezz.jei.api.runtime.IJeiRuntime;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.Rect2i;
import net.minecraft.resources.ResourceLocation;

@JeiPlugin
public final class RTJeiPlugin implements IModPlugin {
    private IJeiRuntime runtime;

    @Override
    public ResourceLocation getPluginUid() {
        return ResourceLocation.fromNamespaceAndPath("reverseterminal", "overlay");
    }

    @Override
    public void registerGuiHandlers(IGuiHandlerRegistration registration) {
        registration.addGlobalGuiHandler(new IGlobalGuiHandler() {
            @Override
            public Collection<Rect2i> getGuiExtraAreas() {
                return RTOverlay.hostExclusions(Minecraft.getInstance().screen);
            }

            @Override
            public Optional<IClickableIngredient<?>> getClickableIngredientUnderMouse(double x, double y) {
                var hit = RTOverlay.hovered(Minecraft.getInstance().screen, x, y);
                if (hit == null || runtime == null) {
                    return Optional.empty();
                }
                var manager = runtime.getIngredientManager();
                if (hit.entry().key() instanceof AEFluidKey fluid) {
                    return fluidIngredient(runtime.getJeiHelpers().getPlatformFluidHelper(), manager, fluid, hit.area())
                            .map(ingredient -> ingredient);
                }
                return manager.createClickableIngredient(VanillaTypes.ITEM_STACK, hit.entry().stack(), hit.area(), true)
                        .map(ingredient -> ingredient);
            }
        });
    }

    private static <T> Optional<IClickableIngredient<T>> fluidIngredient(IPlatformFluidHelper<T> helper,
            IIngredientManager manager, AEFluidKey key, Rect2i area) {
        T fluid = helper.create(key.getFluid().builtInRegistryHolder(), key.getAmountPerUnit(), key.toStack(1).getComponentsPatch());
        return manager.createClickableIngredient(helper.getFluidIngredientType(), fluid, area, true);
    }

    @Override
    public void onRuntimeAvailable(IJeiRuntime runtime) {
        this.runtime = runtime;
        RTViewerSearch.setJei(new RTViewerSearch(() -> runtime.getIngredientFilter().getFilterText(),
                text -> runtime.getIngredientFilter().setFilterText(text),
                () -> runtime.getIngredientListOverlay().hasKeyboardFocus()));
        RTOverlay.setRecipeViewerAreas("jei", screen -> runtime.getScreenHelper().getGuiExclusionAreas(screen).toList());
    }

    @Override
    public void onRuntimeUnavailable() {
        RTViewerSearch.setJei(null);
        runtime = null;
        RTOverlay.setRecipeViewerAreas("jei", null);
    }
}
