package com.nstut.buildinggadgetsextra.common;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class MultitoolMenuStateTest {
    @Test
    void holdAndReleaseMatchesAllWheelPositionsWithTapAndCenterCancellation() {
        for (MultitoolMode mode:MultitoolMode.values()) {
            double angle=-Math.PI/2+mode.ordinal()*Math.PI*2/MultitoolMode.values().length;
            assertEquals(mode,MultitoolMenuState.gesture(Math.cos(angle)*82,Math.sin(angle)*82,200));
        }
        org.junit.jupiter.api.Assertions.assertNull(MultitoolMenuState.gesture(90,0,179));
        org.junit.jupiter.api.Assertions.assertNull(MultitoolMenuState.gesture(0,39,500));
    }

    @Test
    void navigationIsExplicitAndRetainsTheSelectedTool() {
        MultitoolMenuState menu = new MultitoolMenuState(MultitoolMode.BUILD);
        assertEquals(MultitoolMenuState.Page.GENERAL, menu.page());

        menu.openTool(MultitoolMode.CUT_PASTE);
        assertEquals(MultitoolMenuState.Page.SUBMENU, menu.page());
        assertEquals(MultitoolMode.CUT_PASTE, menu.selectedTool());

        menu.back();
        assertEquals(MultitoolMenuState.Page.GENERAL, menu.page());
        assertEquals(MultitoolMode.CUT_PASTE, menu.selectedTool());
    }
}
