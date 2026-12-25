package me.myogoo.reverseterminal.server;

import appeng.api.networking.IGrid;
import appeng.api.parts.PartHelper;
import me.myogoo.reverseterminal.part.ReverseTerminalPart;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/** The physical connection stays the same while AE2 switches between its own menus. */
record RTTarget(BlockEntity block, ReverseTerminalPart part, BlockPos cable, Direction side,
                InteractionHand hand, BlockHitResult hit) {
    /** Replay the block interaction so protection hooks and the machine's opening payload run again. */
    void reopen(ServerPlayer player) {
        var previous = player.containerMenu;
        var inventory = player.getInventory();
        var held = player.getItemInHand(hand);
        int slot = held.isEmpty() ? -1 : handSlot(inventory, held);
        boolean shifting = player.isShiftKeyDown();
        // GameMode and block hooks also read the actual hand. Passing EMPTY alone can
        // still use a wrench, place a block or transfer a container's contents.
        try {
            if (slot >= 0) inventory.setItem(slot, ItemStack.EMPTY);
            if (shifting) player.setShiftKeyDown(false);
            if (player.getItemInHand(hand).isEmpty()) {
                player.gameMode.useItemOn(player, player.level(), ItemStack.EMPTY, hand, hit);
            }
        } finally {
            if (shifting) player.setShiftKeyDown(true);
            if (slot >= 0) {
                var received = inventory.getItem(slot);
                inventory.setItem(slot, held);
                if (!received.isEmpty() && received != held) inventory.placeItemBackInInventory(received);
                // The new menu's initial slot snapshot was sent while this slot was empty.
                if (player.containerMenu != previous) player.containerMenu.broadcastChanges();
            }
        }
    }

    private int handSlot(Inventory inventory, ItemStack held) {
        // Save the exact slot before a mod can change the player's selected hotbar index.
        if (hand == InteractionHand.OFF_HAND && inventory.getItem(Inventory.SLOT_OFFHAND) == held) {
            return Inventory.SLOT_OFFHAND;
        }
        for (int i = 0; i < Inventory.getSelectionSize(); i++) {
            if (inventory.getItem(i) == held) return i;
        }
        throw new IllegalStateException("Cannot identify held stack for RT machine return");
    }

    boolean validMachine(ServerPlayer player) {
        var level = player.level();
        var pos = block.getBlockPos();
        return !player.hasDisconnected() && player.isAlive() && !player.isSpectator()
                && block.getLevel() == level && !block.isRemoved()
                && player.distanceToSqr(Vec3.atCenterOf(pos)) <= 64
                && level.hasChunkAt(pos) && level.getBlockEntity(pos) == block && level.mayInteract(player, pos);
    }

    boolean valid(ServerPlayer player) {
        var level = player.level();
        var facing = side.getOpposite();
        return validMachine(player) && part.getSide() == facing && level.hasChunkAt(cable)
                && cable.relative(facing).equals(block.getBlockPos())
                && PartHelper.getPart(level, cable, facing) == part && level.mayInteract(player, cable);
    }

    IGrid onlineGrid() {
        var node = part.getActionableNode();
        return node != null && node.isActive() ? node.getGrid() : null;
    }
}
