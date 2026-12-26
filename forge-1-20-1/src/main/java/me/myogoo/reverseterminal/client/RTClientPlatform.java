package me.myogoo.reverseterminal.client;

import java.util.Set;
import java.util.function.BiConsumer;

import cofh.core.client.gui.ContainerScreenCoFH;
import me.myogoo.myotus.api.client.PanelRect;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraftforge.fml.ModList;

final class RTClientPlatform {
    static final boolean USE_PROCESSING_TRACK = true;
    static final int TAB_EDGE = 0xff101012;
    static final int TAB_HIGHLIGHT = 0xffffffff;
    static final int TAB_SHADOW = 0xff545454;
    static final int CHECKBOX_WIDTH = 14;
    static final int CHECKBOX_HEIGHT = 14;
    static final int RIGHT_BEVEL = 3;
    static final int CONTENT_RIGHT_MARGIN = 2;
    static final int MINIMIZE_RIGHT_MARGIN = -2;

    private RTClientPlatform() {}

    static Button button() {
        return button(ignored -> {});
    }

    static Button button(Button.OnPress onPress) {
        return Button.builder(Component.empty(), onPress).build();
    }

    static boolean loaded(String modId) {
        return ModList.get().isLoaded(modId);
    }

    static BiConsumer<Screen, Set<PanelRect>> cofhReader(Screen screen) {
        return CoFH.reader(screen);
    }

    /** Loads only after checking that CoFH Core is present. */
    private static final class CoFH {
        private static BiConsumer<Screen, Set<PanelRect>> reader(Screen screen) {
            return screen instanceof ContainerScreenCoFH<?> ? CoFH::collect : null;
        }

        private static void collect(Screen screen, Set<PanelRect> result) {
            if (screen instanceof ContainerScreenCoFH<?> cofh) {
                for (var area : cofh.getPanelBounds()) RTMachineAreas.add(result, area);
            }
        }
    }
}
