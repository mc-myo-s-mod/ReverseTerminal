package me.myogoo.reverseterminal.client;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

import me.myogoo.myotus.api.client.PanelPlacement;
import me.myogoo.myotus.api.client.PanelRect;
import me.myogoo.reverseterminal.client.RTTabPlacement.Edge;

import static org.junit.jupiter.api.Assertions.*;

class RTTabPlacementTest {
    private static final PanelRect VIEWPORT = new PanelRect(0, 0, 480, 270);
    private static final PanelRect HOST = new PanelRect(152, 51, 176, 168);
    private static final Edge CORNER = new Edge(152, 51);

    @Test
    void hostWithoutLeftAttachmentsDocksAtTopLeftCorner() {
        var rightUpgrades = new PanelRect(HOST.right(), HOST.y() + 6, 22, 90);
        var lowerLeftTab = new PanelRect(HOST.x() - 26, HOST.y() + 137, 26, 26);
        assertEquals(CORNER, Edge.resolve(HOST, List.of()));
        assertEquals(CORNER, Edge.resolve(HOST, List.of(rightUpgrades, lowerLeftTab)));
    }

    @Test
    void leftMachineTabsAnchorAtTopOfLeftmostColumnInsteadOfGap() {
        var tabs = List.of(
                new PanelRect(126, 57, 26, 26),
                new PanelRect(126, 85, 26, 26),
                new PanelRect(126, 113, 26, 36),
                new PanelRect(126, 186, 26, 26));
        var edge = Edge.resolve(HOST, tabs);
        assertEquals(new Edge(125, 57), edge);
        var obstacles = new ArrayList<>(tabs);
        var first = RTTabPlacement.dock(new PanelPlacement.Context(VIEWPORT, HOST, obstacles), edge).orElseThrow();
        assertEquals(new PanelRect(105, 57, 20, 20), first);
        obstacles.add(first);
        var second = RTTabPlacement.dock(new PanelPlacement.Context(VIEWPORT, HOST, obstacles), edge).orElseThrow();
        assertEquals(new PanelRect(105, 78, 20, 20), second);
    }

    @Test
    void chainedLeftAttachmentsShiftPastBothWhileIgnoringViewportChrome() {
        var topBar = new PanelRect(0, 0, VIEWPORT.width(), 18);
        var sidebar = new PanelRect(0, 0, 20, 120);
        var panel = new PanelRect(126, 57, 26, 80);
        var subTab = new PanelRect(106, 60, 20, 20);
        assertEquals(new Edge(105, 60), Edge.resolve(HOST, List.of(topBar, sidebar, panel, subTab)));
    }

    @Test
    void sixColoredTabsFitFlushWithTheInventoryWithoutSharingAHitPixel() {
        var occupied = new ArrayList<PanelRect>();
        for (int face = 0; face < 6; face++) {
            var context = new PanelPlacement.Context(VIEWPORT, HOST, occupied);
            var tab = RTTabPlacement.dock(context, CORNER).orElseThrow();
            assertEquals(HOST.x(), tab.right());
            assertEquals(HOST.y() + 21 * face, tab.y());
            assertEquals(20, tab.width());
            assertEquals(20, tab.height());
            assertFalse(tab.contains(HOST.x(), tab.y()));
            assertTrue(context.fits(tab));
            occupied.add(tab);
        }
    }

    @Test
    void stackFollowsTheLeftEdgeInAttachmentOrderAndSkipsObstacles() {
        var obstacles = new ArrayList<PanelRect>();
        obstacles.add(new PanelRect(123, 72, 27, 20));
        for (int top : List.of(51, 93, 114, 135, 156, 177)) {
            var context = new PanelPlacement.Context(VIEWPORT, HOST, obstacles);
            var tab = RTTabPlacement.dock(context, CORNER).orElseThrow();
            assertEquals(new PanelRect(132, top, 20, 20), tab);
            assertTrue(context.fits(tab));
            obstacles.add(tab);
        }
    }

    @Test
    void minimizeIgnoresSavedGridOffsetAndExpandRestoresIt() {
        var tabs = new RTTabPlacement(RTPanelLayout.grid(RTPanelConfig.DEFAULT, null));
        var context = new PanelPlacement.Context(VIEWPORT, HOST, List.of());
        assertTrue(tabs.updateDock(CORNER, 0, 0, List.of()));
        assertFalse(tabs.updateDock(CORNER, 0, 0, List.of()));
        var grid = tabs.restore(context, 335, 31).orElseThrow();
        tabs.minimize(true);
        assertTrue(tabs.restore(context, 335, 31).isEmpty());
        assertEquals(new PanelRect(132, 51, 20, 20), tabs.place(context).orElseThrow());
        assertFalse(tabs.needsSpace());
        tabs.minimize(false);
        assertEquals(grid, tabs.restore(context, 335, 31).orElseThrow());
    }

    @Test
    void narrowScreenAutoCollapsesAndReflowsWhenRoomReturns() {
        var host = new PanelRect(34, 8, 176, 166);
        var tabs = new RTTabPlacement(RTPanelLayout.grid(RTPanelConfig.DEFAULT, null));
        tabs.updateDock(new Edge(34, 8), 0, 0, List.of());
        var tight = new PanelPlacement.Context(new PanelRect(0, 0, 244, 182), host, List.of());
        assertEquals(new PanelRect(14, 8, 20, 20), tabs.place(tight).orElseThrow());
        assertFalse(tabs.minimized());
        assertTrue(tabs.needsSpace());
        assertTrue(tabs.place(new PanelPlacement.Context(VIEWPORT, host, List.of())).orElseThrow().width() > RTTabPlacement.WIDTH);
    }

    @Test
    void earlierExpandedGridReservesTheRealDockBesideExternalMachineControls() {
        var tabs = new RTTabPlacement(RTPanelLayout.grid(new RTPanelConfig(true, RTPanelConfig.MIN_COLUMNS, 3, 9, 3), null));
        var controls = new PanelRect(132, 51, 20, 28);
        var edge = Edge.resolve(HOST, List.of(controls));
        var context = new PanelPlacement.Context(VIEWPORT, HOST, List.of(controls));
        var dock = RTTabPlacement.dock(context, edge).orElseThrow();
        assertEquals(new PanelRect(111, 51, 20, 20), dock);
        tabs.updateDock(edge, 1, 1, List.of());
        var expanded = tabs.place(context).orElseThrow();
        assertFalse(expanded.intersects(dock));
        assertTrue(tabs.restore(context, 20, 51).stream().noneMatch(dock::intersects));
        var second = new PanelPlacement.Context(VIEWPORT, HOST, List.of(controls, expanded));
        assertEquals(dock, RTTabPlacement.dock(second, edge).orElseThrow());
    }

    @Test
    void tabPositionUsesTheFullScreenClassAndSeparatesAdditionalRoutes() {
        class ChestScreen {}
        String key = RTTabPlacement.screenKey(ChestScreen.class, 1, k -> false);
        assertEquals(ChestScreen.class.getName(), key);
        assertEquals(key, RTTabPlacement.screenKey(ChestScreen.class, 5, k -> false));
        assertEquals(key, RTTabPlacement.screenKey(ChestScreen.class, 6, k -> false));
        assertNotEquals(key, RTTabPlacement.screenKey(Object.class, 1, k -> false));
        assertNotEquals(key, RTTabPlacement.screenKey(ChestScreen.class, 1, key::equals));
        assertNotEquals(RTTabPlacement.screenKey(ChestScreen.class, 1, key::equals),
                RTTabPlacement.screenKey(ChestScreen.class, 2, key::equals));
    }

    @Test
    void movedTabYieldsToTheOnlyGridSpaceAndReturnsWhenRoomIsAvailable() {
        var grid = RTPanelLayout.grid(RTPanelConfig.DEFAULT, null);
        var tabs = new RTTabPlacement(grid);
        var host = new PanelRect(46, 0, 176, 166);
        var viewport = new PanelRect(0, 0, 350, 166);
        var edge = new Edge(host.x(), host.y());
        var moved = new PanelRect(280, 73, 20, 20);
        var context = new PanelPlacement.Context(viewport, host, List.of());
        assertTrue(grid.place(new PanelPlacement.Context(viewport, host, List.of(moved))).isEmpty());
        tabs.updateDock(edge, 0, 0, List.of(moved));
        assertTrue(tabs.hasReservations());
        var expanded = tabs.place(context).orElseThrow();
        assertTrue(expanded.width() > RTTabPlacement.WIDTH);
        assertTrue(expanded.intersects(moved));

        var peer = new RTTabPlacement(grid);
        peer.updateDock(edge, 0, 0, List.of());
        peer.minimize(true);
        peer.useTabPosition(true);
        peer.restore(context, moved.x(), moved.y());
        var stacked = new PanelPlacement.Context(viewport, host, List.of(expanded));
        assertEquals(new PanelRect(26, 0, 20, 20), peer.place(stacked).orElseThrow());
        var wide = new PanelPlacement.Context(VIEWPORT, host, List.of());
        var reflowed = tabs.place(wide).orElseThrow();
        assertTrue(reflowed.width() > RTTabPlacement.WIDTH);
        assertFalse(reflowed.intersects(moved));
        peer.restore(wide, moved.x(), moved.y());
        assertEquals(moved, peer.place(new PanelPlacement.Context(VIEWPORT, host, List.of(reflowed))).orElseThrow());
    }

    @Test
    void manualPositionMovesOnlyTheTabAndResetReturnsToTheDock() {
        var tabs = new RTTabPlacement(RTPanelLayout.grid(RTPanelConfig.DEFAULT, null));
        var context = new PanelPlacement.Context(VIEWPORT, HOST, List.of());
        tabs.updateDock(CORNER, 0, 0, List.of());
        var grid = tabs.restore(context, 335, 31).orElseThrow();
        tabs.minimize(true);
        tabs.useTabPosition(true);
        var saved = new PanelRect(385, 203, 20, 20);
        assertTrue(tabs.restore(context, saved.x(), saved.y()).isEmpty());
        assertEquals(saved, tabs.place(context).orElseThrow());
        assertEquals(saved, tabs.preferredTab());
        assertFalse(tabs.needsSpace());

        // Myotus omits restore after a reset or an out-of-view origin.
        assertEquals(new PanelRect(132, 51, 20, 20), tabs.place(context).orElseThrow());
        assertNull(tabs.preferredTab());
        tabs.minimize(false);
        tabs.useTabPosition(false);
        assertEquals(grid, tabs.restore(context, 335, 31).orElseThrow());
    }

    @Test
    void tabFallsBackAroundTheHostControlsAndPeersWithoutForgettingItsPreference() {
        var tabs = new RTTabPlacement(RTPanelLayout.grid(RTPanelConfig.DEFAULT, null));
        tabs.updateDock(CORNER, 0, 0, List.of());
        tabs.minimize(true);
        tabs.useTabPosition(true);
        var context = new PanelPlacement.Context(VIEWPORT, HOST, List.of());
        var dock = new PanelRect(132, 51, 20, 20);
        for (var blocked : List.of(HOST, new PanelRect(470, 43, 20, 20), new PanelRect(53, 265, 20, 20))) {
            tabs.restore(context, blocked.x(), blocked.y());
            assertEquals(dock, tabs.place(context).orElseThrow());
            assertNull(tabs.preferredTab());
        }
        var saved = new PanelRect(68, 40, 20, 20);
        var obstacle = new PanelPlacement.Context(VIEWPORT, HOST, List.of(saved));
        tabs.restore(obstacle, saved.x(), saved.y());
        assertEquals(dock, tabs.place(obstacle).orElseThrow());
        assertNull(tabs.preferredTab());

        // Restore sees only machine controls. Automatic placement also sees earlier panels.
        tabs.restore(context, saved.x(), saved.y());
        assertEquals(dock, tabs.place(obstacle).orElseThrow());
        tabs.restore(context, saved.x(), saved.y());
        assertEquals(saved, tabs.place(context).orElseThrow());
    }

    @Test
    void movingATemporarilyCollapsedTabDoesNotKeepTheGridClosed() {
        var tabs = new RTTabPlacement(RTPanelLayout.grid(RTPanelConfig.DEFAULT, null));
        var host = new PanelRect(34, 8, 176, 166);
        var tight = new PanelPlacement.Context(new PanelRect(0, 0, 244, 182), host, List.of());
        tabs.updateDock(new Edge(34, 8), 0, 0, List.of());
        tabs.useTabPosition(true);
        tabs.restore(tight, 222, 98);
        assertEquals(new PanelRect(222, 98, 20, 20), tabs.place(tight).orElseThrow());
        assertFalse(tabs.minimized());
        assertTrue(tabs.needsSpace());
        var wide = new PanelPlacement.Context(VIEWPORT, HOST, List.of());
        tabs.restore(wide, 350, 98);
        assertTrue(tabs.place(wide).orElseThrow().width() > RTTabPlacement.WIDTH);
        assertNull(tabs.preferredTab());
    }

    @Test
    void dockNeverLeavesTheViewportOrCoversAnInventory() {
        var edgeHost = new PanelRect(8, 51, 176, 168);
        var edge = new Edge(8, 51);
        var crowded = new PanelPlacement.Context(VIEWPORT, edgeHost, List.of());
        var tab = RTTabPlacement.dock(crowded, edge).orElseThrow();
        assertTrue(crowded.fits(tab));
        assertTrue(tab.x() >= edgeHost.right());
        var blocked = new PanelPlacement.Context(VIEWPORT, VIEWPORT, List.of());
        assertTrue(RTTabPlacement.dock(blocked, new Edge(0, 0)).isEmpty());
    }
}
