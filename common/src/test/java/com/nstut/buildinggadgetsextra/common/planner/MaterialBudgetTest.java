package com.nstut.buildinggadgetsextra.common.planner;

import org.junit.jupiter.api.Test;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class MaterialBudgetTest {
    private static List<Integer> quote(MaterialBudget budget) {
        List<Integer> asks = new ArrayList<>();
        budget.requests(asks::add);
        return asks;
    }

    @Test void fullAndPartialStacksMakeOnePlan() {
        MaterialBudget b = new MaterialBudget();
        b.addSlot(64);
        b.addSlot(1);
        for (int i = 0; i < 65; i++) b.require(1);
        assertEquals(Arrays.asList(64, 1), quote(b));
        assertEquals(Arrays.asList(64, 1), quote(b));
        b.require(1);
        assertEquals(Arrays.asList(1, 64, 1), quote(b)); // one missing, not another free placement
    }

    @Test void partialStacksDoNotNeedToReachTheItemLimit() {
        MaterialBudget b = new MaterialBudget();
        b.addSlot(3);
        b.addSlot(4);
        b.addSlot(16);
        for (int i = 0; i < 6; i++) b.require(1);
        assertEquals(Arrays.asList(3, 3), quote(b));
    }

    @Test void preserveIndividualMultiItemCostsAndSourceOrder() {
        MaterialBudget b = new MaterialBudget();
        b.addSlot(1);
        b.addSlot(3);
        b.require(2);
        b.require(1);
        b.require(2); // remaining slot has one, not enough for a double slab
        assertEquals(Arrays.asList(2, 1, 2), quote(b));
    }

    @Test void noStockDoesNotSilentlyEraseDemand() {
        MaterialBudget b = new MaterialBudget();
        assertTrue(quote(b).isEmpty());
        assertThrows(IllegalArgumentException.class, () -> b.require(0));
        b.require(4);
        b.require(3);
        assertEquals(Arrays.asList(7), quote(b));
        assertThrows(ArithmeticException.class, () -> b.require(Integer.MAX_VALUE));
    }
}
