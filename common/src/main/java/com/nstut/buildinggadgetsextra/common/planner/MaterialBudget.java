package com.nstut.buildinggadgetsextra.common.planner;

import java.util.ArrayList;
import java.util.List;
import java.util.function.IntPredicate;

/** Shadow counts for a single material, in BG2's actual extraction order. */
public final class MaterialBudget {
    private static final class Slot {
        int remaining;
        int lastPlacement = -1;
        final IntPredicate extractable;
        final boolean network;
        int lastAmount;
        boolean lastResult;

        Slot(int count, IntPredicate extractable, boolean network) {
            this.remaining = count;
            this.extractable = extractable;
            this.network = network;
        }

        boolean extract(int amount, int placement) {
            // BG2 visits a physical slot only once per placement. Once a drop
            // fits its visible count, even a refused extraction spends that visit.
            if (!network) lastPlacement = placement;
            if (extractable == null) return true;
            if (amount != lastAmount) {
                lastAmount = amount;
                lastResult = extractable.test(amount);
            }
            return lastResult;
        }
    }

    private final List<Slot> slots = new ArrayList<>();
    private int first;
    private final boolean skipsRefusedExtraction;

    public MaterialBudget(boolean skipsRefusedExtraction) {
        this.skipsRefusedExtraction = skipsRefusedExtraction;
    }

    public void addSlot(int count, IntPredicate extractable) {
        if (count > 0) slots.add(new Slot(count, extractable, false));
    }

    public void addNetwork(int requested, IntPredicate canSupply) {
        int available = networkStock(requested, canSupply);
        if (available > 0) slots.add(new Slot(available, null, true));
    }

    /** A placement must fit one slot, even if the entire structure spans many slots. */
    public boolean take(int count, int placement) {
        if (count <= 0 || placement < 0) throw new IllegalArgumentException("Invalid material cost");
        for (int i = first; i < slots.size(); i++) {
            Slot slot = slots.get(i);
            if (count > slot.remaining || (!slot.network && placement == slot.lastPlacement)) continue;
            if (!slot.extract(count, placement)) {
                // Older BG2 consumes the request even if the handler returned nothing.
                // A later slot cannot actually pay it, so reject the whole preview.
                if (!skipsRefusedExtraction) return false;
                continue;
            }
            slot.remaining -= count;
            while (first < slots.size() && slots.get(first).remaining == 0) first++;
            return true;
        }
        return false;
    }

    /** A simulated network extraction doesn't reserve items. Quote one cumulative pool. */
    public static int networkStock(int requested, IntPredicate canSupply) {
        if (requested <= 0 || !canSupply.test(1)) return 0;
        int low = 1, high = requested;
        while (low < high) {
            int mid = low + (int) (((long) high - low + 1) / 2);
            if (canSupply.test(mid)) low = mid;
            else high = mid - 1;
        }
        return low;
    }
}
