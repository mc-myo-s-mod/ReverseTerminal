package me.myogoo.reverseterminal;

import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.AEKey;
import net.minecraft.world.item.ItemStack;

/** The stack is a cached preview for item rows, never a source for server-side transfers. */
public record RTEntry(int id, AEKey key, long amount, boolean craftable, ItemStack stack) {
    public RTEntry(int id, AEKey key, long amount, boolean craftable) {
        this(id, key, amount, craftable, key instanceof AEItemKey item ? item.toStack() : ItemStack.EMPTY);
    }
}
