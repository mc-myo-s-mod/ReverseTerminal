package me.myogoo.reverseterminal.client;

import java.lang.ref.WeakReference;

import me.myogoo.reverseterminal.RTPlayerSlots;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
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
        var slot = container.getSlotUnderMouse();
        if (slot == null || RTPlayerSlots.depositSource(menu, player, slot.index) != slot) return false;
        // The hovered slot comes from the previous frame. Verify the actual click position.
        double slotX = x - container.getGuiLeft() - slot.x;
        double slotY = y - container.getGuiTop() - slot.y;
        if (slotX < 0 || slotX >= 16 || slotY < 0 || slotY >= 16
                || !RTClientState.depositPlayerSlot(menu, slot)) return false;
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
