package me.myogoo.reverseterminal.client;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RTPanelConfigTest {
    @Test
    void defaultLimitsMatchTheTerminalVersion() {
        var config = RTPanelConfig.DEFAULT;
        assertTrue(config.resizable());
        assertEquals(RTOverlayGraphics.SHOW_MOVE_DOTS ? 3 : 4, config.minColumns());
        assertEquals(3, config.minRows());
        assertEquals(9, config.maxColumns());
        assertEquals(8, config.maxRows());
    }

    @Test
    void invalidNumericValuesRevertToDefaults() {
        var config = new RTPanelConfig(false, -1, 0, Integer.MAX_VALUE, Integer.MIN_VALUE);
        assertFalse(config.resizable());
        assertEquals(RTPanelConfig.MIN_COLUMNS, config.minColumns());
        assertEquals(3, config.minRows());
        assertEquals(9, config.maxColumns());
        assertEquals(8, config.maxRows());
    }

    @Test
    void oldThreeColumnMaximumStaysAtTheNarrowestSupportedWidth() {
        var config = new RTPanelConfig(true, 3, 3, 3, 7);
        assertEquals(RTPanelConfig.MIN_COLUMNS, config.minColumns());
        assertEquals(RTPanelConfig.MIN_COLUMNS, config.maxColumns());
        assertEquals(7, config.maxRows());
    }

    @Test
    void invertedLimitsRespectTheConfiguredMaximum() {
        var config = new RTPanelConfig(true, 9, 8, 4, 5);
        assertEquals(4, config.minColumns());
        assertEquals(5, config.minRows());
        assertEquals(4, config.maxColumns());
        assertEquals(5, config.maxRows());
    }

    @Test
    void validDimensionsCanExceedTheDefaultGridSizes() {
        var config = new RTPanelConfig(true, 4, 5, 24, 32);
        assertEquals(4, config.minColumns());
        assertEquals(5, config.minRows());
        assertEquals(24, config.maxColumns());
        assertEquals(32, config.maxRows());
    }
}
