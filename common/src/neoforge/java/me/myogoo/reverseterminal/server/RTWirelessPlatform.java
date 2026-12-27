package me.myogoo.reverseterminal.server;

import java.util.function.BiConsumer;
import java.util.function.Consumer;

import appeng.api.config.Actionable;
import appeng.api.config.PowerMultiplier;
import appeng.api.networking.IGrid;
import appeng.api.networking.IGridNode;
import appeng.api.networking.energy.IEnergySource;
import appeng.api.networking.security.IActionHost;
import appeng.api.stacks.AEKey;
import appeng.api.upgrades.Upgrades;
import appeng.core.definitions.AEItems;
import appeng.helpers.WirelessTerminalMenuHost;
import appeng.items.tools.powered.WirelessTerminalItem;
import appeng.menu.ISubMenu;
import appeng.menu.MenuOpener;
import appeng.menu.locator.ItemMenuHostLocator;
import appeng.menu.locator.MenuLocators;
import appeng.menu.me.crafting.CraftAmountMenu;
import appeng.menu.me.crafting.CraftingStatusMenu;
import de.mari_023.ae2wtlib.api.AE2wtlibAPI;
import de.mari_023.ae2wtlib.api.registration.UpgradeHelper;
import de.mari_023.ae2wtlib.api.terminal.ItemWT;
import de.mari_023.ae2wtlib.api.terminal.WTMenuHost;
import me.myogoo.reverseterminal.part.RTParts;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.phys.BlockHitResult;

/** Loaded only when the supported NeoForge AE2WTLib is present. */
final class RTWirelessPlatform extends RTWireless {
    private static final String MINIMIZED = "reverseterminal:minimized";

    private final CraftingLocator locator;
    private final WirelessTerminalItem terminal;
    private WirelessTerminalMenuHost<?> host;
    private boolean ready;

    private RTWirelessPlatform(ServerPlayer player, ItemStack stack, WirelessTerminalItem terminal,
            ItemMenuHostLocator locator) {
        super(player, stack);
        this.terminal = terminal;
        this.locator = new CraftingLocator(locator, this);
    }

    static void register(Item card) {
        UpgradeHelper.addUpgradeToAllTerminals(card, 1);
        Upgrades.add(card, AEItems.WIRELESS_TERMINAL, 1);
        if (!(AEItems.WIRELESS_CRAFTING_TERMINAL.asItem() instanceof ItemWT)) {
            Upgrades.add(card, AEItems.WIRELESS_CRAFTING_TERMINAL, 1);
        }
        MenuLocators.register(CraftingLocator.class, CraftingLocator::write, CraftingLocator::read);
    }

    static void find(ServerPlayer player, Consumer<RTWireless> sink) {
        RTWirelessCurios.find(player, locator -> addCandidate(player, locator, sink));
        var inventory = player.getInventory();
        for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
            if (hasCard(inventory.getItem(slot))) {
                addCandidate(player, MenuLocators.forInventorySlot(slot), sink);
            }
        }
    }

    private static void addCandidate(ServerPlayer player, ItemMenuHostLocator locator, Consumer<RTWireless> sink) {
        var stack = locator.locateItem(player);
        if (hasCard(stack)) {
            sink.accept(new RTWirelessPlatform(player, stack, (WirelessTerminalItem) stack.getItem(), locator));
        }
    }

    private static boolean hasCard(ItemStack stack) {
        return !stack.isEmpty() && stack.getItem() instanceof WirelessTerminalItem item
                && item.getUpgrades(stack).isInstalled(RTParts.REVERSE_TERMINAL_CARD.get());
    }

    @Override
    boolean present() {
        return player.isAlive() && !player.isSpectator() && !player.hasDisconnected()
                && locator.terminal.locateItem(player) == stack && hasCard(stack);
    }

    private WirelessTerminalMenuHost<?> host() {
        if (host == null) {
            host = createHost(terminal, player, locator, CraftingLocator::returnToMachine);
        }
        return host;
    }

    @Override
    IActionHost actionHost() {
        return host();
    }

    @Override
    IEnergySource energy() {
        return host();
    }

    @Override
    IGrid onlineGrid() {
        if (!present()) return null;
        return refreshGrid(host());
    }

    private static IGrid refreshGrid(WirelessTerminalMenuHost<?> host) {
        // updateLinkStatus and consumeIdlePower can recharge a Quantum Bridge terminal. Query
        // the access point only here so that suppressed candidates cannot consume network energy.
        if (host instanceof OverlayHost wtHost) wtHost.updateConnectedAccessPoint();
        else if (host instanceof NativeHost nativeHost) nativeHost.updateConnectedAccessPoint();
        var node = host.getActionableNode();
        return node != null && node.isActive() ? node.getGrid() : null;
    }

    private static boolean hasBufferedOrStoredPower(WirelessTerminalMenuHost<?> host) {
        if (host instanceof OverlayHost wtHost) return wtHost.canRunWithoutRecharging();
        return host.consumeIdlePower(Actionable.SIMULATE);
    }

    @Override
    boolean availableWhileHidden(IGrid grid) {
        var wireless = host();
        return hasBufferedOrStoredPower(wireless)
                || wireless instanceof OverlayHost wtHost && wtHost.canRechargeFrom(grid);
    }

    @Override
    boolean tickPower(IGrid grid) {
        ready = false;
        if (!present()) return false;
        var host = host();
        host.tick();
        var node = host.getActionableNode();
        ready = node != null && node.isActive() && node.getGrid() == grid
                && host.getLinkStatus().connected() && hasBufferedOrStoredPower(host);
        return ready;
    }

    @Override
    boolean canAct() {
        return ready;
    }

    @Override
    boolean minimized() {
        return stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag().contains(MINIMIZED);
    }

    @Override
    void setMinimized(boolean value) {
        if (!present() || minimized() == value) return;
        var tag = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
        if (value) tag.putBoolean(MINIMIZED, true);
        else tag.remove(MINIMIZED);
        stack.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
    }

    @Override
    void openCrafting(AEKey key) {
        var grid = onlineGrid();
        if (grid == null || !availableWhileHidden(grid)) return;
        // Reuse the same actual host across AE2 submenus to retain its idle-power buffer.
        locator.grid = grid;
        if (key == null) MenuOpener.open(CraftingStatusMenu.TYPE, player, locator);
        else CraftAmountMenu.open(player, locator, key, key.getAmountPerUnit());
    }

    @Override
    boolean ownsCraftHost(Object host) {
        return locator.grid != null && host != null && host == this.host;
    }

    @Override
    boolean validCraftHost(Object host, IGrid grid) {
        return ownsCraftHost(host) && locator.grid == grid && onlineGrid() == grid && availableWhileHidden(grid);
    }

    private static WirelessTerminalMenuHost<?> createHost(WirelessTerminalItem terminal, Player player,
            ItemMenuHostLocator locator, BiConsumer<Player, ISubMenu> returnToMenu) {
        if (terminal instanceof ItemWT item) return new OverlayHost(item, player, locator, returnToMenu);
        return new NativeHost(terminal, player, locator, returnToMenu);
    }

    private static final class NativeHost extends WirelessTerminalMenuHost<WirelessTerminalItem>
            implements RTCraftingHost {
        private NativeHost(WirelessTerminalItem terminal, Player player, ItemMenuHostLocator locator,
                BiConsumer<Player, ISubMenu> returnToMenu) {
            super(terminal, player, locator, returnToMenu);
        }

        @Override
        protected void updateConnectedAccessPoint() {
            super.updateConnectedAccessPoint();
        }
    }

    private static final class OverlayHost extends WTMenuHost implements RTCraftingHost {
        private boolean initialized;
        private boolean probingPower;

        private OverlayHost(ItemWT terminal, Player player, ItemMenuHostLocator locator,
                BiConsumer<Player, ISubMenu> returnToMenu) {
            super(terminal, player, locator, returnToMenu);
            initialized = true;
        }

        @Override
        public void updateConnectedAccessPoint() {
            if (initialized) super.updateConnectedAccessPoint();
        }

        @Override
        public void updateLinkStatus() {
            // AE2 invokes this from its constructor. Let the selected route's first tick
            // refresh the power status after AE2WTLib has initialized its quantum link.
            if (initialized) super.updateLinkStatus();
        }

        boolean canRunWithoutRecharging() {
            // WTLib can recharge on SIMULATE. Suppress only its internal recharge lookup
            // during this synchronous probe while retaining AE2's own idle-power buffer.
            probingPower = true;
            try {
                return super.consumeIdlePower(Actionable.SIMULATE);
            } finally {
                probingPower = false;
            }
        }

        @Override
        public IGridNode getActionableNode() {
            return probingPower ? null : super.getActionableNode();
        }

        boolean canRechargeFrom(IGrid grid) {
            if (!AE2wtlibAPI.hasQuantumBridgeCard(this::getUpgrades)) return false;
            var frequency = getQEFrequency();
            if (!frequency.valid()) return false;
            var bridge = findQuantumBridge(getPlayer().level(), frequency.result());
            if (bridge.invalid() || bridge.host() == null) return false;
            var node = bridge.host().getActionableNode();
            if (node == null || node.getGrid() != grid) return false;
            var energy = grid.getEnergyService();
            double surplus = energy.getStoredPower() - energy.getMaxStoredPower() / 2;
            return energy.isNetworkPowered() && surplus > 0
                    && energy.extractAEPower(surplus, Actionable.SIMULATE, PowerMultiplier.ONE) > 0;
        }
    }

    private static final class CraftingLocator implements ItemMenuHostLocator {
        private final ItemMenuHostLocator terminal;
        private final RTWirelessPlatform owner;
        private IGrid grid;

        private CraftingLocator(ItemMenuHostLocator terminal, RTWirelessPlatform owner) {
            this.terminal = terminal;
            this.owner = owner;
        }

        private void write(FriendlyByteBuf buffer) {
            MenuLocators.writeToPacket(buffer, terminal);
        }

        private static CraftingLocator read(FriendlyByteBuf buffer) {
            if (!(MenuLocators.readFromPacket(buffer) instanceof ItemMenuHostLocator terminal)) {
                throw new IllegalArgumentException("Expected a wireless terminal inventory locator");
            }
            return new CraftingLocator(terminal, null);
        }

        @Override
        public BlockHitResult hitResult() {
            return terminal.hitResult();
        }

        @Override
        public Integer getPlayerInventorySlot() {
            return terminal.getPlayerInventorySlot();
        }

        @Override
        public ItemStack locateItem(Player player) {
            if (player instanceof ServerPlayer) {
                return owner != null && owner.player == player && owner.present() ? owner.stack : ItemStack.EMPTY;
            }
            return terminal.locateItem(player);
        }

        @Override
        public <T> T locate(Player player, Class<T> hostInterface) {
            if (player instanceof ServerPlayer) {
                if (owner == null || owner.player != player || grid == null || owner.onlineGrid() != grid
                        || !owner.availableWhileHidden(grid)) return null;
                var host = owner.host();
                return hostInterface.isInstance(host) ? hostInterface.cast(host) : null;
            }
            var stack = locateItem(player);
            if (stack.isEmpty() || !(stack.getItem() instanceof WirelessTerminalItem item)) return null;
            var host = createHost(item, player, this, CraftingLocator::returnToMachine);
            if (host instanceof OverlayHost wtHost) {
                wtHost.updateConnectedAccessPoint();
                wtHost.updateLinkStatus();
            }
            return hostInterface.isInstance(host) ? hostInterface.cast(host) : null;
        }

        private static void returnToMachine(Player player, ISubMenu menu) {
            if (player instanceof ServerPlayer serverPlayer) RTSessions.returnToMachine(serverPlayer, menu);
        }
    }
}
