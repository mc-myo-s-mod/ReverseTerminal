package me.myogoo.reverseterminal.client;

import java.lang.ref.WeakReference;

import me.myogoo.myotus.api.client.FloatingPanels;
import me.myogoo.reverseterminal.RTPlayerSlots;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.world.inventory.Slot;
import org.lwjgl.glfw.GLFW;

final class RTInventoryClicks {
    private static WeakReference<Screen> depositPress = new WeakReference<>(null);

    private RTInventoryClicks() {}

    static boolean press(Screen screen, double x, double y, int button, boolean altOnly) {
        if (button != GLFW.GLFW_MOUSE_BUTTON_LEFT) return false;
        depositPress.clear();
        if (!altOnly || !(screen instanceof AbstractContainerScreen<?> container)) return false;
        var client = Minecraft.getInstance();
        var player = client.player;
        var menu = container.getMenu();
        if (player == null || client.screen != screen || !RTClientState.owns(menu)) return false;
        if (FloatingPanels.covers(screen, x, y) || container.getChildAt(x, y).isPresent()) return false;
        // The cached hover can lag behind a fast mouse move. Leave ambiguous overlaps and
        // the native one-pixel slot gutter to the host screen.
        double localX = x - container.getGuiLeft();
        double localY = y - container.getGuiTop();
        Slot hit = null;
        for (var slot : menu.slots) {
            double dx = localX - slot.x;
            double dy = localY - slot.y;
            if (dx < -1 || dx >= 17 || dy < -1 || dy >= 17 || !slot.isActive()) continue;
            if (hit != null || dx < 0 || dx >= 16 || dy < 0 || dy >= 16) return false;
            hit = slot;
        }
        if (hit == null || RTPlayerSlots.depositSource(menu, player, hit.index) != hit
                || !RTClientState.depositPlayerSlot(menu, hit)) return false;
        depositPress = new WeakReference<>(screen);
        return true;
    }

    static boolean release(Screen screen, int button) {
        if (button != GLFW.GLFW_MOUSE_BUTTON_LEFT) return false;
        boolean consumed = depositPress.get() == screen;
        depositPress.clear();
        return consumed;
    }
}
