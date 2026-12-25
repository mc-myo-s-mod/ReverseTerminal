package me.myogoo.reverseterminal.client;

import java.util.List;

import appeng.api.client.AEKeyRendering;
import appeng.client.Point;
import appeng.client.gui.Icon;
import appeng.client.gui.style.BackgroundGenerator;
import appeng.client.gui.style.Blitter;
import appeng.client.gui.widgets.Scrollbar;
import appeng.client.gui.widgets.VerticalButtonBar;
import me.myogoo.reverseterminal.RTEntry;
import me.myogoo.myotus.api.client.PanelRect;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.Rect2i;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.ItemStack;

final class RTOverlayGraphics extends RTPanelTooltip {
    static final boolean SHOW_MOVE_DOTS = false;
    // Stay above GuiGraphics.renderItem (~150 ± 16) while staying inside Myotus's 200-unit panel layer stride.
    private static final int ITEM_OVERLAY_Z = 185;

    private final GuiGraphics gui;

    RTOverlayGraphics(GuiGraphics gui) {
        this.gui = gui;
    }

    void background(PanelRect area) {
        BackgroundGenerator.draw(area.width(), area.height(), gui, area.x(), area.y());
    }

    void blit(Blitter image) {
        image.blit(gui);
    }

    void drawToolbar(VerticalButtonBar bar, int mouseX, int mouseY) {
        bar.drawBackgroundLayer(gui, new Rect2i(0, 0, 0, 0), new Point(mouseX, mouseY));
    }

    void scrollbar(Scrollbar scrollbar, int mouseX, int mouseY) {
        scrollbar.drawForegroundLayer(gui, scrollbar.getBounds(), new Point(mouseX, mouseY));
    }

    static AbstractWidget statusButton(Component label, Runnable open) {
        var button = RTClientPlatform.button(ignored -> open.run());
        button.setWidth(RTPanelMetrics.TAB_WIDTH);
        button.setHeight(RTPanelMetrics.TAB_HEIGHT);
        return button;
    }

    void statusContents(PanelRect area, int busy) {
        int center = area.y() + area.height() / 2;
        Icon.CRAFT_HAMMER.getBlitter().dest(area.x() + 2, center - 5, 10, 10).blit(gui);
        String count = Integer.toString(busy);
        var font = Minecraft.getInstance().font;
        int width = font.width(count);
        float scale = Math.min(0.85f, 9f / Math.max(1, width));
        var pose = gui.pose();
        pose.pushPose();
        try {
            pose.translate(area.x() + 17.5f - width * scale / 2, center - 4 * scale, 0);
            pose.scale(scale, scale, 1);
            gui.drawString(font, count, 0, 0, 0xfff2f2f2, false);
        } finally {
            pose.popPose();
        }
    }

    static boolean press(AbstractWidget button, double x, double y) {
        return button.mouseClicked(x, y, 0);
    }

    void drawButton(AbstractWidget button, int mouseX, int mouseY) {
        button.render(gui, mouseX, mouseY, 0);
    }

    void craftable(int x, int y) {
        var pose = gui.pose();
        pose.pushPose();
        pose.translate(0, 0, ITEM_OVERLAY_Z);
        try {
            drawCraftableMark(x + 2, y + 2, 0xFF413F54);
            drawCraftableMark(x + 1, y + 1, 0xFFF2F2F2);
        } finally {
            pose.popPose();
        }
    }

    private void drawCraftableMark(int x, int y, int color) {
        gui.fill(x + 1, y, x + 2, y + 3, color);
        gui.fill(x, y + 1, x + 3, y + 2, color);
    }

    void fill(PanelRect area, int color) {
        gui.fill(area.x(), area.y(), area.right(), area.bottom(), color);
    }

    void message(FormattedCharSequence line, int x, int y, int color) {
        gui.drawString(Minecraft.getInstance().font, line, x, y, color, false);
    }

    void text(Component text, int x, int y, int color) {
        gui.drawString(Minecraft.getInstance().font, text, x, y, color, false);
    }

    void clipText(Component text, int x, int y, int width, int color) {
        var font = Minecraft.getInstance().font;
        gui.drawString(font, net.minecraft.locale.Language.getInstance().getVisualOrder(font.substrByWidth(text, Math.max(0, width))), x, y, color, false);
    }

    void keyIcon(RTEntry entry, int x, int y) {
        if (!entry.stack().isEmpty()) {
            gui.renderItem(entry.stack(), x, y);
        } else if (AEKeyRendering.get(entry.key().getType()) != null) {
            AEKeyRendering.drawInGui(Minecraft.getInstance(), gui, x, y, entry.key());
        } else {
            text(Component.literal("?"), x + 5, y + 4, 0xFFA7BCCB);
        }
    }

    static List<Component> keyTooltip(RTEntry entry) {
        if (!entry.stack().isEmpty()) {
            return Screen.getTooltipFromItem(Minecraft.getInstance(), entry.stack());
        }
        if (AEKeyRendering.get(entry.key().getType()) != null) {
            return AEKeyRendering.getTooltip(entry.key());
        }
        return List.of(entry.key().getDisplayName());
    }

    void smallRight(String text, int right, int y) {
        var font = Minecraft.getInstance().font;
        var pose = gui.pose();
        pose.pushPose();
        pose.translate(right, y, ITEM_OVERLAY_Z);
        float scale = Math.min(0.65f, 16.0f / Math.max(1, font.width(text)));
        pose.scale(scale, scale, 1);
        gui.drawString(font, text, -font.width(text), 0, 0xFFFFFFFF, true);
        pose.popPose();
    }

    void field(EditBox field, int mouseX, int mouseY, float partialTick) {
        field.render(gui, mouseX, mouseY, partialTick);
    }

    void carried(ItemStack stack, int x, int y) {
        var pose = gui.pose();
        pose.pushPose();
        pose.translate(0, 0, 240);
        try {
            gui.renderItem(stack, x, y);
            gui.renderItemDecorations(Minecraft.getInstance().font, stack, x, y);
        } finally {
            pose.popPose();
        }
    }
}
