package me.myogoo.reverseterminal.part;

import appeng.api.networking.GridFlags;
import appeng.api.networking.IGridNode;
import appeng.api.networking.ticking.IGridTickable;
import appeng.api.networking.ticking.TickRateModulation;
import appeng.api.networking.ticking.TickingRequest;
import appeng.api.parts.IPartCollisionHelper;
import appeng.api.parts.IPartItem;
import appeng.api.storage.ITerminalHost;
import appeng.api.storage.MEStorage;
import appeng.api.storage.SupplierStorage;
import appeng.api.util.AECableType;
import appeng.menu.ISubMenu;
import appeng.menu.MenuOpener;
import appeng.menu.locator.MenuLocators;
import appeng.parts.automation.UpgradeablePart;
import me.myogoo.reverseterminal.server.RTSessions;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

abstract class ReverseTerminalPartBase extends UpgradeablePart implements IGridTickable, ITerminalHost {
    static final String MINIMIZED_TAG = "minimized";
    private final RTFluxExport export = new RTFluxExport(this);
    private boolean minimized;

    ReverseTerminalPartBase(IPartItem<?> item) {
        super(item);
        getMainNode().setFlags(GridFlags.REQUIRE_CHANNEL).setIdlePowerUsage(0.5);
        if (RTUpgrades.card() != null) getMainNode().addService(IGridTickable.class, this);
    }

    public final int cableColor() {
        return getColor().mediumVariant;
    }

    public final boolean minimized() {
        return minimized;
    }

    public final void setMinimized(boolean value) {
        if (minimized == value) return;
        minimized = value;
        var host = getHost();
        if (host != null) host.markForSave();
    }

    final void loadMinimized(boolean value) {
        minimized = value;
    }

    @Override
    protected int getUpgradeSlots() {
        return RTUpgrades.card() == null ? 0 : 1;
    }

    final boolean openUpgrades(Player player) {
        if (RTUpgrades.card() == null) return false;
        if (player instanceof ServerPlayer) {
            if (!player.level().mayInteract(player, getBlockEntity().getBlockPos())) return false;
            MenuOpener.open(RTUpgrades.MENU.get(), player, MenuLocators.forPart(this));
        }
        return true;
    }

    @Override
    public MEStorage getInventory() {
        return new SupplierStorage(() -> {
            var node = getActionableNode();
            return node != null && node.isActive() ? node.getGrid().getStorageService().getInventory() : null;
        });
    }

    @Override
    public ItemStack getMainMenuIcon() {
        return new ItemStack(getPartItem().asItem());
    }

    @Override
    public void returnToMainMenu(Player player, ISubMenu subMenu) {
        if (player instanceof ServerPlayer serverPlayer && subMenu.getHost() == this) {
            RTSessions.returnToMachine(serverPlayer, subMenu);
        }
    }

    @Override
    public void upgradesChanged() {
        export.clearCache();
    }

    @Override
    public TickingRequest getTickingRequest(IGridNode node) {
        return RTUpgrades.tickRequest();
    }

    @Override
    public TickRateModulation tickingRequest(IGridNode node, int ticksSinceLastCall) {
        Item card = RTUpgrades.card();
        if (node.isActive() && card != null && getUpgrades().isInstalled(card)) export.tick(node.getGrid());
        return TickRateModulation.SAME;
    }

    @Override
    public void getBoxes(IPartCollisionHelper collision) {
        // AE2 rotates these south-facing bounds with the cable bus part.
        collision.addBox(5, 5, 11, 11, 11, 12);
        collision.addBox(3, 3, 12, 13, 13, 13);
        collision.addBox(4, 4, 13, 12, 12, 14);
        collision.addBox(2, 2, 14, 14, 14, 15);
        collision.addBox(3, 3, 15, 13, 13, 16);
    }

    @Override
    public float getCableConnectionLength(AECableType cable) {
        return 5;
    }
}
