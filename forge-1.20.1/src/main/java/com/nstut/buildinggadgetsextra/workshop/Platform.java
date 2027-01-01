package com.nstut.buildinggadgetsextra.workshop;

import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import com.nstut.buildinggadgetsextra.network.CopyDataPacket;
import java.util.UUID;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;

final class Platform {
    static net.minecraft.world.entity.player.Player creativePlayer(net.minecraft.gametest.framework.GameTestHelper helper) {
        return helper.makeMockPlayer();
    }
    static final String PASTE_REPLACE = "pastereplace";
    static final String CONFIG_PATH = "world/serverconfig/buildinggadgetsextra-server.toml";
    static FriendlyByteBuf wire(net.minecraft.gametest.framework.GameTestHelper helper) {
        return new FriendlyByteBuf(io.netty.buffer.Unpooled.buffer());
    }

    static void encode(FriendlyByteBuf wire,UUID transfer,UUID gadget,UUID copy,int index,int total,byte[] chunk) {
        var sent=new CopyDataPacket(transfer,gadget,copy,index,total,chunk);
        CopyDataPacket.encode(sent,wire);
    }

    static CopyDataPacket decode(FriendlyByteBuf wire) {
        return CopyDataPacket.decode(wire);
    }

    static String read(ItemStack stack, String key) {
        return stack.getOrCreateTag().getString(key);
    }

    static void write(ItemStack stack, String key, String value) {
        stack.getOrCreateTag().putString(key, value);
    }

    static TagKey<net.minecraft.world.item.Item> finishingTools() {
        return TagKey.create(Registries.ITEM, ResourceLocation.tryParse("buildinggadgetsextra:finishing_tools"));
    }

    static int boundSide(ItemStack stack) {
        return com.direwolf20.buildinggadgets2.util.GadgetNBT.getToolValue(stack, "binddirection");
    }

    static Block block(String id) {
        var key = ResourceLocation.tryParse(id);
        if (key == null) throw new IllegalArgumentException("Invalid block " + id);
        return BuiltInRegistries.BLOCK.getOptional(key).orElseThrow(() -> new IllegalArgumentException("Unknown block " + id));
    }

    static TagKey<Block> tag(String id) {
        var key = ResourceLocation.tryParse(id);
        if (key == null) throw new IllegalArgumentException("Invalid tag " + id);
        return TagKey.create(Registries.BLOCK, key);
    }

    static void preview(ServerPlayer player,PlanPreview preview) {
        com.nstut.buildinggadgetsextra.network.ExtraNetwork.sendToPlayer(player,preview);
    }
}
