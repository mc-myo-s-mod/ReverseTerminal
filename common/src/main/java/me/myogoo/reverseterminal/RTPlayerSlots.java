package me.myogoo.reverseterminal;

import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/** The shortcut only moves real stacks in the player's main inventory and hotbar. */
public final class RTPlayerSlots {
    private RTPlayerSlots() {}

    public static boolean isInventorySlot(AbstractContainerMenu menu, Player player, Slot slot) {
        if (player.containerMenu != menu || !menu.getCarried().isEmpty() || slot == null) return false;
        if (slot.container != player.getInventory()) return false;
        int index = slot.getContainerSlot();
        return index >= 0 && index < Inventory.INVENTORY_SIZE && slot.isActive();
    }

    public static Slot depositSource(AbstractContainerMenu menu, Player player, int menuSlot) {
        if (menuSlot < 0 || menuSlot >= menu.slots.size()) return null;
        var slot = menu.getSlot(menuSlot);
        if (!isInventorySlot(menu, player, slot) || !slot.mayPickup(player)) return null;
        var stack = player.getInventory().getItem(slot.getContainerSlot());
        // Ignore virtual or special-purpose slots even when they wrap the player inventory.
        return !stack.isEmpty() && slot.getItem() == stack && slot.mayPlace(stack) ? slot : null;
    }
}
