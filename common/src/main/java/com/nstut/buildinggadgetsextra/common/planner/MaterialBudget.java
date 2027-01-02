package com.nstut.buildinggadgetsextra.common.planner;

import java.util.ArrayList;
import java.util.List;
import java.util.function.IntConsumer;

/** Read-only simulation for one material. Never split the cost of a single placement. */
public final class MaterialBudget {
    private final List<Slot> slots = new ArrayList<>();
    private int external;

    private static final class Slot {
        final int count;
        int used;

        Slot(int count) {
            this.count = count;
        }
    }

    public void addSlot(int count) {
        if (count > 0) slots.add(new Slot(count));
    }

    /** Match the native per-placement, first-sufficient-slot order without touching the inventory. */
    public void require(int count) {
        if (count <= 0) throw new IllegalArgumentException("Invalid material cost");
        for (Slot slot : slots) {
            if (slot.count - slot.used >= count) {
                slot.used += count;
                return;
            }
        }
        external = Math.addExact(external, count);
    }

    /** BG2 matches one request per slot. Keep uncovered demand for its linked-storage checks. */
    public void requests(IntConsumer output) {
        if (external > 0) output.accept(external);
        for (Slot slot : slots) if (slot.used > 0) output.accept(slot.used);
    }
}
