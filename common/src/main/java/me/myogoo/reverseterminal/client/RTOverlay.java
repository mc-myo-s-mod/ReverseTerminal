package me.myogoo.reverseterminal.client;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;

import org.lwjgl.glfw.GLFW;
import org.slf4j.Logger;

import com.mojang.logging.LogUtils;

import appeng.api.behaviors.ContainerItemStrategies;
import appeng.api.stacks.AEFluidKey;
import appeng.api.stacks.AmountFormat;
import appeng.client.Point;
import appeng.client.gui.widgets.AETextField;
import appeng.client.gui.widgets.Scrollbar;
import appeng.core.AEConfig;

import me.myogoo.myotus.api.client.FloatingPanel;
import me.myogoo.myotus.api.client.FloatingPanels;
import me.myogoo.myotus.api.client.PanelRect;
import me.myogoo.reverseterminal.RTAction;
import me.myogoo.reverseterminal.RTEntry;
import me.myogoo.reverseterminal.client.RTPanelLayout.Placement;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.renderer.Rect2i;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

/** The terminal owns ME interactions. Myotus owns the panel and its lifetime. */
public abstract class RTOverlay extends FloatingPanel {
    private static final String ID = "reverseterminal:network";
    private static final Logger LOGGER = LogUtils.getLogger();

    private static final Map<String, Function<Screen, List<Rect2i>>> RECIPE_VIEWER_AREAS = new ConcurrentHashMap<>();
    private record View(String search, boolean linked, int scroll) {}
    // Native crafting reopens a different menu. A recipe screen can instead reopen the same one.
    private static View craftingView;
    private static View sessionView;
    private static String lastSearch = "";
    private static boolean collectingAreas;

    private final AbstractContainerScreen<?> screen;
    private final RTMachineAreas machineAreas;
    private final RTTerminalStyle style = new RTTerminalStyle();
    private final AETextField search = style.field(tr("search"));
    private final Scrollbar scrollbar = new Scrollbar(Scrollbar.SMALL);
    private final RTToolbar toolbar = new RTToolbar();
    private final AbstractWidget statusButton = RTOverlayGraphics.statusButton(tr("jobs"),
            () -> openCrafting(RTAction.OPEN_CRAFTING_STATUS, -1));
    private int restoredScroll;
    private int filteredSize;
    private List<PanelRect> hostAreas = List.of();
    private List<Component> tooltip = List.of();
    private int hoveredCell = -1;
    private long filteredRevision = Long.MIN_VALUE;
    private final RTPanelResizeController resize;
    private final String menuType;
    private int resizeFirst = -1;
    private final RTSearchSync sync = new RTSearchSync();
    private Placement placement;
    private boolean initialFocus;

    RTOverlay(AbstractContainerScreen<?> screen) {
        this(screen, menuTypeId(screen));
    }

    private static String menuTypeId(AbstractContainerScreen<?> screen) {
        try {
            var type = BuiltInRegistries.MENU.getKey(screen.getMenu().getType());
            return type == null ? null : type.toString();
        } catch (UnsupportedOperationException ignored) {
            return null; // Unregistered menus keep both size and position screen-local.
        }
    }

    private RTOverlay(AbstractContainerScreen<?> screen, String type) {
        this(screen, type, new RTPanelResizeController(RTPanelConfig.current(), RTTerminalSettings.maxRows(),
                RTPanelSizes.get(type)));
    }

    private RTOverlay(AbstractContainerScreen<?> screen, String type, RTPanelResizeController resize) {
        super(resize);
        this.screen = screen;
        this.resize = resize;
        menuType = type;
        machineAreas = new RTMachineAreas(screen);
        setHandleHighlightEnabled(false);
        setCollapsedSize(23, 14);
        if (type != null) setPositionKey("reverseterminal", type);
        search.setPlaceholder(tr("search_hint"));
        search.setMaxLength(160);
        var config = AEConfig.instance();
        boolean external = RTTerminalSettings.externalSearch();
        var viewer = RTTerminalSettings.linkedViewer();
        var view = sessionView;
        sessionView = null;
        if (view != null) {
            search.setValue(view.search());
            if (viewer != null && view.linked()) sync.publish(viewer, view.search());
            if (view.linked() == (viewer != null)) restoredScroll = view.scroll();
        } else {
            if (viewer == null && config.isRememberLastSearch()) search.setValue(lastSearch);
            if (external && config.isClearExternalSearchOnOpen()) sync.publish(viewer, "");
        }
        initialFocus = config.isAutoFocusSearch() && !external;
        sync.pull(viewer, search::setValue);
        search.setResponder(value -> {
            lastSearch = value;
            resetSearchScroll();
            sync.publish(RTTerminalSettings.linkedViewer(), value);
        });
    }

    private void resetSearchScroll() {
        restoredScroll = 0;
        scrollbar.setCurrentScroll(0);
        filteredRevision = Long.MIN_VALUE;
    }

    private void updateSearch() {
        var viewer = RTTerminalSettings.linkedViewer();
        if (viewer != null && viewer.focused().getAsBoolean() && search.isFocused()) unfocus();
        sync.pull(viewer, search::setValue);
    }

    public record Hit(RTEntry entry, Rect2i area) {
    }

    private View view() {
        return new View(search.getValue(), sync.linked(), Math.max(restoredScroll, scrollbar.getCurrentScroll()));
    }

    private void openCrafting(RTAction action, int entryId) {
        craftingView = view();
        RTCraftingCursor.begin(screen);
        RTClientState.send(action, entryId);
    }

    static void startSession(boolean resume) {
        sessionView = resume ? craftingView : null;
        craftingView = null;
    }

    static void reset() {
        FloatingPanels.remove(Minecraft.getInstance().screen, ID);
        sessionView = null;
    }

    static void attach(Screen screen) {
        if (!(screen instanceof AbstractContainerScreen<?> container)
                || Minecraft.getInstance().screen != screen || !RTClientState.owns(container.getMenu())
                || FloatingPanels.get(screen, ID).isPresent()) return;
        FloatingPanels.attach(container, ID, new RTFloatingPanel(container));
    }

    @Override
    protected void onRemoved() {
        resize.cancel();
        unfocus();
        sessionView = view();
    }

    private static RTOverlay get(Screen screen) {
        if (!(screen instanceof AbstractContainerScreen<?> container)
                || Minecraft.getInstance().screen != screen || !RTClientState.owns(container.getMenu())) return null;
        return FloatingPanels.get(screen, ID).orElse(null) instanceof RTOverlay panel ? panel : null;
    }

    /**
     * Lets a viewer expose the host screen's custom areas, such as machine tabs.
     * Providers run during rendering, separately from the viewer's own layout pass.
     */
    public static void setRecipeViewerAreas(String name, Function<Screen, List<Rect2i>> provider) {
        if (provider == null) {
            RECIPE_VIEWER_AREAS.remove(name);
        } else {
            RECIPE_VIEWER_AREAS.put(name, provider);
        }
    }

    private static Rect2i rect(PanelRect area) {
        return new Rect2i(area.x(), area.y(), area.width(), area.height());
    }

    // Myotus already registers the entire panel. Only forward custom host tabs between viewers.
    public static List<Rect2i> hostExclusions(Screen screen) {
        var overlay = collectingAreas ? null : get(screen);
        return overlay == null ? List.of() : overlay.hostAreas.stream().map(RTOverlay::rect).toList();
    }

    public static Hit hovered(Screen screen, double x, double y) {
        var panel = get(screen);
        if (panel == null || !panel.isVisible() || panel.isCollapsed() || panel.isMoving() || panel.isDragging()
                || panel.resize.active() || panel.toolbar.popupOpen() || panel.hoveredCell < 0 || panel.hoveredCell != panel.cellAt(x, y)) {
            return null;
        }
        var entry = panel.visibleEntry(panel.hoveredCell);
        if (entry == null || (entry.stack().isEmpty() && !(entry.key() instanceof AEFluidKey))) return null;
        return new Hit(entry, rect(panel.placement.cell(panel.hoveredCell)));
    }

    @Override
    protected List<PanelRect> obstacles() {
        if (!isVisible() || isCollapsed()) resize.cancel();
        if (resize.configure(RTPanelConfig.current(), RTTerminalSettings.maxRows())) requestLayout();
        if (!resize.active()) resizeFirst = -1;

        var areas = new LinkedHashSet<PanelRect>();
        machineAreas.collect(screen, areas);
        hostAreas = List.copyOf(areas);
        if (RECIPE_VIEWER_AREAS.isEmpty() || collectingAreas) return hostAreas;
        collectingAreas = true;
        try {
            if (RECIPE_VIEWER_AREAS.containsKey("jei") || RECIPE_VIEWER_AREAS.containsKey("rei")) {
                areas.add(new PanelRect(0, screen.height - 27, 50, 27));
                areas.add(new PanelRect(screen.width - 27, screen.height - 27, 27, 27));
            }
            // A viewer query can return this very panel and its peers. They are already
            // managed by Myotus, and feeding them back as obstacles makes placement oscillate.
            var panels = FloatingPanels.exclusionAreas(screen);
            for (var entry : RECIPE_VIEWER_AREAS.entrySet()) {
                try {
                    for (var area : entry.getValue().apply(screen)) {
                        if (!panelArea(panels, area)) RTMachineAreas.add(areas, area);
                    }
                } catch (RuntimeException | LinkageError error) {
                    RECIPE_VIEWER_AREAS.remove(entry.getKey(), entry.getValue());
                    LOGGER.warn("Could not read {}'s existing screen exclusions", entry.getKey(), error);
                }
            }
            return List.copyOf(areas);
        } finally {
            collectingAreas = false;
        }
    }

    private static boolean panelArea(List<Rect2i> panels, Rect2i area) {
        if (area == null) return false;
        for (var panel : panels) {
            if (panel.getX() == area.getX() && panel.getY() == area.getY()
                    && panel.getWidth() == area.getWidth() && panel.getHeight() == area.getHeight()) return true;
        }
        return false;
    }

    @Override
    protected void onLayout() {
        hoveredCell = -1;
        if (isCollapsed()) {
            resize.cancel();
            resizeFirst = -1;
            initialFocus = false;
            toolbar.closePopup();
            unfocus();
            placement = null;
            return;
        }
        int first = resizeFirst >= 0 ? resizeFirst
                : placement == null ? -1 : placement.columns() * scrollbar.getCurrentScroll();
        placement = Placement.in(bounds());
        var body = placement.body();
        var tab = placement.craftingTab();
        statusButton.setX(tab.x());
        statusButton.setY(tab.y());
        var field = placement.searchField();
        RTTerminalStyle.place(search, field.x(), field.y(), field.width());
        var track = placement.track();
        scrollbar.setPosition(new Point(track.x(), track.y() + 1));
        scrollbar.setHeight(track.height() - 2);
        updateRange();
        if (first >= 0) scrollbar.setCurrentScroll(Math.min(maxTopRow(), first / placement.columns()));
        if (!resize.active()) resizeFirst = -1;
        toolbar.layout(body.x(), body.y(), body.height());
        // Myotus gives keyboard focus to a panel on its first click only. Until then
        // use the host's native edit-box focus, without replacing a machine's own field.
        if (initialFocus && screen.getFocused() == null) screen.setFocused(search);
        initialFocus = false;
    }

    final void drawTab(RTOverlayGraphics graphics) {
        graphics.background(bounds());
        style.centered(graphics, Component.literal("RT"), bounds());
    }

    @Override
    protected List<Component> tooltip(int x, int y) {
        return isCollapsed() ? List.of() : tooltip;
    }

    final void draw(RTOverlayGraphics graphics, int mouseX, int mouseY, float partialTick) {
        if (!RTClientState.owns(screen.getMenu())) return;
        var b = placement.body();
        var hiding = placement.minimizeButton();
        hoveredCell = -1;
        boolean resizing = resize.active();
        if (resizing) mouseX = mouseY = -1000;
        graphics.background(b);
        updateSearch();
        toolbar.render(graphics, mouseX, mouseY);
        style.minimize(graphics, hiding, mouseX, mouseY);
        drawHeader(graphics, mouseX, mouseY, partialTick);
        if (toolbar.popupOpen()) {
            toolbar.renderPopup(graphics, b, mouseX, mouseY);
        } else {
            filter();
            scrollbar.tick();
            drawStorage(graphics, mouseX, mouseY);
        }

        if (resize.enabled()) drawResizeGrip(graphics, mouseX, mouseY);
        var carried = screen.getMenu().getCarried();
        if (!carried.isEmpty() && bounds().contains(mouseX, mouseY)) {
            graphics.carried(carried, mouseX - 8, mouseY - 8);
        }
        tooltip = graphics.tooltip();
    }

    private void drawResizeGrip(RTOverlayGraphics graphics, int x, int y) {
        var area = placement.resizeGrip();
        boolean hover = area.contains(x, y);
        int color = resize.active() ? style.selection | 0xff000000
                : hover ? 0xffffffff : (style.text & 0x00ffffff) | 0xb3000000;
        // A 5×5 triangle of six single pixels, clear of the AE2 frame's lower bevel.
        int right = area.right() - RTClientPlatform.RIGHT_BEVEL - 1;
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col <= row; col++) {
                graphics.fill(new PanelRect(right - col * 2, area.y() + row * 2, 1, 1), color);
            }
        }
    }

    private void drawHeader(RTOverlayGraphics graphics, int x, int y, float partialTick) {
        var status = RTClientState.crafting();
        var button = placement.craftingTab();
        graphics.drawButton(statusButton, x, y);
        graphics.statusContents(button, status.busy());
        var message = RTClientState.status();
        search.setPlaceholder(message != null ? message : tr("search_hint"));
        graphics.field(search, x, y, partialTick);
        if (RTOverlayGraphics.SHOW_MOVE_DOTS) {
            var grip = placement.moveGrip();
            for (int i = 0; i < 3; ++i) {
                graphics.fill(new PanelRect(grip.x() + grip.width() / 2 - 1, grip.y() + 5 + i * 3, 2, 1), style.text);
            }
        }
    }

    private void drawStorage(RTOverlayGraphics graphics, int x, int y) {
        int hovered = hoveredCell = cellAt(x, y);
        style.grid(graphics, placement);
        graphics.scrollbar(scrollbar, x, y);
        for (int index = 0; index < placement.columns() * placement.rows(); ++index) {
            PanelRect cell = placement.cell(index);
            int iconX = cell.x() + 1;
            int iconY = cell.y() + 1;
            if (index == hovered) graphics.fill(new PanelRect(iconX, iconY, 16, 16), style.selection);
            RTEntry entry = visibleEntry(index);
            if (entry != null) {
                graphics.keyIcon(entry, iconX, iconY);
                if (entry.amount() > 0) {
                    if (entry.craftable()) graphics.craftable(iconX, iconY);
                    graphics.smallRight(entry.key().formatAmount(entry.amount(), AmountFormat.SLOT),
                            cell.right() - 1, cell.bottom() - 7);
                } else if (entry.craftable()) {
                    graphics.smallRight("+", cell.right() - 1, cell.bottom() - 7);
                }
            }
        }
        RTEntry hoveredEntry = visibleEntry(hovered);
        if (hoveredEntry != null && screen.getMenu().getCarried().isEmpty()) {
            var lines = new ArrayList<>(RTOverlayGraphics.keyTooltip(hoveredEntry));
            if (hoveredEntry.amount() > 0) {
                lines.add(tr("amount", hoveredEntry.key().formatAmount(hoveredEntry.amount(), AmountFormat.FULL)));
            }
            graphics.tooltip(lines);
        }
    }

    private static boolean canDrain(ItemStack carried) {
        return !carried.isEmpty() && ContainerItemStrategies.getEmptyingAction(carried) != null;
    }

    @Override
    protected boolean canStartDrag(double x, double y) {
        return placement != null && !resize.active() && header().contains(x, y) && !toolbar.handlesInput(x, y)
                && !placement.craftingTab().contains(x, y) && !search.isMouseOver(x, y) && !placement.minimizeButton().contains(x, y);
    }

    @Override
    protected void mouseDown(double x, double y, int button) {
        if (!RTClientState.owns(screen.getMenu()) || placement == null || resize.active()) return;
        boolean left = button == GLFW.GLFW_MOUSE_BUTTON_LEFT;
        boolean right = button == GLFW.GLFW_MOUSE_BUTTON_RIGHT;
        if (resize.enabled() && placement.resizeGrip().contains(x, y)) {
            if (left) {
                resize.begin(bounds(), x, y);
                resizeFirst = placement.columns() * scrollbar.getCurrentScroll();
                hoveredCell = -1;
                unfocus();
            }
            return;
        }
        if (toolbar.click(x, y, button)) {
            unfocus();
            return;
        }
        if (left && placement.minimizeButton().contains(x, y)) {
            setCollapsed(true);
            return;
        }
        if (toolbar.clickPopup(placement.body(), x, y, button)) return;
        var carried = screen.getMenu().getCarried();
        if (placement.craftingTab().contains(x, y)) {
            if (left && carried.isEmpty()) RTOverlayGraphics.press(statusButton, x, y);
            return;
        }
        if (button == GLFW.GLFW_MOUSE_BUTTON_MIDDLE && canStartDrag(x, y)) {
            RTPanelSizes.reset(menuType);
            resize.reset();
            resetPosition();
            return;
        }
        if (search.isMouseOver(x, y)) {
            if (left || right) {
                screen.setFocused(null);
                search.setFocused(true);
                if (right) search.setValue("");
                else RTOverlayGraphics.press(search, x, y);
            }
            return;
        }
        unfocus();
        filter();
        if (placement.track().contains(x, y)) {
            scrollbar.onMouseDown(new Point((int) x, (int) y), button);
            return;
        }
        int index = cellAt(x, y);
        if (index < 0) return;

        // MEStorageScreen asks the carried container first, even over a blank virtual slot.
        // The server repeats validation and leaves the container intact on a failed insertion.
        if (right && canDrain(carried)) {
            RTClientState.send(RTAction.DRAIN, -1);
            return;
        }
        var entry = visibleEntry(index);
        boolean hasCarried = !carried.isEmpty();
        boolean nonItem = entry != null && entry.stack().isEmpty();
        if (hasCarried && (left || right) && !nonItem) {
            RTClientState.send(left ? RTAction.PUT_ALL : RTAction.PUT_ONE, -1);
        } else if (entry != null) {
            if (!hasCarried && entry.craftable()
                    && (button == GLFW.GLFW_MOUSE_BUTTON_MIDDLE || (left && (controlDown() || entry.amount() == 0)))) {
                openCrafting(RTAction.OPEN_CRAFT_AMOUNT, entry.id());
            } else if (entry.amount() > 0 && (left || right) && !controlDown()) {
                if (nonItem) {
                    if (left) {
                        boolean toPlayer = shiftDown() && !hasCarried && entry.key() instanceof AEFluidKey;
                        RTClientState.send(toPlayer ? RTAction.QUICK_TAKE : RTAction.FILL, entry.id());
                    }
                } else {
                    var action = left ? (shiftDown() ? RTAction.QUICK_TAKE : RTAction.TAKE_STACK)
                            : (shiftDown() ? RTAction.TAKE_HALF : RTAction.TAKE_ONE);
                    RTClientState.send(action, entry.id());
                }
            }
        }
    }

    @Override
    protected void mouseDrag(double x, double y, int button) {
        if (button != GLFW.GLFW_MOUSE_BUTTON_LEFT) return;
        if (resize.active()) {
            if (resize.dragTo(x, y)) requestLayout();
            return;
        }
        var point = new Point((int) x, (int) y);
        if (toolbar.popupOpen()) toolbar.dragPopup(point);
        else scrollbar.onMouseDrag(point, button);
    }

    @Override
    protected void mouseUp(double x, double y, int button) {
        if (button == GLFW.GLFW_MOUSE_BUTTON_LEFT) {
            if (resize.active()) {
                // A release can arrive between render passes, or without a final drag event.
                boolean changed = resize.dragTo(x, y);
                var size = resize.finish();
                if (size != null) RTPanelSizes.set(menuType, size);
                if (changed || size == null) requestLayout();
                resizeFirst = -1;
                return;
            }
            scrollbar.onMouseUp(Point.ZERO, button);
            toolbar.releasePopup();
        }
    }

    @Override
    protected void mouseScroll(double x, double y, double horizontal, double vertical) {
        if (resize.active() || vertical == 0) return;
        if (toolbar.handlesInput(x, y)) toolbar.scroll(vertical);
        else if (toolbar.popupOpen()) {
            if (placement.body().contains(x, y) && y >= placement.body().y() + RTPanelLayout.GRID_TOP) {
                toolbar.scrollPopup(vertical);
            }
        } else if (placement.body().contains(x, y)) {
            filter();
            scrollbar.setCurrentScroll(scrollbar.getCurrentScroll() + (vertical > 0 ? -1 : 1));
        }
    }

    @Override
    protected void focusChanged(boolean focused) {
        if (!focused) unfocus();
        else if (screen.getFocused() == search) screen.setFocused(null);
    }

    private void unfocus() {
        if (screen.getFocused() == search) screen.setFocused(null);
        search.setFocused(false);
    }

    static EditBox editing(Screen screen) {
        var panel = get(screen);
        return panel != null && panel.isVisible() && !panel.isCollapsed() && panel.isEditing() ? panel.search : null;
    }

    static boolean resizing(Screen screen) {
        var panel = get(screen);
        return panel != null && panel.resize.active();
    }

    static boolean dismissInitialSearch(Screen screen, int key) {
        if (key != GLFW.GLFW_KEY_ESCAPE) return false;
        var panel = get(screen);
        if (panel == null || panel.isFocused() || screen.getFocused() != panel.search || !panel.isEditing()) {
            return false;
        }
        // Screen handles Escape before it consults its focused widget.
        panel.unfocus();
        return true;
    }

    private boolean isEditing() {
        return !toolbar.popupOpen() && search.isFocused();
    }

    @Override
    protected boolean keyPressed(int key, int scan, int modifiers) {
        if (resize.active()) return true;
        if (key == GLFW.GLFW_KEY_ESCAPE && toolbar.closePopup()) return true;
        if (!isEditing()) return false;
        if (key == GLFW.GLFW_KEY_ESCAPE) unfocus();
        else pressKey(search, key, scan, modifiers);
        return true;
    }

    @Override
    protected boolean charTyped(int codePoint, int modifiers) {
        if (!isEditing()) return false;
        typeCharacter(search, codePoint, modifiers);
        return true;
    }

    abstract boolean shiftDown();
    abstract boolean controlDown();
    abstract void pressKey(EditBox field, int key, int scan, int modifiers);
    abstract void typeCharacter(EditBox field, int codePoint, int modifiers);

    private PanelRect header() {
        var b = placement.body();
        return new PanelRect(b.x(), b.y(), placement.minimizeButton().x() - b.x(), RTPanelLayout.GRID_TOP);
    }

    private int cellAt(double x, double y) {
        var b = placement.body();
        double localX = x - b.x() - RTPanelLayout.INSET;
        double localY = y - b.y() - RTPanelLayout.GRID_TOP;
        if (localX < 0 || localY < 0 || localX >= placement.columns() * RTPanelLayout.CELL
                || localY >= placement.rows() * RTPanelLayout.CELL) {
            return -1;
        }
        return (int) (localX / RTPanelLayout.CELL) + (int) (localY / RTPanelLayout.CELL) * placement.columns();
    }

    private RTEntry visibleEntry(int cell) {
        if (cell < 0) {
            return null;
        }
        filter();
        int position = scrollbar.getCurrentScroll() * placement.columns() + cell;
        return position < filteredSize ? RTClientState.entry(position) : null;
    }

    private int maxTopRow() {
        int columns = placement.columns();
        return Math.max(0, (filteredSize + columns - 1) / columns - placement.rows());
    }

    private void filter() {
        long revision = RTClientState.revision();
        if (filteredRevision != revision) {
            filteredSize = RTClientState.filter(search.getValue());
            filteredRevision = revision;
            updateRange();
            if (restoredScroll > 0 && filteredSize > 0) {
                scrollbar.setCurrentScroll(Math.min(restoredScroll, maxTopRow()));
                restoredScroll = 0;
            }
        }
    }

    private void updateRange() {
        scrollbar.setRange(0, maxTopRow(), placement.rows());
    }

    private static Component tr(String name, Object... args) {
        return Component.translatable("gui.reverseterminal." + name, args);
    }
}
