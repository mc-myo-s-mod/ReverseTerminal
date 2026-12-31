package me.myogoo.reverseterminal.client;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;
import java.util.function.Predicate;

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
import me.myogoo.reverseterminal.network.RTUpdate;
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
    private static final Logger LOGGER = LogUtils.getLogger();

    private static final Map<String, Function<Screen, List<Rect2i>>> RECIPE_VIEWER_AREAS = new ConcurrentHashMap<>();
    private static final Map<Screen, Map<String, Function<Screen, List<Rect2i>>>> FAILED_VIEWER_AREAS =
            new WeakHashMap<>();
    record View(String search, boolean linked, int scroll, boolean minimized, boolean selected) {}
    // A native crafting screen replaces the entire host menu. Retain no references to it or its repos.
    private static final Map<Long, View> craftingViews = new HashMap<>();
    private static boolean collectingAreas;

    private final AbstractContainerScreen<?> screen;
    private final RTMachineAreas machineAreas;
    private final RTTerminalStyle style = new RTTerminalStyle();
    private final AETextField search = style.field(tr("search"));
    private final Scrollbar scrollbar = new Scrollbar(Scrollbar.SMALL);
    private final RTClientSession session;
    private final RTToolbar toolbar;
    private final RTTabPlacement tabs;
    private final AbstractWidget statusButton = RTOverlayGraphics.statusButton(tr("jobs"),
            () -> openCrafting(RTAction.OPEN_CRAFTING_STATUS, -1));
    private int restoredScroll;
    private int filteredSize;
    private List<PanelRect> hostAreas = List.of();
    private List<Component> tooltip = List.of();
    private int hoveredCell = -1;
    private RTEntry[] displayed = new RTEntry[0];
    private long filteredRevision = Long.MIN_VALUE;
    private final RTPanelResizeController resize;
    private final String menuType;
    private final String screenKey;
    private boolean tabDragPending;
    private int resizeFirst = -1;
    private final RTSearchSync sync = new RTSearchSync();
    private Placement placement;
    private boolean initialFocus;
    private boolean layoutStarted;
    private boolean clearExternalOnOpen;
    private String craftingReturnQuery;

    RTOverlay(AbstractContainerScreen<?> screen, RTClientSession session) {
        this(screen, session, menuTypeId(screen, session));
    }

    private static String menuTypeId(AbstractContainerScreen<?> screen, RTClientSession session) {
        try {
            var type = BuiltInRegistries.MENU.getKey(screen.getMenu().getType());
            if (type == null) return null;
            if (session.side >= RTUpdate.FIRST_WIRELESS) {
                return type + "/wireless/" + (session.side - RTUpdate.FIRST_WIRELESS);
            }
            return session.primary ? type.toString() : type + "/side/" + session.side;
        } catch (UnsupportedOperationException ignored) {
            return null; // No registered menu type for the expanded grid.
        }
    }

    private RTOverlay(AbstractContainerScreen<?> screen, RTClientSession session, String type) {
        this(screen, session, type, new RTPanelResizeController(RTPanelConfig.current(),
                RTPanelSizes.get(type)));
    }

    private RTOverlay(AbstractContainerScreen<?> screen, RTClientSession session, String type, RTPanelResizeController resize) {
        super(resize);
        this.screen = screen;
        this.session = session;
        toolbar = new RTToolbar(session.preferences.sort, session::refreshView);
        tabs = new RTTabPlacement(resize);
        setPlacement(tabs);
        this.resize = resize;
        menuType = type;
        machineAreas = new RTMachineAreas(screen);
        setHandleHighlightEnabled(false);
        setCollapsedSize(RTTabPlacement.WIDTH, RTTabPlacement.HEIGHT);
        screenKey = RTTabPlacement.screenKey(screen.getClass(), session.side,
                key -> find(screen, peer -> key.equals(peer.screenKey)) != null);
        search.setPlaceholder(tr("search_hint"));
        search.setMaxLength(160);
        var config = AEConfig.instance();
        boolean external = RTTerminalSettings.externalSearch();
        var viewer = RTTerminalSettings.linkedViewer();
        var view = session.view;
        session.view = null;
        boolean craftingReturn = session.consumeCraftingReturn();
        if (view != null) {
            tabs.minimize(view.minimized());
            search.setValue(view.search());
            if (craftingReturn && session.primary && !view.minimized() && view.linked() && viewer != null) {
                craftingReturnQuery = view.search();
            }
            if (view.linked() == (viewer != null)) restoredScroll = view.scroll();
        } else {
            tabs.minimize(session.minimized);
            if (viewer == null && config.isRememberLastSearch()) search.setValue(session.preferences.lastSearch);
            clearExternalOnOpen = session.primary && session.initialPanel && !tabs.minimized()
                    && external && config.isClearExternalSearchOnOpen();
        }
        usePositionKey(tabs.minimized());
        initialFocus = session.primary && session.initialPanel && view == null && !tabs.minimized()
                && config.isAutoFocusSearch() && !external;
        sync.pull(viewer, search::setValue);
        search.setResponder(value -> {
            session.preferences.lastSearch = value;
            resetSearchScroll();
            sync.publish(RTTerminalSettings.linkedViewer(), value);
        });
    }

    private void usePositionKey(boolean tab) {
        tabs.useTabPosition(tab);
        // Keep the expanded menu's existing position and size independent of the tab.
        String gridKey = menuType != null ? menuType : "unregistered/" + screenKey;
        setPositionKey("reverseterminal", tab ? "minimized/" + screenKey : gridKey);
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

    private void initializeExternalSearch() {
        if (craftingReturnQuery != null) {
            int scroll = restoredScroll;
            sync.apply(RTTerminalSettings.linkedViewer(), craftingReturnQuery, search::setValue);
            restoredScroll = scroll;
        } else if (clearExternalOnOpen && RTTerminalSettings.externalSearch()
                && AEConfig.instance().isClearExternalSearchOnOpen()) {
            sync.apply(RTTerminalSettings.linkedViewer(), "", search::setValue);
        }
        clearExternalOnOpen = false;
        craftingReturnQuery = null;
    }

    public record Hit(RTEntry entry, Rect2i area) {
    }

    private View view() {
        return new View(search.getValue(), sync.linked(), Math.max(restoredScroll, scrollbar.getCurrentScroll()),
                tabs.minimized(), RTClientState.isSelected(session));
    }

    private void openCrafting(RTAction action, int entryId) {
        craftingViews.clear();
        for (var peer : RTClientState.sessions(screen.getMenu())) {
            var panel = get(screen, peer);
            if (panel != null) {
                // A folded panel does not poll the shared viewer while its sibling is typing.
                panel.updateSearch();
                craftingViews.put(peer.token, panel.view());
            }
        }
        RTCraftingCursor.begin(screen);
        session.send(action, entryId);
    }

    static View resumeView(long token) {
        return craftingViews.remove(token);
    }

    static void clearViews() {
        craftingViews.clear();
    }

    static void attach(Screen screen) {
        if (!(screen instanceof AbstractContainerScreen<?> container) || Minecraft.getInstance().screen != screen) return;
        for (var session : RTClientState.sessions(container.getMenu())) {
            if (FloatingPanels.get(screen, session.panelId).isEmpty()) {
                FloatingPanels.attach(container, session.panelId, new RTFloatingPanel(container, session));
            }
        }
    }

    @Override
    protected void onRemoved() {
        resize.cancel();
        unfocus();
        session.view = view();
        hideStorage();
    }

    private static RTOverlay get(Screen screen, RTClientSession session) {
        return FloatingPanels.get(screen, session.panelId).orElse(null) instanceof RTOverlay panel
                && panel.session == session ? panel : null;
    }

    private static RTOverlay find(Screen screen, Predicate<RTOverlay> filter) {
        if (!(screen instanceof AbstractContainerScreen<?> container) || Minecraft.getInstance().screen != screen) return null;
        for (var session : RTClientState.sessions(container.getMenu())) {
            var panel = get(screen, session);
            if (panel != null && filter.test(panel)) return panel;
        }
        return null;
    }

    static boolean expanded(Screen screen, RTClientSession session) {
        var panel = get(screen, session);
        return panel != null && panel.isVisible() && !panel.isCollapsed()
                && !panel.tabs.minimized() && panel.placement != null;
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
        var overlay = collectingAreas ? null : find(screen, panel -> true);
        return overlay == null ? List.of() : overlay.hostAreas.stream().map(RTOverlay::rect).toList();
    }

    public static Hit hovered(Screen screen, double x, double y) {
        var panel = find(screen, p -> p.isVisible() && p.placement != null && !p.isMoving() && !p.isDragging()
                && !p.resize.active() && !p.toolbar.popupOpen() && p.hoveredCell >= 0 && p.hoveredCell == p.cellAt(x, y));
        if (panel == null) return null;
        var entry = panel.displayedEntry(panel.hoveredCell);
        if (entry == null || (entry.stack().isEmpty() && !(entry.key() instanceof AEFluidKey))) return null;
        return new Hit(entry, rect(panel.placement.cell(panel.hoveredCell)));
    }

    @Override
    protected List<PanelRect> obstacles() {
        // Myotus skips layout callbacks when there is no room even for a collapsed tab.
        if (layoutStarted && !isVisible()) deactivateLayout();
        layoutStarted = true;
        if (tabDragPending && !isDragging() && !isMoving()) {
            // Myotus commits the offset on release. Refresh peer reservations at the drop point.
            tabDragPending = false;
            requestLayout();
        }
        if (!isVisible() || placement == null) resize.cancel();
        if (resize.configure(RTPanelConfig.current())) requestLayout();
        if (!resize.active()) resizeFirst = -1;

        var areas = new LinkedHashSet<PanelRect>();
        machineAreas.collect(screen, areas);
        hostAreas = List.copyOf(areas);
        var dockAreas = new LinkedHashSet<PanelRect>(areas);
        if (!RECIPE_VIEWER_AREAS.isEmpty() && !collectingAreas) {
            collectingAreas = true;
            try {
                if (RECIPE_VIEWER_AREAS.containsKey("jei") || RECIPE_VIEWER_AREAS.containsKey("rei")) {
                    areas.add(new PanelRect(0, screen.height - 27, 50, 27));
                    areas.add(new PanelRect(screen.width - 27, screen.height - 27, 27, 27));
                }
                // A viewer query can return this very panel and its peers. They are already
                // managed by Myotus, and feeding them back as obstacles makes placement oscillate.
                var panels = FloatingPanels.exclusionAreas(screen);
                var failed = FAILED_VIEWER_AREAS.get(screen);
                for (var entry : RECIPE_VIEWER_AREAS.entrySet()) {
                    if (failed != null && failed.get(entry.getKey()) == entry.getValue()) continue;
                    boolean hostViewer = !"emi".equals(entry.getKey());
                    try {
                        for (var area : entry.getValue().apply(screen)) {
                            if (panelArea(panels, area)) continue;
                            RTMachineAreas.add(areas, area);
                            if (hostViewer) RTMachineAreas.add(dockAreas, area);
                        }
                    } catch (RuntimeException | LinkageError error) {
                        FAILED_VIEWER_AREAS.computeIfAbsent(screen, key -> new HashMap<>())
                                .put(entry.getKey(), entry.getValue());
                        LOGGER.warn("Could not read {}'s exclusions for {}", entry.getKey(),
                                screen.getClass().getName(), error);
                    }
                }
            } finally {
                collectingAreas = false;
            }
        }
        updateDock(dockAreas, areas);
        return List.copyOf(areas);
    }

    private void updateDock(Set<PanelRect> dockAreas, Set<PanelRect> areas) {
        List<PanelRect> moved = List.of();
        int total = 0, later = 0;
        boolean seenSelf = false;
        boolean draggingTab = tabs.usingTabPosition() && isDragging();
        if (!tabs.minimized() || draggingTab) {
            for (var other : RTClientState.sessions(screen.getMenu())) {
                if (other == session) {
                    seenSelf = true;
                    continue;
                }
                var peer = get(screen, other);
                if (peer == null) continue;
                if (draggingTab && peer.isVisible()) areas.add(peer.bounds());
                if (peer.tabs.minimized()) {
                    if (peer.isVisible() && peer.tabs.preferredTab() != null) {
                        if (moved.isEmpty()) moved = new ArrayList<>();
                        moved.add(peer.tabs.preferredTab());
                        continue;
                    }
                    total++;
                    if (seenSelf) later++;
                }
            }
        }
        // Avoid walking large machine inventories each frame when every terminal is open.
        if (placement != null && total == 0 && moved.isEmpty() && !tabs.hasReservations()) return;
        if (tabs.updateDock(dockEdge(dockAreas), total, later, moved)) requestLayout();
    }

    private RTTabPlacement.Edge dockEdge(Set<PanelRect> areas) {
        var host = RTFloatingPanel.hostArea(screen);
        var viewport = new PanelRect(0, 0, screen.width, screen.height);
        for (var child : screen.children()) {
            if (child instanceof AbstractWidget w && w.visible && w.getWidth() > 0 && w.getHeight() > 0) {
                var rect = new PanelRect(w.getX(), w.getY(), w.getWidth(), w.getHeight());
                if (!host.contains(rect) && viewport.intersects(rect)) areas.add(rect);
            }
        }
        int left = host.x(), top = Integer.MAX_VALUE;
        for (var slot : screen.getMenu().slots) {
            // Some machine menus park invisible container slots at the background origin.
            if (slot.x == 0 && slot.y == 0) continue;
            int x = host.x() + slot.x, y = host.y() + slot.y;
            if (x >= host.x() || x > left || x == left && y >= top) continue;
            if (x + 16 <= 0 || y + 16 <= 0 || x >= screen.width || y >= screen.height || !slot.isActive()) continue;
            left = x;
            top = y;
        }
        if (left < host.x()) {
            int frameLeft = left - 8;
            int frameTop = Math.max(host.y(), top - 18);
            areas.add(new PanelRect(frameLeft, frameTop, host.x() - frameLeft, Math.max(18, top + 17 - frameTop)));
        }
        return RTTabPlacement.Edge.resolve(host, areas);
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
        Arrays.fill(displayed, null);
        boolean compact = tabs.minimized() || isCollapsed() || bounds().width() == RTTabPlacement.WIDTH;
        // A tight viewport can temporarily use the tab without changing the saved minimized state.
        if (compact != tabs.usingTabPosition()) usePositionKey(compact);
        if (!isVisible() || compact) {
            if (isDragging()) tabDragPending = true;
            deactivateLayout();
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
        deactivateLayout();
        RTTabIcon.draw(graphics, bounds(), session.cableColor, false);
    }

    @Override
    protected List<Component> tooltip(int x, int y) {
        return placement == null ? List.of() : tooltip;
    }

    final void draw(RTOverlayGraphics graphics, int mouseX, int mouseY, float partialTick) {
        if (RTClientState.ownerOf(session) != screen.getMenu()) return;
        if (placement == null || tabs.minimized()) {
            deactivateLayout();
            RTTabIcon.draw(graphics, bounds(), session.cableColor, bounds().contains(mouseX, mouseY));
            return;
        }
        session.setStorageVisible(true);
        session.setPaused(!toolbar.popupOpen() && !isEditing() && shiftDown());
        var b = placement.body();
        var hiding = placement.minimizeButton();
        hoveredCell = -1;
        boolean resizing = resize.active();
        if (resizing) mouseX = mouseY = -1000;
        graphics.background(b);
        initializeExternalSearch();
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
        var status = session.crafting();
        var button = placement.craftingTab();
        graphics.drawButton(statusButton, x, y);
        graphics.statusContents(button, status.busy());
        graphics.field(search, x, y, partialTick);
    }

    private void drawStorage(RTOverlayGraphics graphics, int x, int y) {
        int hovered = hoveredCell = cellAt(x, y);
        style.grid(graphics, placement);
        graphics.scrollbar(scrollbar, x, y);
        var view = session.preferences.sort.getSortDisplay();
        int cells = placement.columns() * placement.rows();
        if (displayed.length != cells) displayed = new RTEntry[cells];
        for (int index = 0; index < cells; ++index) {
            PanelRect cell = placement.cell(index);
            int iconX = cell.x() + 1;
            int iconY = cell.y() + 1;
            if (index == hovered) graphics.fill(new PanelRect(iconX, iconY, 16, 16), style.selection);
            RTEntry entry = displayed[index] = visibleEntry(index);
            if (entry != null) {
                graphics.keyIcon(entry, iconX, iconY);
                if (RTInventoryClicks.craftOnLeftClick(entry, view)) {
                    graphics.smallRight("+", cell.right() - 1, cell.bottom() - 7);
                } else if (entry.amount() > 0) {
                    if (entry.craftable()) graphics.craftable(iconX, iconY);
                    graphics.smallRight(entry.key().formatAmount(entry.amount(), AmountFormat.SLOT),
                            cell.right() - 1, cell.bottom() - 7);
                }
            }
        }
        RTEntry hoveredEntry = displayedEntry(hovered);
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
        if (tabs.usingTabPosition()) return altDown() && bounds().contains(x, y);
        return placement != null && !resize.active() && header().contains(x, y) && !toolbar.handlesInput(x, y)
                && !placement.craftingTab().contains(x, y) && !search.isMouseOver(x, y) && !placement.minimizeButton().contains(x, y);
    }

    private void minimize() {
        if (!tabs.minimized()) {
            tabs.minimize(true);
            usePositionKey(true);
            session.setMinimized(true);
        }
        deactivateLayout();
        requestLayout();
    }

    private void deactivateLayout() {
        hideStorage();
        resize.cancel();
        resizeFirst = -1;
        initialFocus = false;
        clearExternalOnOpen = false;
        craftingReturnQuery = null;
        toolbar.closePopup();
        unfocus();
        placement = null;
    }

    private void hideStorage() {
        if (!session.setStorageVisible(false)) return;
        restoredScroll = Math.max(restoredScroll, scrollbar.getCurrentScroll());
        scrollbar.setCurrentScroll(0);
        hoveredCell = -1;
        tooltip = List.of();
        Arrays.fill(displayed, null);
    }

    private void expand() {
        if (tabs.needsSpace()) {
            // On narrow screens let the requested grid take the place of an expanded sibling.
            var peer = find(screen, panel -> panel != this && panel.isVisible() && panel.placement != null);
            if (peer != null) peer.minimize();
        }
        if (tabs.minimized()) {
            tabs.minimize(false);
            usePositionKey(false);
            session.setMinimized(false);
        }
        requestLayout();
    }

    @Override
    protected void mouseDown(double x, double y, int button) {
        if (RTClientState.ownerOf(session) != screen.getMenu() || resize.active() || isDragging()) return;
        if (placement == null || tabs.minimized()) {
            if (button == GLFW.GLFW_MOUSE_BUTTON_LEFT) expand();
            else if (button == GLFW.GLFW_MOUSE_BUTTON_MIDDLE && altDown() && tabs.usingTabPosition()) resetPosition();
            return;
        }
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
            minimize();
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
        boolean shift = shiftDown();
        session.setPaused(shift);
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
            session.send(RTAction.DRAIN, -1);
            return;
        }
        // A repo delta can reorder the grid between rendering and mouse-down. Send the serial
        // the player saw, never the new occupant of the same cell.
        var entry = displayedEntry(index);
        boolean hasCarried = !carried.isEmpty();
        boolean nonItem = entry != null && entry.stack().isEmpty();
        if (hasCarried && !nonItem) {
            if (left || right) session.send(left ? RTAction.PUT_ALL : RTAction.PUT_ONE, -1);
            return;
        }
        if (entry == null) return;

        var view = session.preferences.sort.getSortDisplay();
        if (nonItem) {
            if (!hasCarried && RTInventoryClicks.requestsCrafting(entry, view, button, shift)) {
                openCrafting(RTAction.OPEN_CRAFT_AMOUNT, entry.id());
            } else if (left && entry.amount() > 0) {
                boolean toPlayer = shift && !hasCarried && entry.key() instanceof AEFluidKey;
                session.send(toPlayer ? RTAction.QUICK_TAKE : RTAction.FILL, entry.id());
            }
            return;
        }

        var action = RTInventoryClicks.itemAction(entry, view, button, shift, session.supportsTakeOrCraft);
        if (action == RTAction.OPEN_CRAFT_AMOUNT || action == RTAction.TAKE_OR_CRAFT) {
            // Either request may replace the machine screen. Preserve its state before sending.
            openCrafting(action, entry.id());
        } else if (action != null) {
            session.send(action, entry.id());
        }
    }

    @Override
    protected void mouseDrag(double x, double y, int button) {
        if (placement == null || button != GLFW.GLFW_MOUSE_BUTTON_LEFT) return;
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
        if (placement == null || resize.active() || vertical == 0) return;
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
        else {
            RTClientState.select(session);
            var previous = find(screen, other -> other != this && other.search.isFocused());
            if (previous != null) previous.unfocus();
            if (screen.getFocused() == search) screen.setFocused(null);
        }
    }

    private void unfocus() {
        if (screen.getFocused() == search) screen.setFocused(null);
        search.setFocused(false);
    }

    static EditBox editing(Screen screen) {
        var panel = find(screen, p -> p.isVisible() && p.isEditing());
        return panel == null ? null : panel.search;
    }

    static boolean capturingPointer(Screen screen) {
        return find(screen, panel -> panel.resize.active() || panel.isDragging()) != null;
    }

    static boolean dismissInitialSearch(Screen screen, int key) {
        if (key != GLFW.GLFW_KEY_ESCAPE) return false;
        var panel = find(screen, p -> !p.isFocused() && screen.getFocused() == p.search && p.isEditing());
        if (panel == null) return false;
        // Screen handles Escape before it consults its focused widget.
        panel.unfocus();
        return true;
    }

    private boolean isEditing() {
        return isVisible() && !isCollapsed() && !tabs.minimized() && placement != null
                && !toolbar.popupOpen() && search.isFocused();
    }

    @Override
    protected boolean keyPressed(int key, int scan, int modifiers) {
        if (resize.active()) return true;
        if (key == GLFW.GLFW_KEY_ESCAPE && toolbar.closePopup()) return true;
        if (!isEditing() || isModifierKey(key)) return false;
        if (key == GLFW.GLFW_KEY_ESCAPE) unfocus();
        else pressKey(search, key, scan, modifiers);
        return true;
    }

    private static boolean isModifierKey(int key) {
        return key == GLFW.GLFW_KEY_LEFT_SHIFT || key == GLFW.GLFW_KEY_RIGHT_SHIFT
                || key == GLFW.GLFW_KEY_LEFT_CONTROL || key == GLFW.GLFW_KEY_RIGHT_CONTROL
                || key == GLFW.GLFW_KEY_LEFT_ALT || key == GLFW.GLFW_KEY_RIGHT_ALT
                || key == GLFW.GLFW_KEY_LEFT_SUPER || key == GLFW.GLFW_KEY_RIGHT_SUPER;
    }

    @Override
    protected boolean charTyped(int codePoint, int modifiers) {
        if (!isEditing()) return false;
        typeCharacter(search, codePoint, modifiers);
        return true;
    }

    abstract boolean shiftDown();
    abstract boolean altDown();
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

    private RTEntry displayedEntry(int cell) {
        return session.storageReady() && cell >= 0 && cell < displayed.length ? displayed[cell] : null;
    }

    private RTEntry visibleEntry(int cell) {
        if (cell < 0) {
            return null;
        }
        filter();
        int position = scrollbar.getCurrentScroll() * placement.columns() + cell;
        return position < filteredSize ? session.entry(position) : null;
    }

    private int maxTopRow() {
        int columns = placement.columns();
        return Math.max(0, (filteredSize + columns - 1) / columns - placement.rows());
    }

    private void filter() {
        long revision = session.revision();
        if (filteredRevision != revision) {
            filteredSize = session.filter(search.getValue());
            filteredRevision = session.revision();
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
