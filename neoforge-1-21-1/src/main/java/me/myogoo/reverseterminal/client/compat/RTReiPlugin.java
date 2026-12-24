package me.myogoo.reverseterminal.client.compat;

import appeng.api.stacks.AEFluidKey;
import dev.architectury.fluid.FluidStack;
import me.shedaniel.rei.api.common.entry.EntryStack;
import me.shedaniel.rei.api.common.util.EntryStacks;
import me.shedaniel.rei.forge.REIPluginClient;

@REIPluginClient
public final class RTReiPlugin extends RTReiPluginBase {
    @Override
    protected EntryStack<?> fluidIngredient(AEFluidKey key) {
        return EntryStacks.of(FluidStack.create(key.getFluid(), key.getAmountPerUnit(), key.toStack(1).getComponentsPatch()));
    }
}
