package me.myogoo.reverseterminal.client.compat;

import appeng.api.stacks.AEFluidKey;
import dev.emi.emi.api.neoforge.NeoForgeEmiStack;
import dev.emi.emi.api.stack.EmiStack;

final class RTEmiFluids {
    private RTEmiFluids() {
    }

    static EmiStack ingredient(AEFluidKey key) {
        return NeoForgeEmiStack.of(key.toStack(key.getAmountPerUnit()));
    }
}
