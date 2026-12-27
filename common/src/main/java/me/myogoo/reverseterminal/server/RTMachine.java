package me.myogoo.reverseterminal.server;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.CraftingMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/** Only a server-observed block menu can be replayed after an AE2 crafting screen. */
record RTMachine(Level level, BlockEntity block, InteractionHand hand, BlockHitResult hit) {
    static RTMachine capture(ServerPlayer player, InteractionHand hand, BlockHitResult hit) {
        var level = player.level();
        var pos = hit.getBlockPos();
        var block = level.getBlockEntity(pos);
        if (block == null) {
            // A vanilla crafting table has a menu but no block entity. Never infer a
            // replayable target from an arbitrary block clicked with an item in hand.
            if (!level.getBlockState(pos).is(Blocks.CRAFTING_TABLE)) return null;
        } else if (block.isRemoved()) {
            return null;
        }
        return new RTMachine(level, block, hand, hit);
    }

    boolean matches(ServerPlayer player, AbstractContainerMenu menu) {
        if (player.level() != level) return false;
        if (block != null) return !block.isRemoved() && block.getLevel() == level;
        return menu.getClass() == CraftingMenu.class && level.getBlockState(hit.getBlockPos()).is(Blocks.CRAFTING_TABLE);
    }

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
        var pos = hit.getBlockPos();
        if (player.hasDisconnected() || !player.isAlive() || player.isSpectator() || player.level() != level
                || player.distanceToSqr(Vec3.atCenterOf(pos)) > 64 || !level.hasChunkAt(pos)
                || !level.mayInteract(player, pos)) return false;
        if (block == null) return level.getBlockState(pos).is(Blocks.CRAFTING_TABLE);
        return block.getLevel() == level && !block.isRemoved() && level.getBlockEntity(pos) == block;
    }
}
