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
    void normalAndSteppedInventoriesUseTheStartOfTheirLeftmostColumn() {
        assertEquals(CORNER, Edge.inventory(HOST, 160, 69));
        assertEquals(new Edge(152, 117), Edge.inventory(HOST, 160, 135));
        assertEquals(new Edge(114, 117), Edge.inventory(HOST, 122, 135));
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
    void earlierExpandedGridReservesTheRealDockBelowExternalMachineControls() {
        var tabs = new RTTabPlacement(RTPanelLayout.grid(new RTPanelConfig(true, RTPanelConfig.MIN_COLUMNS, 3, 9, 3), null));
        var controls = new PanelRect(132, 51, 20, 28);
        var context = new PanelPlacement.Context(VIEWPORT, HOST, List.of(controls));
        var dock = RTTabPlacement.dock(context, CORNER).orElseThrow();
        assertEquals(80, dock.y());
        tabs.updateDock(CORNER, 1, 1);
        var expanded = tabs.place(context).orElseThrow();
        assertFalse(expanded.intersects(dock));
        assertTrue(tabs.restore(context, 20, 80).stream().noneMatch(dock::intersects));
        var second = new PanelPlacement.Context(VIEWPORT, HOST, List.of(controls, expanded));
        assertEquals(dock, RTTabPlacement.dock(second, CORNER).orElseThrow());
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
