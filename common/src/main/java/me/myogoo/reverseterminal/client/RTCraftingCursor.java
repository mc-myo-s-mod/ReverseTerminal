package me.myogoo.reverseterminal.client;

import java.lang.ref.WeakReference;

import org.lwjgl.glfw.GLFW;

import appeng.menu.ISubMenu;
import appeng.menu.me.crafting.CraftAmountMenu;
import appeng.menu.me.crafting.CraftConfirmMenu;
import appeng.menu.me.crafting.CraftingStatusMenu;
import me.myogoo.reverseterminal.part.ReverseTerminalPart;
import me.myogoo.reverseterminal.server.RTCraftingHost;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.world.inventory.AbstractContainerMenu;

/** Preserves the pointer when a server menu replacement briefly grabs the mouse. */
final class RTCraftingCursor {
    private static final long REQUEST_TIMEOUT = 10_000_000_000L;
    private static final long TRANSITION_TIMEOUT = 2_000_000_000L;

    private static WeakReference<Screen> origin = new WeakReference<>(null);
    private static long requestedAt;
    private static Snapshot pending;
    private static MachineReturn returning;

    private RTCraftingCursor() {
    }

    static void begin(Screen source) {
        clear();
        if (source instanceof AbstractContainerScreen<?> && Minecraft.getInstance().screen == source) {
            origin = new WeakReference<>(source);
            requestedAt = System.nanoTime();
        }
    }

    static void closing(Screen screen) {
        var client = Minecraft.getInstance();
        boolean fromCrafting = isOwnedCraftingScreen(screen);
        boolean fromRequest = screen == origin.get() && System.nanoTime() - requestedAt < REQUEST_TIMEOUT;
        clear();
        if (screen == client.screen && (fromCrafting || fromRequest)
                && client.isWindowActive() && !client.mouseHandler.isMouseGrabbed()) {
            var window = client.getWindow();
            int width = window.getScreenWidth();
            int height = window.getScreenHeight();
            double x = client.mouseHandler.xpos();
            double y = client.mouseHandler.ypos();
            if (x >= 0 && x < width && y >= 0 && y < height) {
                pending = new Snapshot(x, y, width, height, System.nanoTime(), fromCrafting);
            }
        }
    }

    static void initialized(Screen screen) {
        var client = Minecraft.getInstance();
        if (screen != client.screen) return;
        var snapshot = pending;
        pending = null;
        returning = null;
        if (snapshot == null || !canRestore(client, snapshot)) return;

        if (isOwnedCraftingScreen(screen)) {
            restore(client, snapshot);
        } else if (snapshot.fromCrafting() && screen instanceof AbstractContainerScreen<?>) {
            // Wait for the RT session to confirm that this is the reopened machine.
            returning = new MachineReturn(new WeakReference<>(screen), snapshot);
        }
    }

    static void resumed(AbstractContainerMenu menu) {
        var resume = returning;
        returning = null;
        var client = Minecraft.getInstance();
        if (resume == null || !(client.screen instanceof AbstractContainerScreen<?> screen)
                || resume.screen().get() != screen || screen.getMenu() != menu
                || !canRestore(client, resume.snapshot())) {
            return;
        }
        // The acknowledgement can arrive after the player has already moved the pointer.
        var x = new double[1];
        var y = new double[1];
        GLFW.glfwGetCursorPos(RTCursorWindow.handle(client.getWindow()), x, y);
        if (atCenter(resume.snapshot(), x[0], y[0])) restore(client, resume.snapshot());
    }

    static void clear() {
        origin.clear();
        pending = null;
        returning = null;
    }

    private static boolean canRestore(Minecraft client, Snapshot snapshot) {
        var window = client.getWindow();
        return System.nanoTime() - snapshot.time() < TRANSITION_TIMEOUT
                && client.isWindowActive() && !client.mouseHandler.isMouseGrabbed()
                && window.getScreenWidth() == snapshot.width() && window.getScreenHeight() == snapshot.height()
                && atCenter(snapshot, client.mouseHandler.xpos(), client.mouseHandler.ypos());
    }

    private static boolean atCenter(Snapshot snapshot, double x, double y) {
        return Math.abs(x - snapshot.width() / 2) < 1 && Math.abs(y - snapshot.height() / 2) < 1;
    }

    private static void restore(Minecraft client, Snapshot snapshot) {
        if (atCenter(snapshot, snapshot.x(), snapshot.y())) return;
        client.mouseHandler.setIgnoreFirstMove();
        GLFW.glfwSetCursorPos(RTCursorWindow.handle(client.getWindow()), snapshot.x(), snapshot.y());
    }

    private static boolean isOwnedCraftingScreen(Screen screen) {
        if (!(screen instanceof AbstractContainerScreen<?> container)) return false;
        var menu = container.getMenu();
        return (menu instanceof CraftAmountMenu || menu instanceof CraftConfirmMenu || menu instanceof CraftingStatusMenu)
                && menu instanceof ISubMenu subMenu
                && (subMenu.getHost() instanceof ReverseTerminalPart || subMenu.getHost() instanceof RTCraftingHost);
    }

    private record Snapshot(double x, double y, int width, int height, long time, boolean fromCrafting) {
    }

    private record MachineReturn(WeakReference<Screen> screen, Snapshot snapshot) {
    }
}
