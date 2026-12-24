package me.myogoo.reverseterminal.client;

import me.myogoo.myotus.api.client.PanelRect;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;

/** Loader-specific rendering and native text-input signatures. */
final class RTFloatingPanel extends RTOverlay {
    RTFloatingPanel(AbstractContainerScreen<?> screen, RTClientSession session) {
        super(screen, session);
    }

    static PanelRect hostArea(AbstractContainerScreen<?> screen) {
        return new PanelRect(screen.getGuiLeft(), screen.getGuiTop(), screen.getXSize(), screen.getYSize());
    }

    @Override
    protected void renderBackground(GuiGraphics graphics) {
        // The terminal draws AE2's frame around the storage area, beside the toolbar.
    }

    @Override
    protected void renderContent(GuiGraphics graphics, int x, int y, float partialTick) {
        draw(new RTOverlayGraphics(graphics), x, y, partialTick);
    }

    @Override
    protected void renderCollapsed(GuiGraphics graphics) {
        drawTab(new RTOverlayGraphics(graphics));
    }

    @Override
    boolean shiftDown() {
        return Screen.hasShiftDown();
    }

    @Override
    boolean controlDown() {
        return Screen.hasControlDown();
    }

    @Override
    void pressKey(EditBox field, int key, int scan, int modifiers) {
        field.keyPressed(key, scan, modifiers);
    }

    @Override
    void typeCharacter(EditBox field, int codePoint, int modifiers) {
        for (char c : Character.toChars(codePoint)) field.charTyped(c, modifiers);
    }
}
