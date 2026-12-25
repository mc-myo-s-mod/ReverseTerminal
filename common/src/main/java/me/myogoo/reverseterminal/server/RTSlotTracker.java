package me.myogoo.reverseterminal.server;

import me.myogoo.reverseterminal.network.RTRequest;
import me.myogoo.reverseterminal.network.RTSlotVersions;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerListener;
import net.minecraft.world.item.ItemStack;

/** Keeps the exact server-side stacks corresponding to the last published player slots. */
final class RTSlotTracker implements ContainerListener {
    private final Inventory inventory;
    private final ItemStack[] snapshots = new ItemStack[Inventory.INVENTORY_SIZE];
    private final RTSlotVersions versions = new RTSlotVersions();
    private long route;
    private long dirty;

    RTSlotTracker(Inventory inventory) {
        this.inventory = inventory;
    }

    @Override
    public void slotChanged(AbstractContainerMenu menu, int slotIndex, ItemStack stack) {
        if (slotIndex < 0 || slotIndex >= menu.slots.size()) return;
        var slot = menu.getSlot(slotIndex);
        if (slot.container != inventory) return;
        int index = slot.getContainerSlot();
        if (index < 0 || index >= snapshots.length) return;
        snapshots[index] = stack.copy();
        dirty |= 1L << index;
    }

    @Override
    public void dataChanged(AbstractContainerMenu menu, int id, int value) {}

    // Vanilla fires the listener inside broadcastChanges. Publish only after it finishes, once per host tick.
    byte[] collect(AbstractContainerMenu menu, long token) {
        boolean first = route == 0;
        if (route != token) {
            route = token;
            dirty = RTSlotVersions.ALL;
        }
        if (first) {
            // Register after setting the route. A machine can close inside its initial broadcast.
            menu.addSlotListener(this);
            for (int i = 0; i < snapshots.length; i++) snapshots[i] = inventory.getItem(i).copy();
        }
        if (dirty == 0) return null;
        byte[] update = versions.advance(dirty);
        dirty = 0;
        return update;
    }

    boolean matches(RTRequest request, int index, ItemStack stack) {
        return request.matchesPlayerSlot(versions.get(index)) && (dirty & (1L << index)) == 0
                && ItemStack.matches(snapshots[index], stack);
    }

    void close(AbstractContainerMenu menu) {
        if (route != 0) menu.removeSlotListener(this);
    }
}
