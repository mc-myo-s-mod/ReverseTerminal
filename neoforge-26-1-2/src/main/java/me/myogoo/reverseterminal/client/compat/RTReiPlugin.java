package me.myogoo.reverseterminal.client.compat;

import appeng.api.stacks.AEFluidKey;
import dev.architectury.fluid.FluidStack;
import me.shedaniel.rei.api.client.registry.screen.ScreenRegistry;
import me.shedaniel.rei.api.common.entry.EntryStack;
import me.shedaniel.rei.api.common.util.EntryStacks;
import me.shedaniel.rei.forge.REIPluginClient;
import net.neoforged.fml.ModList;

@REIPluginClient
public final class RTReiPlugin extends RTReiPluginBase {
    @Override
    public void registerScreens(ScreenRegistry registry) {
        super.registerScreens(registry);
        if (ModList.get().isLoaded("sophisticatedcore")) RTReiStorageRenderer.register();
    }

    @Override
    protected EntryStack<?> fluidIngredient(AEFluidKey key) {
        return EntryStacks.of(FluidStack.create(key.getFluid(), key.getAmountPerUnit(), key.toStack(1).getComponentsPatch()));
    }
}
