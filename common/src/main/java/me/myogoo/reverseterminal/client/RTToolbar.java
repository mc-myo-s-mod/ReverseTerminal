package me.myogoo.reverseterminal.client;

import java.util.List;

import appeng.api.config.ActionItems;
import appeng.api.config.Settings;
import appeng.api.config.SortDir;
import appeng.api.config.SortOrder;
import appeng.client.Point;
import appeng.client.gui.widgets.AECheckbox;
import appeng.client.gui.widgets.ActionButton;
import appeng.client.gui.widgets.IconButton;
import appeng.client.gui.widgets.Scrollbar;
import appeng.client.gui.widgets.SettingToggleButton;
import appeng.client.gui.widgets.ToggleButton;
import appeng.client.gui.widgets.VerticalButtonBar;
import appeng.core.localization.ButtonToolTips;
import appeng.util.Platform;
import me.myogoo.myotus.api.client.PanelRect;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

final class RTToolbar {
    // AE2 uses 16px full-size buttons, a 2px margin on either side, and a 2px left overhang.
    static final int OUTSIDE_WIDTH = 22 - RTToolbarTypes.ANCHOR_X;
    private static final int TOP_MARGIN = 1;
    // Leave room for the margin and the backing sprite below the last button.
    private static final int BOTTOM_MARGIN = 6;
    static final int FULL_HEIGHT = 4 * RTToolbarTypes.PITCH + BOTTOM_MARGIN;
    private static final int DIVIDER_ALPHA = 0x48000000;
    private static final int HOVER_ALPHA = 0x20000000;

    private boolean rightClick;
    private final VerticalButtonBar bar = new VerticalButtonBar();
    private final RTToolbarTypes types;
    private final List<IconButton> controls;
    private final RTTerminalStyle style = new RTTerminalStyle();
    private final AECheckbox checkbox = style.checkbox();
    private final Scrollbar optionScroll = new Scrollbar(Scrollbar.SMALL);
    private int toolbarTop;
    private int toolbarVisible;
    private PanelRect footprint = new PanelRect(0, 0, 0, 0);
    private Popup popup;

    RTToolbar(RTSortSource sort, Runnable refreshView) {
        types = new RTToolbarTypes(sort, refreshView, () -> rightClick, () -> toggle(Popup.TYPES), this::closePopup);
        var sortButton = new SettingToggleButton<SortOrder>(Settings.SORT_BY,
                sort.getSortBy(), Platform::isSortOrderAvailable, (button, ignored) -> {
                    if (rightClick) {
                        sort.setDirection(sort.getSortDir() == SortDir.ASCENDING ? SortDir.DESCENDING : SortDir.ASCENDING);
                    } else {
                        var next = button.getNextValue(false);
                        button.set(next);
                        sort.setOrder(next);
                    }
                    refreshView.run();
                });
        controls = List.of(
                sortButton,
                new SettingToggleButton<>(Settings.VIEW_MODE, sort.getSortDisplay(), (button, ignored) -> {
                    var next = button.getNextValue(rightClick);
                    button.set(next);
                    sort.setView(next);
                    refreshView.run();
                }),
                types.button(),
                new ActionButton(ActionItems.TERMINAL_SETTINGS, () -> toggle(Popup.SETTINGS)));
        // AEBaseScreen.addToLeftToolbar registers its buttons with the same composite widget.
        controls.forEach(bar::add);
    }

    void layout(int x, int y, int height) {
        // Modern AE2 anchors verticalToolbar inside the frame so its sprite covers the left bevel.
        bar.setPosition(new Point(x + RTToolbarTypes.ANCHOR_X, y + TOP_MARGIN));
        toolbarVisible = Math.min(controls.size(), Math.max(0, height - BOTTOM_MARGIN) / RTToolbarTypes.PITCH);
        toolbarTop = top(toolbarTop, toolbarVisible, controls.size());
        positionButtons();
        var bounds = bar.getBounds();
        footprint = toolbarVisible == 0 ? new PanelRect(x, y, 0, 0)
                : new PanelRect(bounds.getX() - 2, bounds.getY() - 1, RTToolbarTypes.FOOTPRINT_WIDTH,
                        bounds.getHeight() + 4);
    }

    private void positionButtons() {
        for (int i = 0; i < controls.size(); i++) {
            controls.get(i).setVisibility(i >= toolbarTop && i < toolbarTop + toolbarVisible);
        }
        bar.updateBeforeRender();
    }

    void render(RTOverlayGraphics graphics, int mouseX, int mouseY) {
        if (toolbarVisible == 0) return;
        graphics.drawToolbar(bar, mouseX, mouseY);
        for (int i = toolbarTop; i < toolbarTop + toolbarVisible; i++) {
            var control = controls.get(i);
            graphics.drawButton(control, mouseX, mouseY);
            if (control.isMouseOver(mouseX, mouseY)) {
                graphics.tooltip(control.getTooltipMessage());
            }
        }
    }

    boolean handlesInput(double mouseX, double mouseY) {
        // The sprite's last column overlaps the crafting status button on modern AE2.
        return footprint.contains(mouseX, mouseY) && mouseX < footprint.x() + OUTSIDE_WIDTH + 1;
    }

    boolean click(double mouseX, double mouseY, int button) {
        if (!handlesInput(mouseX, mouseY)) return false;
        if (button != 0 && button != 1) return true;
        // AEBaseScreen forwards right-clicks as left-clicks and keeps the direction separately.
        rightClick = button == 1;
        try {
            for (int i = toolbarTop; i < toolbarTop + toolbarVisible; i++) {
                if (RTOverlayGraphics.press(controls.get(i), mouseX, mouseY)) break;
            }
        } finally {
            rightClick = false;
        }
        return true;
    }

    void scroll(double amount) {
        if (amount == 0) return;
        int next = top(toolbarTop + (amount < 0 ? 1 : -1), toolbarVisible, controls.size());
        if (next != toolbarTop) {
            toolbarTop = next;
            positionButtons();
        }
    }

    void scrollPopup(double amount) {
        if (amount != 0) optionScroll.setCurrentScroll(optionScroll.getCurrentScroll() + (amount < 0 ? 1 : -1));
    }

    void dragPopup(Point point) {
        optionScroll.onMouseDrag(point, 0);
    }

    void releasePopup() {
        optionScroll.onMouseUp(Point.ZERO, 0);
    }

    private void setPopup(Popup next) {
        popup = next;
        if (types.button() instanceof ToggleButton toggle) toggle.setState(next == Popup.TYPES);
        releasePopup();
        optionScroll.setCurrentScroll(0);
    }

    private static int top(int index, int count, int total) {
        return Math.max(0, Math.min(index, total - count));
    }

    private void toggle(Popup next) {
        setPopup(popup == next ? null : next);
    }

    boolean popupOpen() {
        return popup != null;
    }

    boolean closePopup() {
        boolean wasOpen = popupOpen();
        setPopup(null);
        return wasOpen;
    }

    private RTOptionLayout arrange(PanelRect bounds, int count) {
        var layout = RTOptionLayout.of(bounds, count);
        var track = layout.track();
        optionScroll.setPosition(new Point(track.x(), track.y() + 1));
        optionScroll.setHeight(track.height() - 2);
        optionScroll.setRange(0, layout.maxScroll(), Math.max(1, layout.visible() - 1));
        return layout;
    }

    private void positionCheckbox(Option option, PanelRect row) {
        checkbox.setX(row.x());
        checkbox.setY(row.y());
        checkbox.setWidth(row.width());
        checkbox.setHeight(row.height());
        checkbox.active = option.enabled();
        checkbox.setSelected(option.checked());
        checkbox.setChangeListener(option.action());
    }

    void renderPopup(RTOverlayGraphics graphics, PanelRect bounds, int mouseX, int mouseY) {
        var options = options();
        var layout = arrange(bounds, options.size());
        var box = layout.box();
        Component title = switch (popup) {
            case SETTINGS -> tr("settings");
            case TYPES -> ButtonToolTips.TypeFilter.text();
        };
        int accent = style.text & 0x00ffffff;
        graphics.clipText(title, box.x(), box.y(), box.width(), style.text);
        graphics.fill(layout.divider(), DIVIDER_ALPHA | accent);
        if (layout.maxScroll() > 0) {
            optionScroll.tick();
            style.track(graphics, layout.track());
            graphics.scrollbar(optionScroll, mouseX, mouseY);
        }
        for (int i = 0; i < layout.visible(); i++) {
            var option = options.get(optionScroll.getCurrentScroll() + i);
            var row = layout.row(i);
            boolean hovered = row.contains(mouseX, mouseY);
            if (hovered && option.enabled()) graphics.fill(row, HOVER_ALPHA | accent);
            positionCheckbox(option, row);
            graphics.drawButton(checkbox, mouseX, mouseY);
            int left = row.x() + RTOptionLayout.LABEL_OFFSET;
            int width = row.right() - left - 1;
            int labelY = row.y() + (RTClientPlatform.CHECKBOX_HEIGHT - 8) / 2;
            graphics.clipText(option.caption(), left, labelY, width, option.enabled() ? style.text : style.mutedText);
            if (hovered && Minecraft.getInstance().font.width(option.caption()) > width) {
                graphics.tooltip(option.label());
            }
        }
    }

    boolean clickPopup(PanelRect bounds, double mouseX, double mouseY, int button) {
        if (popup == null || !bounds.contains(mouseX, mouseY)) return false;
        var options = options();
        var layout = arrange(bounds, options.size());
        if (!layout.box().contains(mouseX, mouseY)) {
            closePopup();
            // The inset gutter replaces the grid while settings are open.
            return mouseY >= layout.box().y();
        }
        if (button == 0) {
            if (layout.maxScroll() > 0 && layout.track().contains(mouseX, mouseY)) {
                optionScroll.onMouseDown(new Point((int) mouseX, (int) mouseY), button);
                return true;
            }
            for (int i = 0; i < layout.visible(); i++) {
                var row = layout.row(i);
                if (!row.contains(mouseX, mouseY)) continue;
                var option = options.get(optionScroll.getCurrentScroll() + i);
                positionCheckbox(option, row);
                RTOverlayGraphics.press(checkbox, mouseX, mouseY);
                break;
            }
        }
        return true;
    }

    private List<Option> options() {
        return switch (popup) {
            case TYPES -> types.options();
            case SETTINGS -> RTTerminalSettings.options();
        };
    }

    static Option checked(Component label, boolean selected, boolean enabled, Runnable change) {
        return new Option(label, label, change, selected, enabled);
    }

    static Component tr(String name, Object... args) {
        return Component.translatable("gui.reverseterminal.toolbar." + name, args);
    }

    record Option(Component caption, Component label, Runnable action, boolean checked, boolean enabled) {}

    private enum Popup {
        SETTINGS, TYPES
    }
}
