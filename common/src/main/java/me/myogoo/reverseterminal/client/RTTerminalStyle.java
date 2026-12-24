package me.myogoo.reverseterminal.client;

import appeng.client.Point;
import appeng.client.gui.style.Blitter;
import appeng.client.gui.style.PaletteColor;
import appeng.client.gui.style.ScreenStyle;
import appeng.client.gui.style.StyleManager;
import appeng.client.gui.widgets.AECheckbox;
import appeng.client.gui.widgets.AETextField;
import me.myogoo.myotus.api.client.PanelRect;
import me.myogoo.reverseterminal.client.RTPanelLayout.Placement;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.network.chat.Component;

/** Draw AE2's own controls without registering widgets or slots on the machine's screen. */
final class RTTerminalStyle {
    private final ScreenStyle style = StyleManager.loadStyleDoc("/screens/common/palette.json");
    private final Blitter terminal = Blitter.texture("guis/terminal.png");
    private final Blitter processing = RTClientPlatform.USE_PROCESSING_TRACK ? Blitter.texture("guis/pattern_modes.png") : null;
    private final Button button = RTClientPlatform.button();
    final int text = style.getColor(PaletteColor.DEFAULT_TEXT_COLOR).toARGB();
    final int mutedText = style.getColor(PaletteColor.MUTED_TEXT_COLOR).toARGB();
    final int selection = style.getColor(PaletteColor.SELECTION_COLOR).toARGB();

    AECheckbox checkbox() {
        // Draw the caption separately so AE2 cannot wrap a long translation over the next row.
        return new AECheckbox(0, 0, 64, 14, style, Component.empty());
    }

    AETextField field(Component label) {
        var input = new AETextField(style, Minecraft.getInstance().font, 0, 0, 64, RTPanelLayout.SEARCH_HEIGHT);
        input.setMessage(label);
        input.setBordered(false);
        return input;
    }

    // AETextField's native background is 128 x 12, including its internal caret padding.
    static void place(AETextField input, int x, int y, int width) {
        int fieldWidth = Math.min(128, width);
        input.move(new Point(x + (width - fieldWidth) / 2, y));
        input.resize(fieldWidth, RTPanelLayout.SEARCH_HEIGHT);
    }

    void minimize(RTOverlayGraphics graphics, PanelRect b, int x, int y) {
        boolean pixelIcon = !RTOverlayGraphics.SHOW_MOVE_DOTS;
        button.setX(b.x());
        button.setY(b.y());
        button.setWidth(b.width());
        button.setHeight(b.height());
        button.setMessage(pixelIcon ? Component.empty() : Component.literal("−"));
        graphics.drawButton(button, x, y);
        if (pixelIcon) {
            // Keep the minus centred even with custom fonts and GUI scales.
            int left = b.x() + (b.width() - 6) / 2;
            int top = b.y() + (b.height() - 2) / 2;
            graphics.fill(new PanelRect(left + 1, top + 1, 6, 2), text);
            graphics.fill(new PanelRect(left, top, 6, 2), 0xffffffff);
        }
    }

    void grid(RTOverlayGraphics graphics, Placement panel) {
        // The AE2 terminal has nine columns and separate top, repeating and bottom
        // strips. Preserve the framed rightmost column when the panel is narrower.
        int prefix = (panel.columns() - 1) * RTPanelLayout.CELL;
        for (int row = 0; row < panel.rows(); row++) {
            PanelRect first = panel.cell(row * panel.columns());
            int v = panel.rows() == 1 ? 143 : row == 0 ? 17 : row == panel.rows() - 1 ? 53 : 35;
            graphics.blit(terminal.src(7, v, prefix, 18).dest(first.x(), first.y()));
            graphics.blit(terminal.src(151, v, 18, 18).dest(first.x() + prefix, first.y()));
        }
        track(graphics, panel.track());
    }

    void track(RTOverlayGraphics graphics, PanelRect track) {
        if (processing == null) {
            graphics.blit(terminal.src(178, 17, 6, 54).dest(track.x(), track.y(), track.width(), track.height()));
            return;
        }
        // Forge AE2's processing input rail has a 7px inner track and a 1px bevel.
        // Keep the caps at native resolution even for a very tall terminal.
        int x = track.x() - 1;
        graphics.blit(processing.src(7, 77, 9, 1).dest(x, track.y()));
        graphics.blit(processing.src(7, 78, 9, 1).dest(x, track.y() + 1, 9, track.height() - 2));
        graphics.blit(processing.src(7, 130, 9, 1).dest(x, track.bottom() - 1));
    }

    void centered(RTOverlayGraphics graphics, Component label, PanelRect area, int rgb) {
        int width = Minecraft.getInstance().font.width(label);
        int left = area.x() + Math.max(0, (area.width() - width) / 2);
        int top = area.y() + (area.height() - 8) / 2;
        graphics.clipText(label, left + 1, top + 1, area.width(), 0xff39384b);
        graphics.clipText(label, left, top, area.width(), 0xff000000 | rgb);
    }
}
