package me.myogoo.reverseterminal.client;

import java.lang.ref.WeakReference;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import org.lwjgl.glfw.GLFW;

/** The 1.20/1.21 screen event omits the modifier bits available on the enclosing GLFW press. */
final class RTClickModifiers {
    private static WeakReference<Screen> altPress = new WeakReference<>(null);

    private RTClickModifiers() {}

    static void capture(int button, int action, int modifiers) {
        int control = Minecraft.ON_OSX ? GLFW.GLFW_MOD_SUPER : GLFW.GLFW_MOD_CONTROL;
        int keys = modifiers & (GLFW.GLFW_MOD_ALT | GLFW.GLFW_MOD_SHIFT | control);
        clear();
        if (button == GLFW.GLFW_MOUSE_BUTTON_LEFT && action == GLFW.GLFW_PRESS && keys == GLFW.GLFW_MOD_ALT) {
            altPress = new WeakReference<>(Minecraft.getInstance().screen);
        }
    }

    static boolean consume(Screen screen) {
        boolean match = altPress.get() == screen;
        clear();
        return match;
    }

    static void clear() {
        altPress.clear();
    }
}
