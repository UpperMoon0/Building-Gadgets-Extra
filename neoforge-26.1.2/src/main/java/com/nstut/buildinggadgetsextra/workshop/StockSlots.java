package com.nstut.buildinggadgetsextra.workshop;

import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.access.ItemAccess;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.transaction.Transaction;

import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Set;
import java.util.function.BiConsumer;
import java.util.function.IntPredicate;
import java.util.function.Supplier;

/** Enumerate nested storage using the same capability context as this BG2 version. */
final class StockSlots {
    static final boolean SKIPS_REFUSED_EXTRACTION = true;
    private final Set<ResourceHandler<ItemResource>> seen = Collections.newSetFromMap(new IdentityHashMap<>());
    private final BiConsumer<ItemStack, IntPredicate> accept;

    StockSlots(BiConsumer<ItemStack, IntPredicate> accept) {
        this.accept = accept;
    }

    static void chargeFixture(ItemStack tool) {
        var energy = tool.getCapability(Capabilities.Energy.ITEM, ItemAccess.forStack(tool));
        try (var tx = Transaction.openRoot()) {
            energy.insert(Integer.MAX_VALUE, tx);
            tx.commit();
        }
    }

    static void bindFixture(ItemStack tool, net.minecraft.server.level.ServerLevel level, net.minecraft.core.BlockPos pos) {
        com.direwolf20.buildinggadgets2.util.GadgetNBT.setBoundPos(tool, net.minecraft.core.GlobalPos.of(level.dimension(), pos));
    }

    private Transaction simulation;

    <T> T simulate(Supplier<T> plan) {
        // Exact debits are visible to later placements, but never reach the world.
        try (var root = Transaction.openRoot()) {
            simulation = root;
            return plan.get();
        } finally {
            simulation = null;
        }
    }

    void playerSlot(ItemStack stack) {
        if (!stack.isEmpty() && !bag(stack)) accept.accept(stack, null);
    }

    boolean bag(ItemStack stack) {
        if (stack.isEmpty()) return false;
        var nested = stack.getCapability(Capabilities.Item.ITEM, ItemAccess.forStack(stack));
        if (nested == null) return false;
        handler(nested);
        return true;
    }

    void handler(ResourceHandler<ItemResource> storage) {
        if (storage == null || !seen.add(storage)) return;
        for (int i = 0; i < storage.size(); i++) {
            var resource = storage.getResource(i);
            if (resource.isEmpty()) continue;
            var nested = ItemAccess.forHandlerIndex(storage, i).getCapability(Capabilities.Item.ITEM);
            if (nested != null && nested != storage) {
                handler(nested);
            } else {
                int index = i;
                accept.accept(resource.toStack(storage.getAmountAsInt(i)), amount -> {
                    try (var tx = Transaction.open(java.util.Objects.requireNonNull(simulation))) {
                        if (storage.extract(index, resource, amount, tx) != amount) return false;
                        tx.commit();
                        return true;
                    }
                });
            }
        }
    }
}
