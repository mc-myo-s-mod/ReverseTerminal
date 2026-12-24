package me.myogoo.reverseterminal.client.compat;

import java.util.Collection;
import java.util.Optional;

import appeng.api.stacks.AEFluidKey;
import me.myogoo.reverseterminal.client.RTOverlay;
import mezz.jei.api.IModPlugin;
import mezz.jei.api.JeiPlugin;
import mezz.jei.api.gui.builder.IClickableIngredientFactory;
import mezz.jei.api.gui.handlers.IGlobalGuiHandler;
import mezz.jei.api.helpers.IPlatformFluidHelper;
import mezz.jei.api.registration.IGuiHandlerRegistration;
import mezz.jei.api.runtime.IClickableIngredient;
import mezz.jei.api.runtime.IJeiRuntime;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.Rect2i;
import net.minecraft.resources.Identifier;

@JeiPlugin
public final class RTJeiPlugin implements IModPlugin {
    @Override
    public Identifier getPluginUid() {
        return Identifier.fromNamespaceAndPath("reverseterminal", "overlay");
    }

    @Override
    public void registerGuiHandlers(IGuiHandlerRegistration registration) {
        registration.addGlobalGuiHandler(new IGlobalGuiHandler() {
            @Override
            public Collection<Rect2i> getGuiExtraAreas() {
                return RTOverlay.hostExclusions(Minecraft.getInstance().screen);
            }

            @Override
            public Optional<? extends IClickableIngredient<?>> getClickableIngredientUnderMouse(
                    IClickableIngredientFactory factory, double x, double y) {
                var hit = RTOverlay.hovered(Minecraft.getInstance().screen, x, y);
                if (hit == null) {
                    return Optional.empty();
                }
                if (hit.entry().key() instanceof AEFluidKey fluid) {
                    return fluidIngredient(registration.getJeiHelpers().getPlatformFluidHelper(), factory, fluid, hit.area());
                }
                return factory.createBuilder(hit.entry().stack()).buildWithArea(hit.area());
            }
        });
    }

    private static <T> Optional<IClickableIngredient<T>> fluidIngredient(IPlatformFluidHelper<T> helper,
            IClickableIngredientFactory factory, AEFluidKey key, Rect2i area) {
        T fluid = helper.create(key.getFluid().builtInRegistryHolder(), key.getAmountPerUnit(),
                key.toStack(1).getComponentsPatch());
        return factory.createBuilder(helper.getFluidIngredientType(), fluid).buildWithArea(area);
    }

    @Override
    public void onRuntimeAvailable(IJeiRuntime runtime) {
        RTOverlay.setRecipeViewerAreas("jei", screen -> runtime.getScreenHelper().getGuiExclusionAreas(screen).toList());
    }

    @Override
    public void onRuntimeUnavailable() {
        RTOverlay.setRecipeViewerAreas("jei", null);
    }
}
