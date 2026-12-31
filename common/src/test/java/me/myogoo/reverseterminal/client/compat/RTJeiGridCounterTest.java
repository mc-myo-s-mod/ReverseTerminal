package me.myogoo.reverseterminal.client.compat;

import java.util.HashSet;
import java.util.Random;
import java.util.Set;

import org.junit.jupiter.api.Test;

import mezz.jei.common.util.ImmutableRect2i;
import mezz.jei.gui.overlay.ingredients.IngredientGridLayout;

import static org.junit.jupiter.api.Assertions.assertEquals;

class RTJeiGridCounterTest {
    private static final int WIDTH = IngredientGridLayout.INGREDIENT_WIDTH;
    private static final int HEIGHT = IngredientGridLayout.INGREDIENT_HEIGHT;

    private static int check(ImmutableRect2i area, Set<ImmutableRect2i> exclusions) {
        long expected = IngredientGridLayout.calculateSlots(area, exclusions, null, 0).stream()
                .filter(slot -> !slot.blocked()).count();
        int actual = RTJeiGridCounter.count(area, exclusions, WIDTH, HEIGHT);
        assertEquals(expected, actual, () -> area + " " + exclusions);
        return actual;
    }

    @Test
    void distinguishesContactFromOverlapAtPaddedEdges() {
        var area = new ImmutableRect2i(0, 0, WIDTH, HEIGHT);
        for (int x : new int[]{-3, -2, WIDTH + 1, WIDTH + 2}) {
            for (int y : new int[]{-3, -2, HEIGHT + 1, HEIGHT + 2}) {
                check(area, Set.of(new ImmutableRect2i(x, y, 1, 1)));
            }
        }
        assertEquals(1, check(area, Set.of(new ImmutableRect2i(WIDTH + 2, 0, 1, 1))));
        assertEquals(0, check(area, Set.of(new ImmutableRect2i(WIDTH + 1, 0, 1, 1))));
    }

    @Test
    void countsPartialCellsAndIgnoresEmptyExclusions() {
        var area = new ImmutableRect2i(-2, 4, WIDTH + 1, HEIGHT + 1);
        assertEquals(4, check(area, Set.of()));
        assertEquals(4, check(area, Set.of(new ImmutableRect2i(0, 5, 0, 3), new ImmutableRect2i(0, 5, 3, 0))));
        assertEquals(3, check(area, Set.of(new ImmutableRect2i(WIDTH + 4, HEIGHT + 9, 1, 1))));
        assertEquals(0, check(new ImmutableRect2i(0, 0, 0, HEIGHT), Set.of(area)));
        assertEquals(0, check(new ImmutableRect2i(0, 0, WIDTH, 0), Set.of(area)));
    }

    @Test
    void overlappingExclusionsOnlyBlockEachSlotOnceAcrossWordBoundaries() {
        var area = new ImmutableRect2i(0, 0, 13 * WIDTH, 10 * HEIGHT);
        assertEquals(0, check(area, Set.of(area, new ImmutableRect2i(-5, -5, 250, 250))));
        var span = new ImmutableRect2i(10 * WIDTH + 3, 4 * HEIGHT + 3, 3 * WIDTH - 6, 2 * HEIGHT - 6);
        var nested = new ImmutableRect2i(11 * WIDTH + 3, 4 * HEIGHT + 3, 1, 1);
        assertEquals(124, check(area, Set.of(span, nested)));
    }

    @Test
    void matchesJeiSlotGenerationAcrossGridSizesAndObstacles() {
        var random = new Random(4675);
        for (int iteration = 0; iteration < 1000; iteration++) {
            var area = new ImmutableRect2i(random.nextInt(200) - 100, random.nextInt(200) - 100,
                    random.nextInt(330), random.nextInt(420));
            var exclusions = new HashSet<ImmutableRect2i>();
            int count = random.nextInt(32);
            for (int i = 0; i < count; i++) {
                exclusions.add(new ImmutableRect2i(area.x() + random.nextInt(480) - 90,
                        area.y() + random.nextInt(560) - 90, random.nextInt(97), random.nextInt(125)));
            }
            check(area, exclusions);
        }
    }
}
