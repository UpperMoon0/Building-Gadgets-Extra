package com.nstut.buildinggadgetsextra.workshop;

import com.direwolf20.buildinggadgets2.integration.AE2Integration;
import com.direwolf20.buildinggadgets2.integration.AE2Methods;
import com.direwolf20.buildinggadgets2.integration.CuriosIntegration;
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
import java.util.function.Consumer;

/** Fresh read-only plan per review or confirmation. Only the BG2 queue may debit inventory. */
final class WorkshopStock {
    private record Payment(int amount, int placement) {}

    private static final class Demand {
        final ArrayList<Payment> placements = new ArrayList<>();
        int total;
    }

    private final Player player;
    private final Map<Item, Demand> costs = new LinkedHashMap<>();

    WorkshopStock(Player player) {
        this.player = player;
    }

    private int placement;

    void require(java.util.List<ItemStack> drops) {
        for (ItemStack cost : drops) add(cost);
        placement++;
    }

    void require(ItemStack cost) {
        add(cost);
        placement++;
    }

    private void add(ItemStack cost) {
        if (cost.isEmpty()) throw new IllegalArgumentException("Invalid material cost");
        var demand = costs.computeIfAbsent(cost.getItem(), ignored -> new Demand());
        demand.total = Math.addExact(demand.total, cost.getCount());
        demand.placements.add(new Payment(cost.getCount(), placement));
    }

    /** Return the first unpaid item, not just a misleading aggregate inventory shortfall. */
    Item missing(ItemStack tool, Direction side) {
        if (costs.isEmpty()) return null;
        Map<Item, MaterialBudget> budgets = new LinkedHashMap<>();
        costs.keySet().forEach(item -> budgets.put(item, new MaterialBudget(StockSlots.SKIPS_REFUSED_EXTRACTION)));
        var slots = new StockSlots((stack, extractable) -> {
            var budget = budgets.get(stack.getItem());
            if (budget != null) budget.addSlot(stack.getCount(), extractable);
        });
        // Match BG2's source priority. A single slab can consume part of a stack that
        // a later double slab needs, so a total count alone is not sufficient.
        var bound = GadgetNBT.getBoundPos(tool);
        if (bound != null) {
            if (AE2Integration.isLoaded()) {
                costs.forEach((item, demand) -> budgets.get(item).addNetwork(demand.total, count -> {
                            var request = new ArrayList<ItemStack>(1);
                            request.add(new ItemStack(item, count));
                            AE2Methods.checkAE2ForItems(bound, player, request, true);
                            return request.isEmpty();
                        }));
            }
            slots.handler(BuildingUtils.getHandlerFromBound(player, bound, side));
        }
        if (CuriosIntegration.isLoaded()) Equipped.visit(player, slots::bag);
        var inventory = player.getInventory();
        for (int i = 0; i < inventory.getContainerSize(); i++) slots.playerSlot(inventory.getItem(i));
        for (var entry : costs.entrySet()) {
            var budget = budgets.get(entry.getKey());
            for (Payment cost : entry.getValue().placements) {
                if (!budget.take(cost.amount(), cost.placement())) return entry.getKey();
            }
        }
        return null;
    }

    static String shortage(Item missing, long required, int stored) {
        String item = missing == null ? null : "Missing materials: "
                + net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(missing);
        if (required <= stored) return item;
        return (item == null ? "" : item + ". ") + "Insufficient charge: need " + required + " FE, have " + stored + " FE";
    }

    // Keep optional classes out of the base game's linkage path.
    private static final class Equipped {
        static void visit(Player player, Consumer<ItemStack> visitor) {
            top.theillusivec4.curios.api.CuriosApi.getCuriosInventory(player).ifPresent(inventory ->
                inventory.getCurios().values().forEach(handler -> {
                    for (int i = 0; i < handler.getSlots(); i++) visitor.accept(handler.getStacks().getStackInSlot(i));
                }));
        }
    }
}
