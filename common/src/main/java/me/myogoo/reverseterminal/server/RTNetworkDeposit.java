package me.myogoo.reverseterminal.server;

import java.util.function.LongUnaryOperator;

import appeng.api.config.Actionable;
import appeng.api.networking.energy.IEnergySource;
import appeng.api.networking.security.IActionSource;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.AEKey;
import appeng.api.storage.MEStorage;
import appeng.api.storage.StorageHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** Track the actual write to ME storage without enumerating network contents. */
final class RTNetworkDeposit implements MEStorage {
    private final MEStorage storage;
    private final RTTransfer.Receipt receipt = new RTTransfer.Receipt();

    private RTNetworkDeposit(MEStorage storage) {
        this.storage = storage;
    }

    static long move(long limit, IEnergySource energy, MEStorage storage, AEKey key, IActionSource source,
            RTTransfer.Operation reserve, LongUnaryOperator refund) {
        var destination = new RTNetworkDeposit(storage);
        return RTTransfer.move(limit, reserve, destination.powered(energy, key, source), refund, destination.receipt);
    }

    private RTTransfer.Operation powered(IEnergySource energy, AEKey key, IActionSource source) {
        return (n, simulate) -> StorageHelper.poweredInsert(energy, this, key, n, source,
                simulate ? Actionable.SIMULATE : Actionable.MODULATE);
    }

    static long storeCursor(ServerPlayer player, AbstractContainerMenu menu, int limit, IEnergySource energy,
            MEStorage storage, IActionSource source) {
        var key = AEItemKey.of(menu.getCarried());
        if (key == null) return 0;
        var destination = new RTNetworkDeposit(storage);
        return destination.moveCursor(player, menu, limit, key, destination.powered(energy, key, source));
    }

    static void returnUnusedBucket(ServerPlayer player, AbstractContainerMenu menu, MEStorage storage,
            IActionSource source) {
        var key = AEItemKey.of(Items.BUCKET);
        if (menu.getCarried().getCount() != 1 || !key.equals(AEItemKey.of(menu.getCarried()))) return;
        // This undoes the original loan. Never charge power again for returning an unused bucket.
        var destination = new RTNetworkDeposit(storage);
        destination.moveCursor(player, menu, 1, key, (n, simulate) -> destination.insert(key, n,
                simulate ? Actionable.SIMULATE : Actionable.MODULATE, source));
    }

    private long moveCursor(ServerPlayer player, AbstractContainerMenu menu, int limit, AEItemKey key,
            RTTransfer.Operation insert) {
        var held = menu.getCarried().copy();
        return RTTransfer.move(Math.min(limit, held.getCount()), (amount, simulate) -> {
            if (!simulate) {
                if (player.containerMenu != menu || !ItemStack.matches(held, menu.getCarried())) return 0;
                menu.setCarried(held.copyWithCount(held.getCount() - (int) amount));
            }
            return amount;
        }, insert, amount -> {
            var cursor = menu.getCarried();
            int total = cursor.getCount() + (int) amount;
            if (player.containerMenu == menu && (cursor.isEmpty() || key.equals(AEItemKey.of(cursor)))
                    && total <= held.getMaxStackSize()) {
                menu.setCarried(held.copyWithCount(total));
            } else {
                player.getInventory().placeItemBackInInventory(held.copyWithCount((int) amount));
            }
            return amount;
        }, receipt);
    }

    @Override
    public long insert(AEKey key, long amount, Actionable mode, IActionSource source) {
        if (mode == Actionable.SIMULATE) return storage.insert(key, amount, mode, source);
        try {
            return receipt.forward(amount, n -> storage.insert(key, n, mode, source));
        } catch (RuntimeException error) {
            // A write-only or voiding provider can report zero visible contents even after
            // a successful write. Retrying it or guessing from a network count can duplicate.
            throw new IllegalStateException("Unconfirmed ME insertion of up to " + amount + " units of " + key
                    + " for " + source.player().map(p -> p.getUUID().toString()).orElse("unknown player")
                    + ". Check the destination before restoring any of these units.", error);
        }
    }

    @Override
    public Component getDescription() {
        return storage.getDescription();
    }
}
