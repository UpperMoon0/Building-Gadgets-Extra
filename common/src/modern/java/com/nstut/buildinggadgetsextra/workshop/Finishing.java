package com.nstut.buildinggadgetsextra.workshop;

import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

import java.util.List;

final class Finishing {
    static boolean allowed(ServerPlayer player, BlockState state) {
        ItemStack tool=player.getOffhandItem();
        if (tool.isEmpty() || state.hasBlockEntity()) return false;
        var key=BuiltInRegistries.BLOCK.getKey(state.getBlock());
        if (tool.is(Platform.finishingTools()) && state.is(Platform.tag("buildinggadgetsextra:finishable"))) return true;
        if (!key.getNamespace().equals("minecraft") ||
                !BuiltInRegistries.ITEM.getKey(tool.getItem()).getNamespace().equals("minecraft")) return false;
        if (tool.getItem() instanceof AxeItem)
            return !key.getPath().startsWith("stripped_") && state.is(Platform.tag("minecraft:logs"));
        if (tool.getItem() instanceof HoeItem || tool.getItem() instanceof ShovelItem)
            return state.is(Blocks.GRASS_BLOCK) || state.is(Blocks.DIRT) || state.is(Blocks.COARSE_DIRT);
        return false;
    }

    static int run(ServerPlayer player,List<Blueprint.Change> changes) {
        int used=0;
        ItemStack tool=player.getOffhandItem();
        for(var change:changes) {
            var pos=change.pos();
            if (player.getOffhandItem()!=tool || tool.isEmpty()) break;
            if (player.level().getBlockState(pos)!=change.before() || !allowed(player,change.before())
                    || !player.level().mayInteract(player,pos) || !player.level().getBlockState(pos.above()).isAir()) continue;
            var hit=new BlockHitResult(Vec3.atCenterOf(pos).add(0,0.5,0),Direction.UP,pos,false);
            if (player.gameMode.useItemOn(player,player.level(),tool,InteractionHand.OFF_HAND,hit).consumesAction()) used++;
        }
        return used;
    }
}
