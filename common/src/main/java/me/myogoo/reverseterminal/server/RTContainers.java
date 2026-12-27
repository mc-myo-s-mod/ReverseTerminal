package me.myogoo.reverseterminal.server;

import appeng.api.behaviors.ContainerItemStrategies;
import appeng.api.config.Actionable;
import appeng.api.networking.IGrid;
import appeng.api.networking.energy.IEnergySource;
import appeng.api.networking.security.IActionSource;
import appeng.api.stacks.AEFluidKey;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.AEKey;
import appeng.api.storage.StorageHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.function.BooleanSupplier;

/** Use AE2's carried-item strategies, including any installed add-on's container types. */
final class RTContainers {
    private RTContainers() {}

    static boolean fill(ServerPlayer player, AbstractContainerMenu menu, IGrid grid, IEnergySource energy,
            IActionSource source, AEKey key) {
        if (key == null || key instanceof AEItemKey) return false;
        return withSingleContainer(player, menu, () -> fillOne(player, menu, grid, energy, source, key));
    }

    private static boolean fillOne(ServerPlayer player, AbstractContainerMenu menu, IGrid grid, IEnergySource energy,
            IActionSource source, AEKey key) {
        var storage = grid.getStorageService().getInventory();
        boolean borrowed = menu.getCarried().isEmpty();
        if (borrowed) {
            if (!(key instanceof AEFluidKey fluid) || fluid.getFluid().getBucket() == Items.AIR
                    || StorageHelper.poweredExtraction(energy, storage, AEItemKey.of(Items.BUCKET), 1, source) != 1) {
                return false;
            }
            menu.setCarried(new ItemStack(Items.BUCKET));
        }
        try {
            var ctx = ContainerItemStrategies.findCarriedContextForKey(key, player, menu);
            if (ctx == null) return false;
            var original = menu.getCarried().copy();
            long moved = RTTransfer.move(key.getAmountPerUnit(),
                    (n, sim) -> StorageHelper.poweredExtraction(energy, storage, key, n, source, mode(sim)),
                    (n, sim) -> ctx.insert(key, n, mode(sim)),
                    n -> storage.insert(key, n, Actionable.MODULATE, source),
                    verify -> {
                        var current = ContainerItemStrategies.findCarriedContextForKey(key, player, menu);
                        var content = current == null ? null : current.getExtractableContent();
                        if (content != null && key.equals(content.what())) return content.amount();
                        return ItemStack.matches(original, menu.getCarried()) ? 0 : -1;
                    });
            if (moved > 0) ctx.playFillSound(player, key);
            return moved > 0;
        } finally {
            // Reserve the bucket before writing. A provider can accept it and then throw.
            if (borrowed) RTNetworkDeposit.returnUnusedBucket(player, menu, storage, source);
        }
    }

    static boolean drain(ServerPlayer player, AbstractContainerMenu menu, IGrid grid, IEnergySource energy,
            IActionSource source) {
        return !menu.getCarried().isEmpty()
                && withSingleContainer(player, menu, () -> drainOne(player, menu, grid, energy, source));
    }

    private static boolean withSingleContainer(ServerPlayer player, AbstractContainerMenu menu,
            BooleanSupplier transfer) {
        var held = menu.getCarried();
        if (held.getCount() <= 1) return transfer.getAsBoolean();
        // NeoForge 26 divides the requested amount across the whole cursor stack. Isolate one
        // container so a bucket receives a full unit, and any refund returns to the same item.
        menu.setCarried(held.copyWithCount(1));
        boolean changed = true;
        try {
            changed = transfer.getAsBoolean();
            return changed;
        } finally {
            var result = menu.getCarried();
            if (changed) held.shrink(1);
            menu.setCarried(held);
            if (changed && !result.isEmpty()) player.getInventory().placeItemBackInInventory(result);
        }
    }

    private static boolean drainOne(ServerPlayer player, AbstractContainerMenu menu, IGrid grid, IEnergySource energy,
            IActionSource source) {
        var ctx = ContainerItemStrategies.findCarriedContext(null, player, menu);
        if (ctx == null) return false;
        var content = ctx.getExtractableContent();
        if (content == null || content.amount() <= 0) return false;
        var key = content.what();
        var storage = grid.getStorageService().getInventory();
        long moved = RTNetworkDeposit.move(Math.min(content.amount(), key.getAmountPerUnit()),
                energy, storage, key, source, (n, sim) -> ctx.extract(key, n, mode(sim)),
                n -> {
                    var emptied = ContainerItemStrategies.findCarriedContextForKey(key, player, menu);
                    return emptied == null ? 0 : emptied.insert(key, n, Actionable.MODULATE);
                });
        if (moved > 0) ctx.playEmptySound(player, key);
        return moved > 0;
    }

    private static Actionable mode(boolean simulated) {
        return simulated ? Actionable.SIMULATE : Actionable.MODULATE;
    }
}
