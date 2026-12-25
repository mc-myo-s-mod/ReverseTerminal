package me.myogoo.reverseterminal.client;

import java.util.Set;
import java.util.function.BiConsumer;

import appeng.client.gui.widgets.AE2Button;
import me.myogoo.myotus.api.client.PanelRect;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.neoforged.fml.ModList;

final class RTClientPlatform {
    static final boolean USE_PROCESSING_TRACK = false;
    // AECheckbox.SIZE is for radio buttons. The switch sprite is wider.
    static final int TAB_EDGE = 0xff343447;
    static final int TAB_HIGHLIGHT = 0xffedf0f4;
    static final int TAB_SHADOW = 0xff63677e;
    static final int CHECKBOX_WIDTH = 22;
    static final int CHECKBOX_HEIGHT = 12;
    static final int RIGHT_BEVEL = 2;
    static final int CONTENT_RIGHT_MARGIN = 0;
    static final int MINIMIZE_RIGHT_MARGIN = 0;

    private RTClientPlatform() {}

    static Button button() {
        return button(ignored -> {});
    }

    static Button button(Button.OnPress onPress) {
        return new AE2Button(Component.empty(), onPress);
    }

    static boolean loaded(String modId) {
        return ModList.get().isLoaded(modId);
    }

    static BiConsumer<Screen, Set<PanelRect>> cofhReader(Screen screen) {
        // CoFH Core's supported build targets Forge 1.20.1.
        return null;
    }
}
