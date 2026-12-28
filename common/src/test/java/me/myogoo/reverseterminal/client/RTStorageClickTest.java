package me.myogoo.reverseterminal.client;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.lwjgl.glfw.GLFW.GLFW_MOUSE_BUTTON_LEFT;
import static org.lwjgl.glfw.GLFW.GLFW_MOUSE_BUTTON_MIDDLE;
import static org.lwjgl.glfw.GLFW.GLFW_MOUSE_BUTTON_RIGHT;

import org.junit.jupiter.api.Test;

import appeng.api.config.ViewItems;
import me.myogoo.reverseterminal.RTAction;
import me.myogoo.reverseterminal.RTEntry;

class RTStorageClickTest {
    private static final RTEntry STOCKED = new RTEntry(1, null, 8, true, null);
    private static final RTEntry OUT_OF_STOCK = new RTEntry(2, null, 0, true, null);
    private static final RTEntry STORED_ONLY = new RTEntry(3, null, 8, false, null);

    @Test
    void zeroLooseStockLetsTheServerTryAnItemBeforeCrafting() {
        assertEquals(RTAction.TAKE_OR_CRAFT,
                RTInventoryClicks.itemAction(OUT_OF_STOCK, ViewItems.ALL, GLFW_MOUSE_BUTTON_LEFT, false, true));
        assertEquals(RTAction.OPEN_CRAFT_AMOUNT,
                RTInventoryClicks.itemAction(OUT_OF_STOCK, ViewItems.ALL, GLFW_MOUSE_BUTTON_LEFT, false, false));
        assertEquals(RTAction.TAKE_STACK,
                RTInventoryClicks.itemAction(STOCKED, ViewItems.ALL, GLFW_MOUSE_BUTTON_LEFT, false, true));
        assertEquals(RTAction.TAKE_STACK,
                RTInventoryClicks.itemAction(STORED_ONLY, ViewItems.STORED, GLFW_MOUSE_BUTTON_LEFT, false, true));
        assertNull(RTInventoryClicks.itemAction(STORED_ONLY, ViewItems.ALL, GLFW_MOUSE_BUTTON_MIDDLE, false, true));
    }

    @Test
    void explicitCraftingNeverTakesCompressedStock() {
        for (var entry : new RTEntry[]{STOCKED, OUT_OF_STOCK}) {
            assertEquals(RTAction.OPEN_CRAFT_AMOUNT,
                    RTInventoryClicks.itemAction(entry, ViewItems.ALL, GLFW_MOUSE_BUTTON_MIDDLE, false, true));
            assertEquals(RTAction.OPEN_CRAFT_AMOUNT,
                    RTInventoryClicks.itemAction(entry, ViewItems.CRAFTABLE, GLFW_MOUSE_BUTTON_LEFT, false, true));
        }
    }

    @Test
    void shiftAndRightClickSendExtractionRequestsEvenWhenOnlyBlocksAreStored() {
        for (var view : ViewItems.values()) {
            assertEquals(RTAction.QUICK_TAKE,
                    RTInventoryClicks.itemAction(OUT_OF_STOCK, view, GLFW_MOUSE_BUTTON_LEFT, true, true));
            assertEquals(RTAction.TAKE_ONE,
                    RTInventoryClicks.itemAction(OUT_OF_STOCK, view, GLFW_MOUSE_BUTTON_RIGHT, false, true));
            assertEquals(RTAction.TAKE_HALF,
                    RTInventoryClicks.itemAction(OUT_OF_STOCK, view, GLFW_MOUSE_BUTTON_RIGHT, true, true));
        }
    }

    @Test
    void leftClickOnStockedEntryFollowsTheSelectedView() {
        assertFalse(RTInventoryClicks.requestsCrafting(STOCKED, ViewItems.ALL, GLFW_MOUSE_BUTTON_LEFT, false));
        assertFalse(RTInventoryClicks.requestsCrafting(STOCKED, ViewItems.STORED, GLFW_MOUSE_BUTTON_LEFT, false));
        assertTrue(RTInventoryClicks.requestsCrafting(STOCKED, ViewItems.CRAFTABLE, GLFW_MOUSE_BUTTON_LEFT, false));
        assertTrue(RTInventoryClicks.requestsCrafting(OUT_OF_STOCK, ViewItems.ALL, GLFW_MOUSE_BUTTON_LEFT, false));
    }

    @Test
    void quickMoveAndRightClickNeverStartCrafting() {
        for (var mode : ViewItems.values()) {
            for (var entry : new RTEntry[]{STOCKED, OUT_OF_STOCK}) {
                assertFalse(RTInventoryClicks.requestsCrafting(entry, mode, GLFW_MOUSE_BUTTON_LEFT, true));
                assertFalse(RTInventoryClicks.requestsCrafting(entry, mode, GLFW_MOUSE_BUTTON_RIGHT, false));
                assertFalse(RTInventoryClicks.requestsCrafting(entry, mode, GLFW_MOUSE_BUTTON_RIGHT, true));
            }
        }
    }

    @Test
    void middleClickRequiresACraftableEntryRegardlessOfView() {
        for (var mode : ViewItems.values()) {
            assertTrue(RTInventoryClicks.requestsCrafting(STOCKED, mode, GLFW_MOUSE_BUTTON_MIDDLE, false));
            assertTrue(RTInventoryClicks.requestsCrafting(OUT_OF_STOCK, mode, GLFW_MOUSE_BUTTON_MIDDLE, false));
            assertFalse(RTInventoryClicks.requestsCrafting(STORED_ONLY, mode, GLFW_MOUSE_BUTTON_MIDDLE, false));
            assertFalse(RTInventoryClicks.requestsCrafting(STORED_ONLY, mode, GLFW_MOUSE_BUTTON_LEFT, false));
        }
    }
}
