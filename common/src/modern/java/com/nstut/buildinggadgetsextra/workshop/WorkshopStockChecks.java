package com.nstut.buildinggadgetsextra.workshop;

import com.direwolf20.buildinggadgets2.util.BuildingUtils;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.List;

/** Regression for #32 using BG2's real inventory simulation, not just the displayed counts. */
final class WorkshopStockChecks {
    static void run(GameTestHelper helper, Player player, ItemStack tool) {
        var inventory = player.getInventory();
        var first = inventory.getItem(9);
        var second = inventory.getItem(10);
        var third = inventory.getItem(11);
        try {
            inventory.setItem(9, new ItemStack(Items.STONE, 64));
            inventory.setItem(10, new ItemStack(Items.STONE, 1));
            inventory.setItem(11, new ItemStack(Items.DIRT, 1));
            var stock = new WorkshopStock(player);
            for (int n = 0; n < 65; n++) stock.require(new ItemStack(Items.STONE));
            stock.require(new ItemStack(Items.DIRT));
            helper.assertTrue(stock.available(tool, null), "64 + 1 stone must fund 65 placements");
            helper.assertTrue(stock.available(tool, null), "Preview must not reserve twice");
            helper.assertTrue(inventory.getItem(9).getCount() == 64 && inventory.getItem(10).getCount() == 1
                    && inventory.getItem(11).getCount() == 1, "Preview consumed stock");
            stock.require(new ItemStack(Items.STONE));
            helper.assertTrue(!stock.available(tool, null), "A single stack cannot be counted twice");

            inventory.setItem(9, new ItemStack(Items.STONE, 3));
            inventory.setItem(10, new ItemStack(Items.STONE, 4));
            var small = new WorkshopStock(player);
            for (int n = 0; n < 7; n++) small.require(new ItemStack(Items.STONE));
            helper.assertTrue(small.available(tool, null), "Partial stacks must combine below 64");
            small.require(new ItemStack(Items.DIRT, 2));
            helper.assertTrue(!small.available(tool, null), "A different missing material must block the plan");
            helper.assertTrue(new WorkshopStock(player).available(tool, null), "Removal needs no materials");

            // BG2 drains individual placements, not the material total.
            for (int n = 0; n < 7; n++) {
                helper.assertTrue(BuildingUtils.removeStacksFromInventory(player,
                        List.of(new ItemStack(Items.STONE)), false, null, null), "Native payment failed");
            }
            helper.assertTrue(inventory.getItem(9).isEmpty() && inventory.getItem(10).isEmpty()
                    && inventory.getItem(11).getCount() == 1, "Native payment must use exactly seven stone");
        } finally {
            inventory.setItem(9, first);
            inventory.setItem(10, second);
            inventory.setItem(11, third);
        }
    }
}
