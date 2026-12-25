package me.myogoo.reverseterminal.client;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.Test;

import me.myogoo.myotus.api.client.PanelPlacement;
import me.myogoo.myotus.api.client.PanelRect;
import me.myogoo.reverseterminal.client.RTPanelLayout.Placement;

final class RTPanelLayoutTest {
    private static final PanelPlacement GRID = RTPanelLayout.grid(RTPanelConfig.DEFAULT, null);

    private static PanelPlacement.Context context(int w, int h, PanelRect host, PanelRect... obstacles) {
        return new PanelPlacement.Context(new PanelRect(0, 0, w, h), host, List.of(obstacles));
    }

    @Test
    void equalSpacePrefersTheLeftAlignedWithTheMachine() {
        var host = new PanelRect(162, 47, 176, 166);
        var bounds = GRID.place(context(500, 260, host)).orElseThrow();
        assertEquals(host.x() - 5, bounds.right());
        assertEquals(host.y(), bounds.y());
        assertEquals(6, Placement.in(bounds).columns());
        assertEquals(8, Placement.in(bounds).rows());
    }

    @Test
    void expandedTabsMoveThePanelToTheLargestFreeSide() {
        var host = new PanelRect(162, 47, 176, 166);
        var tab = new PanelRect(15, 38, 147, 180);
        var space = context(500, 260, host, tab);
        var bounds = GRID.place(space).orElseThrow();
        assertEquals(host.right() + 5, bounds.x());
        assertTrue(space.fits(bounds));
    }

    @Test
    void largerTopAndBottomBeatNarrowSidesAndTieBreakInOrder() {
        var host = new PanelRect(105, 180, 220, 110);
        var space = context(430, 470, host);
        var top = GRID.place(space).orElseThrow();
        assertEquals(host.y() - 5, top.bottom());
        assertEquals(9, Placement.in(top).columns());
        var bottom = GRID.place(context(430, 470, host, top)).orElseThrow();
        assertEquals(host.bottom() + 5, bottom.y());
    }

    @Test
    void sidebarObstacleOrderDoesNotChangePlacement() {
        var host = new PanelRect(152, 51, 176, 166);
        var top = new PanelRect(126, 53, 26, 46);
        var bottom = new PanelRect(126, 188, 26, 27);
        var right = new PanelRect(328, 0, 152, 270);
        var space = context(480, 270, host, top, bottom, right);
        var bounds = GRID.place(space).orElseThrow();
        assertTrue(space.fits(bounds));
        assertTrue(bounds.right() <= host.x());
        assertEquals(bounds, GRID.place(context(480, 270, host, right, bottom, top)).orElseThrow());
    }

    @Test
    void shortGridReservesTheEntireBarOrMakesItScrollable() {
        var host = new PanelRect(152, 51, 176, 166);
        var panel = RTPanelLayout.grid(new RTPanelConfig(true, RTPanelConfig.MIN_COLUMNS, 3, 9, 3), null).place(context(480, 270, host)).orElseThrow();
        var grid = Placement.in(panel);
        assertEquals(3, grid.rows());
        assertEquals(RTToolbar.FULL_HEIGHT, grid.body().height());
        assertEquals(22, grid.body().x() + RTToolbarTypes.ANCHOR_X - panel.x());
        assertEquals(grid.columns() * 18 + 17 + RTClientPlatform.CONTENT_RIGHT_MARGIN, grid.body().width());
        int shortHeight = RTPanelLayout.CHROME + 3 * RTPanelLayout.CELL;
        var tight = context(480, shortHeight + 8, new PanelRect(152, 0, 176, shortHeight + 8));
        var reduced = GRID.place(tight).orElseThrow();
        assertEquals(shortHeight, reduced.height());
        assertTrue(Placement.in(reduced).body().height() < RTToolbar.FULL_HEIGHT);
        assertEquals(3, Placement.in(reduced).rows());
    }

    @Test
    void noRoomReturnsEmptyForMyotusToCollapseOrHide() {
        var host = new PanelRect(33, 7, 178, 141);
        var small = context(244, 155, host);
        assertTrue(GRID.place(small).isEmpty());
        var tab = PanelPlacement.fixed(RTTabPlacement.WIDTH, RTTabPlacement.HEIGHT);
        assertTrue(small.fits(tab.place(small).orElseThrow()));
        var none = context(178, 141, new PanelRect(0, 0, 178, 141));
        assertTrue(GRID.place(none).isEmpty());
        assertTrue(tab.place(none).isEmpty());
    }

    @Test
    void savedPositionCanShrinkButCannotCoverAnotherMachine() {
        var host = new PanelRect(180, 36, 176, 166);
        int height = 265;
        int x = 83 - (RTPanelConfig.MIN_COLUMNS - 3) * RTPanelLayout.CELL;
        var space = context(540, height, host);
        var saved = GRID.restore(space, x, 180).orElseThrow();
        assertEquals(x, saved.x());
        assertEquals(180, saved.y());
        assertEquals(3, Placement.in(saved).rows());
        assertEquals(RTPanelConfig.MIN_COLUMNS, Placement.in(saved).columns());
        assertTrue(GRID.restore(space, x + RTPanelLayout.CELL, 180).isEmpty());
        assertTrue(GRID.restore(context(540, height, host, saved), x, 180).isEmpty());
    }

    @Test
    void craftingTabAndMinimizeButtonStayInsideInteractiveBounds() {
        var space = context(650, 340, new PanelRect(232, 80, 176, 166));
        for (int columns : List.of(RTPanelConfig.MIN_COLUMNS, 5, 9)) {
            var bounds = RTPanelLayout.grid(RTPanelConfig.DEFAULT, new RTPanelSizes.Size(columns, 3))
                    .place(space).orElseThrow();
            var panel = Placement.in(bounds);
            var tab = panel.craftingTab();
            var minimize = panel.minimizeButton();
            assertTrue(bounds.contains(tab));
            assertTrue(panel.body().contains(minimize));
            assertFalse(tab.intersects(panel.cell(0)));
            assertFalse(minimize.intersects(panel.track()));
            var field = panel.searchField();
            assertTrue(panel.body().contains(field));
            assertTrue(field.width() > 0);
            assertFalse(field.intersects(tab));
            assertFalse(field.intersects(panel.moveGrip()));
            assertFalse(field.intersects(minimize));
            assertEquals(panel.body().x() + 5, tab.x());
            assertEquals(field.y() - 1, tab.y());
            assertEquals(field.bottom() + 1, tab.bottom());
            assertEquals(field.y(), minimize.y());
            assertEquals(field.bottom(), minimize.bottom());
            assertEquals(24, tab.width());
            assertEquals(RTOverlayGraphics.SHOW_MOVE_DOTS ? 1 : 3, field.x() - tab.right());
            assertFalse(tab.contains(tab.x() + 10, panel.body().y() - 1));
            int expectedMinimizeMargin = (RTOverlayGraphics.SHOW_MOVE_DOTS ? 6 : 5)
                    + RTClientPlatform.CONTENT_RIGHT_MARGIN + RTClientPlatform.MINIMIZE_RIGHT_MARGIN;
            assertEquals(expectedMinimizeMargin, panel.body().right() - minimize.right());
        }
    }

    @Test
    void gridCellsStayInsidePanelAcrossScreenSizes() {
        for (int width = 318; width <= 678; width += 40) {
            for (int height = 160; height <= 340; height += 20) {
                var host = new PanelRect((width - 176) / 2, (height - 166) / 2, 176, 166);
                var tab = new PanelRect(host.x() - 22, host.y() + 7, 22, 32);
                var space = context(width, height, host, tab);
                GRID.place(space).ifPresent(bounds -> {
                    assertTrue(space.fits(bounds));
                    var panel = Placement.in(bounds);
                    assertTrue(panel.columns() >= RTPanelConfig.MIN_COLUMNS && panel.columns() <= 9);
                    assertTrue(panel.rows() >= 3 && panel.rows() <= 8);
                    assertTrue(bounds.contains(panel.body()));
                    assertTrue(panel.body().contains(panel.track()));
                    for (int i = 0; i < panel.rows() * panel.columns(); i++) {
                        assertTrue(panel.body().contains(panel.cell(i)));
                        assertFalse(panel.cell(i).intersects(panel.track()));
                    }
                });
            }
        }
    }

    @Test
    void configuredHeightsReserveRoomForHeaderAndScrollTrack() {
        var space = context(640, 340, new PanelRect(232, 80, 176, 166));
        for (int rows : List.of(3, 4, 5, 6, 7, 8, 11)) {
            var config = new RTPanelConfig(true, RTPanelConfig.MIN_COLUMNS, 3, 9, rows);
            var panel = Placement.in(RTPanelLayout.grid(config, null).place(space).orElseThrow());
            assertEquals(9, panel.columns());
            assertEquals(rows, panel.rows());
            assertEquals(22, panel.cell(0).y() - panel.body().y());
            assertEquals(18 * rows, panel.track().height());
            assertEquals(4 + RTClientPlatform.CONTENT_RIGHT_MARGIN, panel.body().right() - panel.track().right());
            assertEquals(2, panel.track().x() - panel.cell(rows * 9 - 1).right());
            // A three-row limit can leave extra room for the full toolbar.
            assertTrue(panel.body().bottom() - panel.track().bottom() >= RTPanelLayout.FOOTER);
            assertEquals(RTPanelLayout.FOOTER, panel.resizeGrip().height());
            assertTrue(panel.body().contains(panel.resizeGrip()));
            assertFalse(panel.resizeGrip().intersects(panel.track()));
            assertEquals(9, panel.resizeGrip().height());
            assertEquals(10, panel.resizeGrip().width());
            assertEquals(panel.body().right(), panel.resizeGrip().right());
            assertEquals(panel.body().bottom(), panel.resizeGrip().bottom());
            assertFalse(panel.resizeGrip().intersects(RTOptionLayout.of(panel.body(), 20).box()));
            assertEquals(panel.cell(rows * 9 - 1).bottom(), panel.track().bottom());
            assertFalse(panel.cell(rows * 9 - 1).intersects(panel.track()));
        }
    }

    @Test
    void optionRowsAndScrollbarStayInsideTheGridAtEveryTerminalSize() {
        for (int columns = RTPanelConfig.MIN_COLUMNS; columns <= 9; columns++) {
            for (int rows = 3; rows <= 8; rows++) {
                int width = columns * 18 + 17 + RTClientPlatform.CONTENT_RIGHT_MARGIN;
                var body = new PanelRect(20, 13, width, rows * 18 + RTPanelLayout.CHROME);
                for (int count : List.of(0, 1, 2, 3, 7, 9, 30)) {
                    var popup = RTOptionLayout.of(body, count);
                    assertTrue(body.contains(popup.box()));
                    assertEquals(body.y() + RTOptionLayout.TOP, popup.box().y());
                    assertEquals(RTOptionLayout.SIDE_MARGIN, popup.box().x() - body.x());
                    assertEquals(popup.box().x() - body.x(), body.right() - popup.box().right());
                    assertTrue(popup.box().contains(popup.divider()));
                    assertEquals(count, popup.visible() + popup.maxScroll());
                    assertTrue(popup.visible() >= Math.min(count, 3));
                    assertTrue(popup.box().contains(popup.track()));
                    for (int i = 0; i < popup.visible(); i++) {
                        var row = popup.row(i);
                        assertTrue(popup.box().contains(row));
                        assertTrue(row.width() > RTOptionLayout.LABEL_OFFSET);
                        assertFalse(row.intersects(popup.divider()));
                        if (i > 0) assertFalse(row.intersects(popup.row(i - 1)));
                        if (popup.maxScroll() > 0) assertFalse(row.intersects(popup.track()));
                    }
                }
            }
        }
    }
}
