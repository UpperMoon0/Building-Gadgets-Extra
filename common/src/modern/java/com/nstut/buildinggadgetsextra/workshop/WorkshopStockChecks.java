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
            helper.assertTrue(stock.missing(tool, null) == null, "64 + 1 stone must fund 65 placements");
            helper.assertTrue(stock.missing(tool, null) == null, "Preview must not reserve twice");
            helper.assertTrue(inventory.getItem(9).getCount() == 64 && inventory.getItem(10).getCount() == 1
                    && inventory.getItem(11).getCount() == 1, "Preview consumed stock");
            stock.require(new ItemStack(Items.STONE));
            helper.assertTrue(stock.missing(tool, null) == Items.STONE, "A single stack cannot be counted twice");

            inventory.setItem(9, new ItemStack(Items.STONE, 3));
            inventory.setItem(10, new ItemStack(Items.STONE, 4));
            var small = new WorkshopStock(player);
            for (int n = 0; n < 7; n++) small.require(new ItemStack(Items.STONE));
            helper.assertTrue(small.missing(tool, null) == null, "Partial stacks must combine below 64");
            small.require(new ItemStack(Items.DIRT, 2));
            helper.assertTrue(small.missing(tool, null) == Items.DIRT, "A different missing material must block the plan");
            helper.assertTrue(new WorkshopStock(player).missing(tool, null) == null, "Removal needs no materials");

            helper.assertTrue(WorkshopStock.shortage(null, 512, 512) == null, "Exact FE must pass");
            String low = WorkshopStock.shortage(null, 512, 511);
            String missing = WorkshopStock.shortage(Items.STONE, 512, 512);
            String both = WorkshopStock.shortage(Items.STONE, 512, 511);
            helper.assertTrue(low.contains("512 FE") && low.contains("511 FE") && !low.contains("materials")
                    && missing.contains("minecraft:stone") && !missing.contains("FE")
                    && both.contains(missing) && both.contains(low), "Distinct material and energy failures");

            // BG2 drains individual placements, not the material total.
            for (int n = 0; n < 7; n++) {
                helper.assertTrue(BuildingUtils.removeStacksFromInventory(player,
                        List.of(new ItemStack(Items.STONE)), false, null, null), "Native payment failed");
            }
            helper.assertTrue(inventory.getItem(9).isEmpty() && inventory.getItem(10).isEmpty()
                    && inventory.getItem(11).getCount() == 1, "Native payment must use exactly seven stone");
            linked(helper, player, tool.copy());
        } finally {
            inventory.setItem(9, first);
            inventory.setItem(10, second);
            inventory.setItem(11, third);
        }
    }

    private static void linked(GameTestHelper helper, Player player, ItemStack tool) {
        var level = helper.getLevel();
        var pos = helper.absolutePos(new net.minecraft.core.BlockPos(1, 2, 1));
        var original = level.getBlockState(pos);
        helper.assertTrue(level.getBlockEntity(pos) == null, "Test needs an unused barrel position");
        level.setBlockAndUpdate(pos, net.minecraft.world.level.block.Blocks.BARREL.defaultBlockState());
        var barrel = (net.minecraft.world.Container) level.getBlockEntity(pos);
        try {
            StockSlots.bindFixture(tool, level, pos);
            barrel.setItem(0, new ItemStack(Items.STONE, 64));
            barrel.setItem(1, new ItemStack(Items.STONE, 1));
            var stone = new WorkshopStock(player);
            for (int n = 0; n < 65; n++) stone.require(new ItemStack(Items.STONE));
            helper.assertTrue(stone.missing(tool, null) == null, "Split bound storage");
            barrel.setItem(0, new ItemStack(Items.STONE, 63));
            helper.assertTrue(stone.missing(tool, null) == Items.STONE, "Stale storage must fail recheck");
            player.getInventory().setItem(9, new ItemStack(Items.STONE));
            helper.assertTrue(stone.missing(tool, null) == null, "Bound and carried stock must combine");

            var slabs = new WorkshopStock(player);
            for (int count : new int[]{1,2,2}) slabs.require(new ItemStack(Items.OAK_SLAB, count));
            barrel.setItem(0, new ItemStack(Items.OAK_SLAB, 2));
            player.getInventory().setItem(9, new ItemStack(Items.OAK_SLAB, 3));
            helper.assertTrue(slabs.missing(tool, null) == Items.OAK_SLAB, "Bound slot must be used first");
            helper.assertTrue(barrel.getItem(0).getCount()==2 && player.getInventory().getItem(9).getCount()==3,
                    "Failed preflight must not spend");
            barrel.setItem(0, new ItemStack(Items.OAK_SLAB, 3));
            player.getInventory().setItem(9, new ItemStack(Items.OAK_SLAB, 2));
            helper.assertTrue(slabs.missing(tool, null) == null, "Reversed piles fund the same order");
        } finally {
            barrel.clearContent();
            level.setBlockAndUpdate(pos, original);
        }
    }
}
