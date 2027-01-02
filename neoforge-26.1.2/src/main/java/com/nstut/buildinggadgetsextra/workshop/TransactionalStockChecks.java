package com.nstut.buildinggadgetsextra.workshop;

import com.nstut.buildinggadgetsextra.common.planner.MaterialBudget;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.item.ItemStacksResourceHandler;
import net.neoforged.neoforge.transfer.transaction.TransactionContext;

/** Exercise NeoForge rollback, not a mock extraction predicate. */
public final class TransactionalStockChecks {
    private TransactionalStockChecks() {}

    public static void verify(GameTestHelper helper) {
        var stone = ItemResource.of(Items.STONE);
        var handler = new ItemStacksResourceHandler(1) {
            @Override
            public int extract(int index, ItemResource resource, int amount, TransactionContext tx) {
                // Keep one in stock and limit each operation to a single item.
                if (getAmountAsInt(index) <= 1) return 0;
                return super.extract(index, resource, Math.min(amount, 1), tx);
            }
        };
        handler.set(0, stone, 2);
        var budget = new MaterialBudget(StockSlots.SKIPS_REFUSED_EXTRACTION);
        var slots = new StockSlots((stack, extract) -> budget.addSlot(stack.getCount(), extract));
        slots.handler(handler);
        boolean funded = slots.simulate(() -> {
            helper.assertTrue(!budget.take(2, 0), "Cannot fund a double cost with a partial withdrawal");
            helper.assertTrue(handler.getAmountAsInt(0) == 2, "Partial withdrawal leaked into plan");
            helper.assertTrue(budget.take(1, 1), "First single placement must pass");
            helper.assertTrue(handler.getAmountAsInt(0) == 1, "Plan must see the first debit");
            return budget.take(1, 2);
        });
        helper.assertTrue(!funded && handler.getAmountAsInt(0) == 2, "Respect reserve and roll back a failed plan");

        handler.set(0, stone, 3);
        var singles = new MaterialBudget(StockSlots.SKIPS_REFUSED_EXTRACTION);
        var retry = new StockSlots((stack, extract) -> singles.addSlot(stack.getCount(), extract));
        retry.handler(handler);
        helper.assertTrue(retry.simulate(() -> singles.take(1, 0) && singles.take(1, 1)),
                "A per-operation cap must not become a plan cap");
        helper.assertTrue(handler.getAmountAsInt(0) == 3, "Successful preview consumed real inventory");
        helper.succeed();
    }
}
