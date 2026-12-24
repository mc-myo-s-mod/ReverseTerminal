package me.myogoo.reverseterminal;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/** The shortcut only moves real stacks in the player's main inventory and hotbar. */
public final class RTPlayerSlots {
    private RTPlayerSlots() {}

    public static Slot depositSource(AbstractContainerMenu menu, Player player, int menuSlot) {
        if (player.containerMenu != menu || menuSlot < 0 || menuSlot >= menu.slots.size()
                || !menu.getCarried().isEmpty()) return null;
        var slot = menu.getSlot(menuSlot);
        var inventory = player.getInventory();
        if (slot.container != inventory) return null;
        int index = slot.getContainerSlot();
        if (index < 0 || index >= Inventory.INVENTORY_SIZE || !slot.isActive() || !slot.mayPickup(player)) return null;
        var stack = inventory.getItem(index);
        // Ignore virtual or special-purpose slots even when they wrap the player inventory.
        return !stack.isEmpty() && slot.getItem() == stack && slot.mayPlace(stack) ? slot : null;
    }

    // A stale-click guard, never a source of item type or quantity for the transfer.
    public static int stackSignature(ItemStack stack) {
        int item = BuiltInRegistries.ITEM.getKey(stack.getItem()).hashCode();
        return (item * 31 + stack.getCount()) * 31 + stack.getDamageValue();
    }
}
