package com.nstut.buildinggadgetsextra.workshop;

import net.minecraft.world.item.ItemStack;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.items.IItemHandler;

import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Set;
import java.util.function.BiConsumer;
import java.util.function.IntPredicate;
import java.util.function.Supplier;

/** Enumerate nested storage using the same capability context as this BG2 version. */
final class StockSlots {
    static final boolean SKIPS_REFUSED_EXTRACTION = false;
    private final Set<IItemHandler> seen = Collections.newSetFromMap(new IdentityHashMap<>());
    private final BiConsumer<ItemStack, IntPredicate> accept;

    StockSlots(BiConsumer<ItemStack, IntPredicate> accept) {
        this.accept = accept;
    }

    static void chargeFixture(ItemStack tool) {
        tool.getCapability(net.minecraftforge.common.capabilities.ForgeCapabilities.ENERGY)
                .orElseThrow(IllegalStateException::new).receiveEnergy(Integer.MAX_VALUE, false);
    }

    static void bindFixture(ItemStack tool, net.minecraft.server.level.ServerLevel level, net.minecraft.core.BlockPos pos) {
        com.direwolf20.buildinggadgets2.util.GadgetNBT.setBoundPos(tool, new com.direwolf20.buildinggadgets2.util.DimBlockPos(level, pos));
    }

    // IItemHandler has only independent simulated extracts, not transactions.
    <T> T simulate(Supplier<T> plan) {
        return plan.get();
    }

    void playerSlot(ItemStack stack) {
        if (!stack.isEmpty() && !bag(stack)) accept.accept(stack, null);
    }

    boolean bag(ItemStack stack) {
        if (stack.isEmpty()) return false;
        var nested = stack.getCapability(ForgeCapabilities.ITEM_HANDLER, null).resolve().orElse(null);
        if (nested == null) return false;
        handler(nested);
        return true;
    }

    void handler(IItemHandler storage) {
        if (storage == null || !seen.add(storage)) return;
        for (int i = 0; i < storage.getSlots(); i++) {
            var stack = storage.getStackInSlot(i);
            if (!stack.isEmpty() && !bag(stack)) {
                int index = i;
                accept.accept(stack, amount -> {
                    var sample = storage.extractItem(index, amount, true);
                    return sample.getCount() == amount && sample.getItem() == stack.getItem();
                });
            }
        }
    }
}
