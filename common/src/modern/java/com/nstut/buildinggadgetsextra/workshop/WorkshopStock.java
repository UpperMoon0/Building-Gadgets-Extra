package com.nstut.buildinggadgetsextra.workshop;

import com.direwolf20.buildinggadgets2.util.BuildingUtils;
import com.direwolf20.buildinggadgets2.util.GadgetNBT;
import com.nstut.buildinggadgetsextra.common.planner.MaterialBudget;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.Map;

/** One fresh inventory snapshot per review or confirmation. The BG2 queue still owns all debits. */
final class WorkshopStock {
    private final Player player;
    private final Map<Item, MaterialBudget> budgets = new LinkedHashMap<>();

    WorkshopStock(Player player) {
        this.player = player;
        var inventory = player.getInventory();
        for (int i = 0; i < inventory.getContainerSize(); i++) {
            ItemStack slot = inventory.getItem(i);
            if (!slot.isEmpty()) budget(slot.getItem()).addSlot(slot.getCount());
        }
    }

    private MaterialBudget budget(Item item) {
        return budgets.computeIfAbsent(item, ignored -> new MaterialBudget());
    }

    void require(ItemStack cost) {
        budget(cost.getItem()).require(cost.getCount());
    }

    boolean available(ItemStack tool, Direction side) {
        var needed = new ArrayList<ItemStack>();
        budgets.forEach((item, budget) -> budget.requests(count -> needed.add(new ItemStack(item, count))));
        // One simulation for the whole plan. Repeating simulations per block would reuse the same stock.
        return needed.isEmpty() || BuildingUtils.removeStacksFromInventory(
                player, needed, true, GadgetNBT.getBoundPos(tool), side);
    }
}
