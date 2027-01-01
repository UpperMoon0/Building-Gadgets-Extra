package com.nstut.buildinggadgetsextra.workshop;

import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import com.nstut.buildinggadgetsextra.network.CopyDataPayload;
import java.util.UUID;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.component.CustomData;

final class Platform {
    static net.minecraft.world.entity.player.Player creativePlayer(net.minecraft.gametest.framework.GameTestHelper helper) {
        return helper.makeMockPlayer(net.minecraft.world.level.GameType.CREATIVE);
    }
    static final String PASTE_REPLACE = com.direwolf20.buildinggadgets2.util.GadgetNBT.ToggleableSettings.PASTE_REPLACE.getName();
    static final String CONFIG_PATH = "config/buildinggadgetsextra-server.toml";
    static RegistryFriendlyByteBuf wire(net.minecraft.gametest.framework.GameTestHelper helper) {
        return new RegistryFriendlyByteBuf(io.netty.buffer.Unpooled.buffer(), helper.getLevel().registryAccess());
    }

    static void encode(RegistryFriendlyByteBuf wire,UUID transfer,UUID gadget,UUID copy,int index,int total,byte[] chunk) {
        var sent=new CopyDataPayload(transfer,gadget,copy,index,total,chunk);
        CopyDataPayload.STREAM_CODEC.encode(wire,sent);
    }

    static CopyDataPayload decode(RegistryFriendlyByteBuf wire) {
        return CopyDataPayload.STREAM_CODEC.decode(wire);
    }

    static String read(ItemStack stack, String key) {
        return stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag().getString(key);
    }

    static void write(ItemStack stack, String key, String value) {
        CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> tag.putString(key, value));
    }

    static TagKey<net.minecraft.world.item.Item> finishingTools() {
        return TagKey.create(Registries.ITEM, ResourceLocation.tryParse("buildinggadgetsextra:finishing_tools"));
    }

    static int boundSide(ItemStack stack) {
        return com.direwolf20.buildinggadgets2.util.GadgetNBT.getToolValue(stack, com.direwolf20.buildinggadgets2.util.GadgetNBT.IntSettings.BIND_DIRECTION.getName());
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
        net.neoforged.neoforge.network.PacketDistributor.sendToPlayer(player,new com.nstut.buildinggadgetsextra.network.PreviewPayload(preview));
    }
}
