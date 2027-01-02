package com.nstut.buildinggadgetsextra.common.planner;

import org.junit.jupiter.api.Test;
import java.util.Random;
import static org.junit.jupiter.api.Assertions.*;

class MaterialBudgetTest {
    private static MaterialBudget stock(int... sizes) {
        MaterialBudget result = new MaterialBudget(true);
        for (int n : sizes) result.addSlot(n, null);
        return result;
    }

    @Test void fullAndPartialStacksMakeOnePlan() {
        for (int[] layout : new int[][]{{64,1},{1,64},{13,13,13,13,13},{16,16,16,16,1}}) {
            MaterialBudget budget = stock(layout);
            for (int i=0;i<65;i++) assertTrue(budget.take(1, i));
            assertFalse(budget.take(1, 65));
        }
    }

    @Test void placementOrderMattersForSingleAndDoubleSlabs() {
        int id = 0;
        MaterialBudget budget = stock(2,3);
        assertTrue(budget.take(1, id++));
        assertTrue(budget.take(2, id++));
        assertFalse(budget.take(2, id++)); // two half piles cannot fund one double slab
        assertTrue(budget.take(1, id++));
        assertTrue(budget.take(1, id++));
        assertFalse(budget.take(1, id++));
        budget = stock(3,2);
        assertTrue(budget.take(1, id++));
        assertTrue(budget.take(2, id++));
        assertTrue(budget.take(2, id++));
    }

    @Test void networkBalanceIsQuotedOnceNotReusedBetweenPlacements() {
        for (int n : new int[]{0,1,2,63,64,65,66,1000,Integer.MAX_VALUE}) {
            assertEquals(Math.min(n,65),MaterialBudget.networkStock(65,amount -> amount<=n));
        }
        assertEquals(Integer.MAX_VALUE,MaterialBudget.networkStock(Integer.MAX_VALUE,n -> true));
        int id = 0;
        MaterialBudget budget = new MaterialBudget(true);
        budget.addNetwork(4,n -> n<=2);
        budget.addSlot(1,null);
        assertTrue(budget.take(2, id++));
        assertFalse(budget.take(2, id++));
    }

    @Test void emptyAndInvalidRequests() {
        assertFalse(stock().take(1,0));
        assertThrows(IllegalArgumentException.class, () -> stock(1).take(0,0));
        assertThrows(IllegalArgumentException.class, () -> stock(1).take(-1,0));
    }

    @Test void retainingTheLastItemLimitsRepeatedEqualRequests() {
        MaterialBudget budget = new MaterialBudget(true);
        int[] visible = {2};
        budget.addSlot(2, amount -> {
            if (visible[0] - amount < 1) return false;
            visible[0] -= amount;
            return true;
        });
        assertTrue(budget.take(1, 0));
        assertFalse(budget.take(1, 1));
        assertEquals(1, visible[0]);
    }

    @Test void perOperationLimitIsNotAStockLimit() {
        MaterialBudget budget = new MaterialBudget(true);
        budget.addSlot(64, amount -> amount == 1);
        assertFalse(budget.take(2, 0));
        for (int i=1; i<=64; i++) assertTrue(budget.take(1, i));
        assertFalse(budget.take(1, 65));
    }

    @Test void separateDropsWithinOnePlacementNeedSeparatePhysicalSlots() {
        MaterialBudget one = stock(2);
        assertTrue(one.take(1, 0));
        assertFalse(one.take(1, 0));
        assertTrue(one.take(1, 1));
        MaterialBudget two = stock(1,1);
        assertTrue(two.take(1, 0));
        assertTrue(two.take(1, 0));
        MaterialBudget virtual = new MaterialBudget(true);
        virtual.addNetwork(3, amount -> amount <= 2);
        assertTrue(virtual.take(1, 0));
        assertTrue(virtual.take(1, 0));
        assertFalse(virtual.take(1, 1));
    }

    @Test void failedExtractionCannotRetryASmallerDropInTheSamePlacement() {
        MaterialBudget budget = new MaterialBudget(true);
        budget.addSlot(64, amount -> amount == 1);
        budget.addSlot(2, null);
        assertTrue(budget.take(2, 0));
        assertFalse(budget.take(1, 0));
        assertTrue(budget.take(1, 1));
    }

    @Test void onlyTransactionalHandlersCanSkipRefusedAndPartialExtractions() {
        for (boolean skip : new boolean[]{false, true}) {
            for (int cap : new int[]{0, 1}) {
                MaterialBudget budget = new MaterialBudget(skip);
                budget.addSlot(64, amount -> amount <= cap);
                budget.addSlot(2, null);
                assertEquals(skip, budget.take(2, 0));
                if (skip) assertFalse(budget.take(2, 1));
            }
            MaterialBudget undersized = new MaterialBudget(skip);
            undersized.addSlot(1, amount -> false);
            undersized.addSlot(2, null);
            assertTrue(undersized.take(2, 0));
        }
    }

    @Test void randomPlacementSequencesAgreeWithRepeatedFirstFit() {
        Random random = new Random(32);
        for (int sample=0;sample<1000;sample++) {
            int[] slots = random.ints(10,0,65).toArray();
            MaterialBudget budget = stock(slots);
            for (int step=0;step<100;step++) {
                int cost = 1 + random.nextInt(8);
                boolean funded = false;
                for (int i=0;i<slots.length;i++) {
                    if (slots[i]<cost) continue;
                    slots[i]-=cost;
                    funded=true;
                    break;
                }
                assertEquals(funded,budget.take(cost, step));
            }
        }
    }
}
