package me.myogoo.reverseterminal.client;

import java.lang.ref.WeakReference;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import it.unimi.dsi.fastutil.longs.Long2ObjectLinkedOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongLinkedOpenHashSet;
import me.myogoo.myotus.api.client.FloatingPanels;
import me.myogoo.reverseterminal.network.RTSlotVersions;
import me.myogoo.reverseterminal.network.RTUpdate;
import net.minecraft.client.Minecraft;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;

/** Client thread only. All subscriptions belong to one exact machine menu instance. */
public final class RTClientState {
    private static WeakReference<AbstractContainerMenu> owner = new WeakReference<>(null);
    private static final Long2ObjectLinkedOpenHashMap<RTClientSession> sessions = new Long2ObjectLinkedOpenHashMap<>();
    private static final Map<Integer, RTClientSession.Preferences> preferences = new HashMap<>();
    // Menu ids wrap. An old OPEN must never rebind a retired token to the next menu.
    private static final LongLinkedOpenHashSet retired = new LongLinkedOpenHashSet();
    private static final RTSlotVersions slotVersions = new RTSlotVersions();
    private static long selected;

    private RTClientState() {}

    public static boolean active(int menuId) {
        var player = Minecraft.getInstance().player;
        if (!sessions.isEmpty() && (player == null || owner.get() != player.containerMenu)) closeMenu();
        return !sessions.isEmpty() && player.containerMenu.containerId == menuId;
    }

    static boolean owns(AbstractContainerMenu menu) {
        return active(menu.containerId) && owner.get() == menu;
    }

    static AbstractContainerMenu ownerOf(RTClientSession session) {
        var menu = owner.get();
        return menu != null && owns(menu) && sessions.get(session.token) == session ? menu : null;
    }

    static Collection<RTClientSession> sessions(AbstractContainerMenu menu) {
        return owns(menu) ? sessions.values() : List.of();
    }

    private static void retire(long token) {
        retired.add(token);
        if (retired.size() > 256) retired.removeFirstLong();
    }

    public static void accept(RTUpdate update) {
        var client = Minecraft.getInstance();
        var player = client.player;
        long token = update.session();
        if (token == 0) return;
        boolean current = active(update.menuId());
        if (update.kind() == RTUpdate.Kind.CLOSE) {
            var session = sessions.get(token);
            if (session != null && !current) return;
            retire(token);
            if (session != null) {
                sessions.remove(token);
                if (token == selected) selected = 0;
                if (sessions.isEmpty()) {
                    owner.clear();
                    slotVersions.clear();
                }
                FloatingPanels.remove(client.screen, session.panelId);
            }
            return;
        }
        if (player == null || player.containerMenu == player.inventoryMenu
                || player.containerMenu.containerId != update.menuId()) return;

        if (update.kind() == RTUpdate.Kind.OPEN || update.kind() == RTUpdate.Kind.RESUME) {
            if (update.side() < 0 || retired.contains(token) || sessions.containsKey(token)) return;
            for (var other : sessions.values()) {
                if (other.side == update.side() || other.primary && update.primary()) return;
            }
            // Leave the original part's search and sort state alone when only a card is present.
            boolean primaryPart = update.primary() && update.side() < RTUpdate.FIRST_WIRELESS;
            var settings = preferences.computeIfAbsent(primaryPart ? -1 : update.side(),
                    ignored -> new RTClientSession.Preferences());
            var view = RTOverlay.resumeView(update.previousSession());
            var session = new RTClientSession(update, settings, view);
            owner = new WeakReference<>(player.containerMenu);
            sessions.put(token, session);
            if (selected == 0 && view != null && view.selected()) selected = token;
            if (update.kind() == RTUpdate.Kind.RESUME) RTCraftingCursor.resumed(player.containerMenu);
            RTOverlay.attach(client.screen);
        } else if (current) {
            var session = sessions.get(token);
            if (session == null) return;
            if (update.kind() == RTUpdate.Kind.PLAYER_SLOTS) slotVersions.accept(update.data());
            else session.accept(update);
        }
    }

    static void select(RTClientSession session) {
        if (ownerOf(session) != null) selected = session.token;
    }

    static boolean isSelected(RTClientSession session) {
        return selected == session.token;
    }

    private static RTClientSession depositTarget(AbstractContainerMenu menu) {
        if (!owns(menu)) return null;
        // Never broadcast an inventory click. Prefer the last used expanded grid.
        RTClientSession first = null;
        for (var session : sessions.values()) {
            if (!RTOverlay.expanded(Minecraft.getInstance().screen, session)) continue;
            if (session.token == selected) return session;
            if (first == null) first = session;
        }
        return first;
    }

    static boolean canDepositPlayerSlot(AbstractContainerMenu menu, Slot slot) {
        var target = depositTarget(menu);
        return target != null && target.canDepositPlayerSlots() && slotVersions.get(slot.getContainerSlot()) != 0;
    }

    static boolean hasDepositTarget(AbstractContainerMenu menu) {
        var target = depositTarget(menu);
        return target != null && target.canDepositPlayerSlots();
    }

    static boolean depositPlayerSlot(AbstractContainerMenu menu, Slot slot) {
        var target = depositTarget(menu);
        if (target == null) return false;
        int version = slotVersions.get(slot.getContainerSlot());
        return version != 0 && target.depositPlayerSlot(slot, version);
    }

    static void clear() {
        closeMenu();
        retired.clear();
        preferences.clear();
        RTOverlay.clearViews();
        RTCraftingCursor.clear();
    }

    private static void closeMenu() {
        RTInventoryClicks.clear();
        var previous = List.copyOf(sessions.values());
        sessions.clear();
        slotVersions.clear();
        selected = 0;
        owner.clear();
        for (var session : previous) {
            retire(session.token);
            FloatingPanels.remove(Minecraft.getInstance().screen, session.panelId);
        }
    }
}
