package me.myogoo.reverseterminal.client;

import java.util.List;

import org.junit.jupiter.api.Test;

import me.myogoo.myotus.api.client.PanelPlacement;
import me.myogoo.myotus.api.client.PanelRect;
import me.myogoo.reverseterminal.client.RTPanelLayout.Placement;
import me.myogoo.reverseterminal.client.RTPanelSizes.Size;

import static org.junit.jupiter.api.Assertions.*;

class RTPanelResizeTest {
    private static final PanelRect HOST = new PanelRect(232, 75, 176, 166);
    private static final PanelPlacement.Context SCREEN = screen(640, 350);

    private static PanelPlacement.Context screen(int width, int height, PanelRect... obstacles) {
        return new PanelPlacement.Context(new PanelRect(0, 0, width, height), HOST, List.of(obstacles));
    }

    private static RTPanelResizeController controller(Size preferred) {
        return new RTPanelResizeController(RTPanelConfig.DEFAULT, preferred);
    }

    private static void check(PanelRect bounds, int x, int y, int columns, int rows) {
        var grid = Placement.in(bounds);
        assertEquals(x, bounds.x());
        assertEquals(y, bounds.y());
        assertEquals(columns, grid.columns());
        assertEquals(rows, grid.rows());
        assertTrue(bounds.contains(grid.resizeGrip()));
        assertFalse(grid.resizeGrip().intersects(grid.track()));
        assertFalse(grid.resizeGrip().intersects(grid.cell(columns * rows - 1)));
        assertFalse(grid.resizeGrip().intersects(RTOptionLayout.of(grid.body(), 20).track()));
    }

    @Test
    void onlySlotStepsRelayoutAndBothPlacementPathsStayPinned() {
        var resize = controller(null);
        var original = resize.place(SCREEN).orElseThrow();
        assertEquals(RTPanelLayout.grid(RTPanelConfig.DEFAULT, null).place(SCREEN).orElseThrow(), original);
        resize.begin(original, 200, 180);
        assertFalse(resize.dragTo(193, 185));
        assertTrue(resize.dragTo(182, 180));
        assertFalse(resize.dragTo(181, 180));
        check(resize.place(SCREEN).orElseThrow(), original.x(), original.y(), 8, 8);
        assertTrue(resize.dragTo(-500, -500));
        check(resize.restore(SCREEN, 420, 25).orElseThrow(), original.x(), original.y(), RTPanelConfig.MIN_COLUMNS, 3);
        assertEquals(new Size(RTPanelConfig.MIN_COLUMNS, 3), resize.finish());
        check(resize.place(SCREEN).orElseThrow(), original.x(), original.y(), RTPanelConfig.MIN_COLUMNS, 3);
        resize.reset();
        assertEquals(original, resize.place(SCREEN).orElseThrow());
    }

    @Test
    void growthStopsAtContainerButContinuesVertically() {
        var resize = controller(new Size(4, 3));
        var start = resize.restore(SCREEN, 97, 70).orElseThrow();
        resize.begin(start, 0, 0);
        assertTrue(resize.dragTo(500, 0));
        check(resize.place(SCREEN).orElseThrow(), 97, 70, 5, 3);
        assertTrue(resize.dragTo(500, 500));
        check(resize.restore(SCREEN, 97, 70).orElseThrow(), 97, 70, 5, 8);
        assertEquals(new Size(5, 8), resize.finish());
        check(resize.restore(SCREEN, 420, 25).orElseThrow(), 420, 25, 5, 8);
    }

    @Test
    void preservesLastValidAxisWhenATabOrViewportBlocksTheOther() {
        var resize = controller(new Size(RTPanelConfig.MIN_COLUMNS, 3));
        var area = screen(597, 260, new PanelRect(552, 175, 40, 50));
        var start = resize.restore(area, 420, 90).orElseThrow();
        resize.begin(start, 0, 0);
        assertTrue(resize.dragTo(0, 150));
        assertTrue(resize.dragTo(150, 150));
        check(resize.place(area).orElseThrow(), 420, 90, 5, 7);
        assertTrue(resize.dragTo(150, 0));
        check(resize.place(area).orElseThrow(), 420, 90, 7, 3);
        resize.cancel();
        assertNull(resize.finish());
        check(resize.restore(area, 420, 90).orElseThrow(), 420, 90, RTPanelConfig.MIN_COLUMNS, 3);
    }

    @Test
    void disappearingSpaceNeverMovesAnActiveResizeAcrossTheHost() {
        var resize = controller(null);
        var start = resize.place(SCREEN).orElseThrow();
        resize.begin(start, 0, 0);
        var blocked = screen(640, 350, start);
        assertTrue(resize.place(blocked).isEmpty());
        assertTrue(resize.restore(blocked, 425, 70).isEmpty());
        resize.cancel();
        assertTrue(resize.place(blocked).orElseThrow().x() >= HOST.right());
    }

    @Test
    void temporaryClampsAreNotPreferencesEvenAfterAnUnrelatedAxisChange() {
        var resize = controller(new Size(8, 7));
        var small = screen(555, 220);
        check(resize.restore(small, 420, 90).orElseThrow(), 420, 90, 5, 5);
        check(resize.restore(SCREEN, 420, 90).orElseThrow(), 420, 90, 8, 7);
        assertTrue(resize.configure(new RTPanelConfig(true, RTPanelConfig.MIN_COLUMNS, 3, 9, 3)));
        var shortPanel = resize.restore(SCREEN, 420, 90).orElseThrow();
        check(shortPanel, 420, 90, 8, 3);
        resize.begin(shortPanel, 0, 0);
        assertFalse(resize.dragTo(0, 300));
        assertNull(resize.finish());
        resize.begin(shortPanel, 0, 0);
        assertTrue(resize.dragTo(-36, 0));
        assertEquals(new Size(6, 7), resize.finish());
        resize.configure(RTPanelConfig.DEFAULT);
        check(resize.restore(SCREEN, 420, 90).orElseThrow(), 420, 90, 6, 7);
    }

    @Test
    void disablingResizePreservesConfiguredRowsAndRespectsScreenSpace() {
        var resize = new RTPanelResizeController(new RTPanelConfig(true, 4, 5, 6, 6), null);
        var start = resize.restore(SCREEN, 420, 80).orElseThrow();
        check(start, 420, 80, 6, 6);
        resize.begin(start, 0, 0);
        assertTrue(resize.dragTo(-1000, -1000));
        check(resize.place(SCREEN).orElseThrow(), 420, 80, 4, 5);
        resize.configure(new RTPanelConfig(false, 4, 5, 6, 6));
        assertFalse(resize.active());
        var fixed = resize.restore(SCREEN, 420, 80).orElseThrow();
        check(fixed, 420, 80, 6, 6);
        resize.begin(fixed, 0, 0);
        assertFalse(resize.active());
        assertTrue(resize.restore(screen(520, 350), 420, 80).isEmpty());
    }

    @Test
    void customHeightAppliesToAutoPlacementResizeAndReopen() {
        var config = new RTPanelConfig(true, 4, 5, 9, 11);
        var resize = new RTPanelResizeController(config, null);
        var auto = resize.place(SCREEN).orElseThrow();
        assertEquals(11, Placement.in(auto).rows());
        resize.begin(auto, 0, 0);
        assertFalse(resize.configure(config));
        assertTrue(resize.active());
        assertTrue(resize.dragTo(0, -2 * RTPanelLayout.CELL));
        var saved = resize.finish();
        assertEquals(new Size(9, 9), saved);

        var reopened = new RTPanelResizeController(config, saved);
        check(reopened.restore(SCREEN, 420, 80).orElseThrow(), 420, 80, 9, 9);
        reopened.reset();
        check(reopened.restore(SCREEN, 420, 80).orElseThrow(), 420, 80, 9, 11);
    }

    @Test
    void aNewObstacleDuringTheGestureCannotOverwritePreferredSize() {
        var resize = controller(new Size(7, 5));
        var start = resize.restore(SCREEN, 420, 100).orElseThrow();
        resize.begin(start, 0, 0);
        var withTab = screen(640, 350, new PanelRect(555, 115, 20, 120));
        check(resize.restore(withTab, 420, 100).orElseThrow(), 420, 100, 5, 5);
        assertNull(resize.finish());
        check(resize.restore(SCREEN, 420, 100).orElseThrow(), 420, 100, 7, 5);
    }

    @Test
    void resizableGridMovesTheLowerEdgeByAWholeSlotEvenAtTheMinimum() {
        var resize = controller(new Size(RTPanelConfig.MIN_COLUMNS, 3));
        var minimum = resize.restore(SCREEN, 420, 100).orElseThrow();
        resize.begin(minimum, 0, 0);
        assertTrue(resize.dragTo(18, 18));
        var larger = resize.place(SCREEN).orElseThrow();
        assertEquals(18, larger.width() - minimum.width());
        assertEquals(18, larger.height() - minimum.height());
    }
}
