package me.myogoo.reverseterminal.client;

import java.lang.ref.WeakReference;

import appeng.api.config.ViewItems;
import me.myogoo.myotus.api.client.FloatingPanels;
import me.myogoo.reverseterminal.RTAction;
import me.myogoo.reverseterminal.RTEntry;
import me.myogoo.reverseterminal.RTPlayerSlots;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import org.jetbrains.annotations.Nullable;
import org.lwjgl.glfw.GLFW;

final class RTInventoryClicks {
    private static WeakReference<Screen> depositPress = new WeakReference<>(null);
    private static long draggedSlots;
    private static long depositToken;

    private RTInventoryClicks() {}

    // Show the crafting label for an empty craftable entry or in Craftable view.
    static boolean craftOnLeftClick(RTEntry entry, ViewItems view) {
        return entry.craftable() && (view == ViewItems.CRAFTABLE || entry.amount() == 0);
    }

    static boolean requestsCrafting(RTEntry entry, ViewItems view, int button, boolean shift) {
        if (button == GLFW.GLFW_MOUSE_BUTTON_MIDDLE) return entry.craftable();
        return button == GLFW.GLFW_MOUSE_BUTTON_LEFT && !shift && craftOnLeftClick(entry, view);
    }

    /** An item row with an empty cursor. A Bulk Cell may supply items even when it lists none. */
    @Nullable
    static RTAction itemAction(RTEntry entry, ViewItems view, int button, boolean shift, boolean supportsTakeOrCraft) {
        if (requestsCrafting(entry, view, button, shift)) {
            if (button == GLFW.GLFW_MOUSE_BUTTON_LEFT && view == ViewItems.ALL && supportsTakeOrCraft) {
                return RTAction.TAKE_OR_CRAFT;
            }
            return RTAction.OPEN_CRAFT_AMOUNT;
        }
        return switch (button) {
            case GLFW.GLFW_MOUSE_BUTTON_LEFT -> shift ? RTAction.QUICK_TAKE : RTAction.TAKE_STACK;
            case GLFW.GLFW_MOUSE_BUTTON_RIGHT -> shift ? RTAction.TAKE_HALF : RTAction.TAKE_ONE;
            default -> null;
        };
    }

    static boolean press(Screen screen, double x, double y, int button, boolean altOnly) {
        if (button != GLFW.GLFW_MOUSE_BUTTON_LEFT) return false;
        clear();
        if (!altOnly || !(screen instanceof AbstractContainerScreen<?> container)) return false;
        var client = Minecraft.getInstance();
        var player = client.player;
        var menu = container.getMenu();
        if (player == null || client.screen != screen) return false;
        var target = RTClientState.depositTarget(menu);
        if (target == null || !target.canDepositPlayerSlots()) return false;
        if (FloatingPanels.covers(screen, x, y) || container.getChildAt(x, y).isPresent()) return false;
        var hit = slotAt(container, x, y);
        if (hit == null || !RTPlayerSlots.isInventorySlot(menu, player, hit)) return false;
        if (hit.getItem().isEmpty()) {
            if (RTClientState.slotVersion(hit) == 0) return false;
        } else if (RTPlayerSlots.depositSource(menu, player, hit.index) != hit || !depositOnce(target, hit)) {
            return false;
        }
        depositToken = target.token;
        depositPress = new WeakReference<>(screen);
        return true;
    }

    static boolean drag(Screen screen, double x, double y, int button, boolean altOnly) {
        if (button != GLFW.GLFW_MOUSE_BUTTON_LEFT || depositPress.get() != screen) return false;
        if (!(screen instanceof AbstractContainerScreen<?> container)) {
            clear();
            return false;
        }
        var client = Minecraft.getInstance();
        var player = client.player;
        var menu = container.getMenu();
        // Never choose a replacement grid during a gesture. After cancellation, consume
        // the remaining drag and release so the machine cannot inherit half a click.
        var target = RTClientState.pinnedTarget(menu, depositToken);
        if (target == null || player == null || client.screen != screen || !menu.getCarried().isEmpty()) {
            depositToken = 0;
            return true;
        }
        if (altOnly && !FloatingPanels.covers(screen, x, y) && container.getChildAt(x, y).isEmpty()) {
            var hit = slotAt(container, x, y);
            if (hit != null && RTPlayerSlots.depositSource(menu, player, hit.index) == hit) {
                depositOnce(target, hit);
            }
        }
        return true;
    }

    static boolean release(Screen screen, int button) {
        if (button != GLFW.GLFW_MOUSE_BUTTON_LEFT) return false;
        boolean consumed = depositPress.get() == screen;
        clear();
        return consumed;
    }

    static void cancel(long token) {
        if (depositToken == token) depositToken = 0;
    }

    static void clear() {
        depositPress.clear();
        depositToken = 0;
        draggedSlots = 0L;
    }

    static void clear(Screen screen) {
        if (depositPress.get() == screen) clear();
    }

    static long claimSlot(long mask, int containerSlot) {
        if (containerSlot < 0 || containerSlot >= Long.SIZE) return 0L;
        long bit = 1L << containerSlot;
        return (mask & bit) != 0 ? 0L : mask | bit;
    }

    private static boolean depositOnce(RTClientSession target, Slot hit) {
        long next = claimSlot(draggedSlots, hit.getContainerSlot());
        int version = RTClientState.slotVersion(hit);
        if (next == 0L || version == 0 || !target.depositPlayerSlot(hit, version)) return false;
        draggedSlots = next;
        return true;
    }

    private static Slot slotAt(AbstractContainerScreen<?> container, double x, double y) {
        // The cached hover can lag behind a fast mouse move. Leave ambiguous overlaps and
        // the native one-pixel slot gutter to the host screen.
        double localX = x - container.getGuiLeft();
        double localY = y - container.getGuiTop();
        Slot hit = null;
        for (var slot : container.getMenu().slots) {
            double dx = localX - slot.x;
            double dy = localY - slot.y;
            if (dx < -1 || dx >= 17 || dy < -1 || dy >= 17 || !slot.isActive()) continue;
            if (hit != null || dx < 0 || dx >= 16 || dy < 0 || dy >= 16) return null;
            hit = slot;
        }
        return hit;
    }
}
