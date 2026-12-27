package me.myogoo.reverseterminal.server;

import java.util.function.Consumer;

import appeng.api.networking.IGrid;
import appeng.api.networking.IGridNode;
import appeng.api.networking.energy.IEnergySource;
import appeng.api.networking.security.IActionHost;
import appeng.api.stacks.AEKey;
import appeng.api.upgrades.Upgrades;
import appeng.core.definitions.AEItems;
import appeng.items.tools.powered.WirelessTerminalItem;
import appeng.menu.MenuOpener;
import appeng.menu.locator.MenuLocator;
import appeng.menu.locator.MenuLocators;
import appeng.menu.me.crafting.CraftAmountMenu;
import appeng.menu.me.crafting.CraftingStatusMenu;
import de.mari_023.ae2wtlib.AE2wtlib;
import de.mari_023.ae2wtlib.UpgradeHelper;
import de.mari_023.ae2wtlib.terminal.ItemWT;
import de.mari_023.ae2wtlib.terminal.WTMenuHost;
import me.myogoo.reverseterminal.part.RTParts;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.fml.ModList;
import top.theillusivec4.curios.api.CuriosApi;
import top.theillusivec4.curios.api.SlotResult;

/** Forge AE2WTLib uses the equipped Curios slot identifier and numeric index. */
final class RTWirelessPlatform extends RTWireless {
    private static final String MINIMIZED = "reverseterminal:minimized";
    private final SlotLocation location;
    private final WirelessTerminalItem terminal;
    private Connection connection;
    private Connection crafting;
    private IGrid link;
    private long quantumFrequency;

    private RTWirelessPlatform(ServerPlayer player, ItemStack stack, SlotLocation location) {
        super(player, stack);
        this.location = location;
        terminal = (WirelessTerminalItem) stack.getItem();
    }

    static void register(Item card) {
        UpgradeHelper.addUpgradeToAllTerminals(card, 1);
        Upgrades.add(card, AEItems.WIRELESS_TERMINAL, 1);
        MenuLocators.register(CraftingLocator.class, CraftingLocator::write, CraftingLocator::read);
    }

    static void find(ServerPlayer player, Consumer<RTWireless> sink) {
        if (ModList.get().isLoaded("curios")) Curios.find(player, sink);
        var inventory = player.getInventory();
        for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
            var stack = inventory.getItem(slot);
            if (hasCard(stack)) {
                sink.accept(new RTWirelessPlatform(player, stack, new SlotLocation("", slot)));
            }
        }
    }

    private static boolean hasCard(ItemStack stack) {
        return !stack.isEmpty() && stack.getItem() instanceof WirelessTerminalItem item
                && item.getUpgrades(stack).isInstalled(RTParts.REVERSE_TERMINAL_CARD.get());
    }

    @Override
    boolean present() {
        return location.resolve(player) == stack && hasCard(stack);
    }

    @Override
    IActionHost actionHost() {
        return connection;
    }

    @Override
    IEnergySource energy() {
        return connection;
    }

    @Override
    IGrid onlineGrid() {
        var node = onlineNode();
        return node == null ? null : node.getGrid();
    }

    private IGridNode onlineNode() {
        if (!present() || !terminal.hasPower(player, 0.5, stack)) return null;
        var grid = terminal.getLinkedGrid(stack, player.level(), null);
        if (grid == null || !grid.getEnergyService().isNetworkPowered()) return null;
        var upgrades = terminal.getUpgrades(stack);
        long frequency = upgrades.isInstalled(AE2wtlib.QUANTUM_BRIDGE_CARD)
                ? ItemWT.getQEFrequency(stack, null) : 0;
        // WTMenuHost captures its linked grid and upgrades. Refresh the host when these inputs change.
        if (connection == null || link != grid || quantumFrequency != frequency) {
            connection = new Connection(player, stack, location, this);
            link = grid;
            quantumFrequency = frequency;
        }
        var node = connection.nativeNode();
        return node != null && node.isActive() && node.getGrid() == grid ? node : null;
    }

    @Override
    boolean tickPower(IGrid grid) {
        return connection != null && link == grid && connection.onBroadcastChanges(player.containerMenu) && present();
    }

    @Override
    boolean minimized() {
        var tag = stack.getTag();
        return tag != null && tag.getBoolean(MINIMIZED);
    }

    @Override
    void setMinimized(boolean minimized) {
        stack.getOrCreateTag().putBoolean(MINIMIZED, minimized);
        player.getInventory().setChanged();
    }

    @Override
    void openCrafting(AEKey key) {
        crafting = connection;
        var locator = new CraftingLocator(location, locatorId);
        if (key == null) {
            MenuOpener.open(CraftingStatusMenu.TYPE, player, locator);
        } else {
            CraftAmountMenu.open(player, locator, key, key.getAmountPerUnit());
        }
    }

    @Override
    boolean ownsCraftHost(Object host) {
        return host == crafting && crafting != null;
    }

    private record SlotLocation(String curio, int index) {
        ItemStack resolve(Player player) {
            if (index < 0) return ItemStack.EMPTY;
            if (!curio.isEmpty()) {
                return ModList.get().isLoaded("curios") ? Curios.resolve(player, curio, index) : ItemStack.EMPTY;
            }
            var inventory = player.getInventory();
            return index < inventory.getContainerSize() ? inventory.getItem(index) : ItemStack.EMPTY;
        }

        Integer inventorySlot() {
            return curio.isEmpty() ? index : null;
        }
    }

    private static final class Curios {
        private static void find(ServerPlayer player, Consumer<RTWireless> sink) {
            CuriosApi.getCuriosInventory(player).ifPresent(inventory -> {
                for (var result : inventory.findCurios(RTWirelessPlatform::hasCard)) {
                    var slot = result.slotContext();
                    var location = new SlotLocation(slot.identifier(), slot.index());
                    sink.accept(new RTWirelessPlatform(player, result.stack(), location));
                }
            });
        }

        private static ItemStack resolve(Player player, String identifier, int index) {
            return CuriosApi.getCuriosInventory(player).resolve()
                    .flatMap(inventory -> inventory.findCurio(identifier, index))
                    .map(SlotResult::stack).orElse(ItemStack.EMPTY);
        }
    }

    private static final class Connection extends WTMenuHost implements RTCraftingHost {
        private final SlotLocation location;
        private final RTWirelessPlatform owner;

        Connection(Player player, ItemStack stack, SlotLocation location, RTWirelessPlatform owner) {
            super(player, location.inventorySlot(), stack, (p, menu) -> {
                if (p instanceof ServerPlayer serverPlayer) RTSessions.returnToMachine(serverPlayer, menu);
            });
            this.location = location;
            this.owner = owner;
            readFromNbt();
        }

        @Override
        protected boolean ensureItemStillInSlot() {
            // AE2's normal fallback can restore an old stack over a same-item replacement.
            return location.resolve(getPlayer()) == getItemStack() && hasCard(getItemStack());
        }

        private IGridNode nativeNode() {
            return super.getActionableNode();
        }

        @Override
        public IGridNode getActionableNode() {
            if (owner == null) return nativeNode();
            var node = owner.onlineNode();
            return owner.connection == this ? node : null;
        }

        @Override
        public boolean onBroadcastChanges(AbstractContainerMenu menu) {
            return ensureItemStillInSlot() && (owner == null
                    || owner.onlineGrid() != null && owner.connection == this)
                    && super.onBroadcastChanges(menu);
        }
    }

    private record CraftingLocator(SlotLocation location, long id) implements MenuLocator {
        @Override
        public <T> T locate(Player player, Class<T> type) {
            Connection connection = null;
            if (player instanceof ServerPlayer serverPlayer) {
                if (activeCrafting(serverPlayer, id) instanceof RTWirelessPlatform route
                        && route.location.equals(location) && route.onlineGrid() != null
                        && route.connection == route.crafting) {
                    connection = route.crafting;
                }
            } else {
                var stack = location.resolve(player);
                if (!stack.isEmpty() && stack.getItem() instanceof WirelessTerminalItem) {
                    connection = new Connection(player, stack, location, null);
                }
            }
            return type.isInstance(connection) ? type.cast(connection) : null;
        }

        void write(FriendlyByteBuf buf) {
            buf.writeUtf(location.curio());
            buf.writeVarInt(location.index());
            buf.writeLong(id);
        }

        static CraftingLocator read(FriendlyByteBuf buf) {
            return new CraftingLocator(new SlotLocation(buf.readUtf(), buf.readVarInt()), buf.readLong());
        }
    }
}
