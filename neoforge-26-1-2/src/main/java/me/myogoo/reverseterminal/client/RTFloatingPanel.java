package me.myogoo.reverseterminal.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;

/** Loader-specific rendering and native text-input signatures. */
final class RTFloatingPanel extends RTOverlay {
    RTFloatingPanel(AbstractContainerScreen<?> screen) {
        super(screen);
    }

    @Override
    protected void renderBackground(GuiGraphicsExtractor graphics) {
        // The terminal draws AE2's frame around the storage area, beside the toolbar.
    }

    @Override
    protected void renderContent(GuiGraphicsExtractor graphics, int x, int y, float partialTick) {
        draw(new RTOverlayGraphics(graphics), x, y, partialTick);
    }

    @Override
    protected void renderCollapsed(GuiGraphicsExtractor graphics) {
        drawTab(new RTOverlayGraphics(graphics));
    }

    @Override
    boolean shiftDown() {
        return Minecraft.getInstance().hasShiftDown();
    }

    @Override
    boolean controlDown() {
        return Minecraft.getInstance().hasControlDown();
    }

    @Override
    void pressKey(EditBox field, int key, int scan, int modifiers) {
        field.keyPressed(new KeyEvent(key, scan, modifiers));
    }

    @Override
    void typeCharacter(EditBox field, int codePoint, int modifiers) {
        field.charTyped(new CharacterEvent(codePoint));
    }
}
