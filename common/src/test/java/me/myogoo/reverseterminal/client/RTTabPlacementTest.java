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
        assertTrue(tabs.updateDock(CORNER, 0, 0));
        assertFalse(tabs.updateDock(CORNER, 0, 0));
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
        tabs.updateDock(new Edge(34, 8), 0, 0);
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
        tabs.updateDock(edge, 1, 1);
        var expanded = tabs.place(context).orElseThrow();
        assertFalse(expanded.intersects(dock));
        assertTrue(tabs.restore(context, 20, 51).stream().noneMatch(dock::intersects));
        var second = new PanelPlacement.Context(VIEWPORT, HOST, List.of(controls, expanded));
        assertEquals(dock, RTTabPlacement.dock(second, edge).orElseThrow());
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
