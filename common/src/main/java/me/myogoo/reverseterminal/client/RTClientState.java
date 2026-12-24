package me.myogoo.reverseterminal.client;

import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import appeng.client.gui.me.common.Repo;
import appeng.menu.me.common.GridInventoryEntry;
import it.unimi.dsi.fastutil.longs.LongLinkedOpenHashSet;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import me.myogoo.reverseterminal.RTAction;
import me.myogoo.reverseterminal.RTEntry;
import me.myogoo.reverseterminal.RTPlayerSlots;
import me.myogoo.reverseterminal.RTStatus;
import me.myogoo.reverseterminal.network.RTRequest;
import me.myogoo.reverseterminal.network.RTUpdate;
import me.myogoo.reverseterminal.network.RTCraftingStatus;
import me.myogoo.reverseterminal.network.RTWire;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;

/** Client thread only. Never bind a delayed update to the next menu with the same numeric id. */
public final class RTClientState {
    private static WeakReference<AbstractContainerMenu> owner = new WeakReference<>(null);
    private static Repo repo;
    private static final Map<Integer, RTEntry> previews = new HashMap<>();
    private static final List<GridInventoryEntry> pending = new ArrayList<>();
    private static final LongOpenHashSet known = new LongOpenHashSet();
    // Container ids wrap. Keep recent retired tokens so an old OPEN cannot rebind a reused id.
    private static final LongLinkedOpenHashSet retired = new LongLinkedOpenHashSet();
    private static long session;
    private static boolean playerSlotDeposit;
    private static long revision;
    private static Component message;
    private static long messageUntil;
    private static RTCraftingStatus crafting = RTCraftingStatus.EMPTY;

    static RTCraftingStatus crafting() {
        return crafting;
    }

    private RTClientState() {}

    public static boolean active(int menuId) {
        var player = Minecraft.getInstance().player;
        if (repo != null && (player == null || owner.get() != player.containerMenu)) closeMenu();
        return repo != null && player.containerMenu.containerId == menuId;
    }

    static boolean owns(AbstractContainerMenu menu) {
        return active(menu.containerId) && owner.get() == menu;
    }

    private static void retire(long token) {
        retired.add(token);
        if (retired.size() > 256) retired.removeFirstLong();
    }

    public static void accept(RTUpdate update) {
        if (update.kind() == RTUpdate.Kind.CLOSE) {
            if (repo != null && session == update.session()) closeMenu();
            else retire(update.session());
            return;
        }
        var player = Minecraft.getInstance().player;
        if (player == null || player.containerMenu == player.inventoryMenu
                || player.containerMenu.containerId != update.menuId()) return;
        if (update.kind() == RTUpdate.Kind.OPEN || update.kind() == RTUpdate.Kind.RESUME) {
            if (retired.contains(update.session()) || (repo != null && session == update.session())) return;
            closeMenu();
            RTOverlay.startSession(update.kind() == RTUpdate.Kind.RESUME);
            session = update.session();
            playerSlotDeposit = update.supportsPlayerSlotDeposit();
            repo = new Repo(() -> 0, RTSortSource.INSTANCE);
            // RT has no dedicated pin row. AE2 would otherwise keep recently crafted
            // stacks in front of search results, even if they do not match the query.
            repo.setRowSize(0);
            owner = new WeakReference<>(player.containerMenu);
            if (update.kind() == RTUpdate.Kind.RESUME) RTCraftingCursor.resumed(player.containerMenu);
            RTOverlay.attach(Minecraft.getInstance().screen);
            return;
        } else if (session != update.session() || !active(update.menuId())) {
            return;
        }
        if (update.kind() == RTUpdate.Kind.MESSAGE) {
            show(update.status());
        } else if (update.kind() == RTUpdate.Kind.CRAFTING_STATUS) {
            crafting = RTCraftingStatus.decode(update.data());
        } else {
            var frame = RTWire.read(player.level().registryAccess(), update.data());
            if (!frame.complete()) show(RTStatus.SKIPPED);
            for (var entry : frame.entries()) {
                // Ignore subsequent serial-only deltas for keys skipped by either codec.
                if (entry.getWhat() != null) known.add(entry.getSerial());
                else if (!known.contains(entry.getSerial())) continue;
                if (!entry.isMeaningful()) known.remove(entry.getSerial());
                pending.add(entry);
            }
            if (frame.last()) {
                // Repo.handleUpdate sorts the view. Do it once per sampling interval.
                repo.handleUpdate(false, pending);
                pending.clear();
                previews.clear();
                revision++;
            }
        }
    }

    private static void show(RTStatus status) {
        message = Component.translatable("gui.reverseterminal.status." + status.name().toLowerCase(Locale.ROOT));
        messageUntil = System.nanoTime() + 4_000_000_000L;
    }

    static void clear() {
        closeMenu();
        retired.clear();
        RTOverlay.startSession(false);
        RTCraftingCursor.clear();
    }

    private static void closeMenu() {
        if (repo != null) retire(session);
        RTOverlay.reset();
        previews.clear();
        pending.clear();
        known.clear();
        repo = null;
        owner.clear();
        message = null;
        crafting = RTCraftingStatus.EMPTY;
        session = 0;
        playerSlotDeposit = false;
        revision++;
    }

    static void refreshView() {
        if (repo != null) {
            repo.updateView();
            previews.clear();
            revision++;
        }
    }

    public static long revision() {
        return revision;
    }

    public static Component status() {
        return System.nanoTime() < messageUntil ? message : null;
    }

    public static void send(RTAction action, int entryId) {
        var menu = owner.get();
        if (menu != null && active(menu.containerId)) {
            RTSortSource.send(new RTRequest(menu.containerId, session, action, entryId));
        }
    }

    static boolean depositPlayerSlot(AbstractContainerMenu menu, Slot slot) {
        if (!playerSlotDeposit || !owns(menu)) return false;
        int selection = RTRequest.playerSlotSelection(slot.index, RTPlayerSlots.stackSignature(slot.getItem()));
        if (selection < 0) return false;
        send(RTAction.PUT_PLAYER_SLOT, selection);
        return true;
    }

    static int filter(String search) {
        if (repo == null) return 0;
        if (!search.equals(repo.getSearchString())) {
            repo.setSearchString(search);
            repo.updateView();
            previews.clear();
        }
        // Ignore synthetic pins for items from other networks.
        return repo.size() - repo.getPinnedEntries().size();
    }

    // Only build item previews as they scroll into view. A change to one stored
    // quantity must not copy the item components of every key on a large network.
    static RTEntry entry(int index) {
        if (repo == null || index < 0 || index >= repo.size()) return null;
        return previews.computeIfAbsent(index, position -> {
            var entry = repo.get(position);
            if (entry == null || entry.getSerial() <= 0 || entry.getWhat() == null) return null;
            return new RTEntry(Math.toIntExact(entry.getSerial()), entry.getWhat(), entry.getStoredAmount(),
                    entry.isCraftable());
        });
    }
}
