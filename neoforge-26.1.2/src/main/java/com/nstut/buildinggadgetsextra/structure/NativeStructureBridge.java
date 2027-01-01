package com.nstut.buildinggadgetsextra.structure;

import com.direwolf20.buildinggadgets2.common.blocks.RenderBlock;
import com.direwolf20.buildinggadgets2.common.events.ServerTickHandler;
import com.direwolf20.buildinggadgets2.common.items.BaseGadget;
import com.direwolf20.buildinggadgets2.common.items.GadgetCopyPaste;
import com.direwolf20.buildinggadgets2.common.items.GadgetCutPaste;
import com.direwolf20.buildinggadgets2.common.worlddata.BG2Data;
import com.direwolf20.buildinggadgets2.util.GadgetNBT;
import com.direwolf20.buildinggadgets2.util.GadgetUtils;
import com.direwolf20.buildinggadgets2.util.datatypes.StatePos;
import com.direwolf20.buildinggadgets2.util.datatypes.TagPos;
import com.nstut.buildinggadgetsextra.common.ExtraConstants;
import com.nstut.buildinggadgetsextra.common.StructureUploadPolicy;
import com.nstut.buildinggadgetsextra.common.MultitoolMode;
import com.nstut.buildinggadgetsextra.common.StructureLimits;
import com.nstut.buildinggadgetsextra.setup.ExtraConfig;
import com.nstut.buildinggadgetsextra.item.BuildersMultitool;
import com.nstut.buildinggadgetsextra.item.MultitoolState;
import com.nstut.buildinggadgetsextra.mixin.StructurePaletteInvoker;
import com.nstut.buildinggadgetsextra.mixin.StructureTemplateAccessor;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.datafix.DataFixTypes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

public final class NativeStructureBridge {
    private NativeStructureBridge() {}

    public static byte[] exportStructure(ServerPlayer player, String name) {
        ItemStack gadget = gadget(player);
        if (gadget == null || unavailable(player, gadget, true)) return null;
        UUID gadgetId = GadgetNBT.getUUID(gadget);
        BG2Data data = data(player);
        ArrayList<StatePos> source = data.getCopyPasteList(gadgetId, false);
        if (source == null || source.isEmpty()) {
            message(player, ExtraConstants.NO_TEMPLATE);
            return null;
        }

        try {
            source = com.nstut.buildinggadgetsextra.workshop.Workshop.export(player, gadget, source);
        } catch (IllegalArgumentException invalid) {
            player.sendSystemMessage(net.minecraft.network.chat.Component.literal("Workshop export: " + invalid.getMessage()));
            return null;
        }
        int minX = Integer.MAX_VALUE, minY = Integer.MAX_VALUE, minZ = Integer.MAX_VALUE;
        int maxX = Integer.MIN_VALUE, maxY = Integer.MIN_VALUE, maxZ = Integer.MIN_VALUE;
        for (StatePos entry : source) {
            minX = Math.min(minX, entry.pos.getX());
            minY = Math.min(minY, entry.pos.getY());
            minZ = Math.min(minZ, entry.pos.getZ());
            maxX = Math.max(maxX, entry.pos.getX());
            maxY = Math.max(maxY, entry.pos.getY());
            maxZ = Math.max(maxZ, entry.pos.getZ());
        }

        Map<BlockPos, CompoundTag> tags = new HashMap<>();
        ArrayList<TagPos> sourceTags = data.peekTEMap(gadgetId);
        if (sourceTags != null) {
            for (TagPos tag : sourceTags) tags.put(tag.pos, tag.tag);
        }

        List<StructureTemplate.StructureBlockInfo> blocks = new ArrayList<>(source.size());
        for (StatePos entry : source) {
            CompoundTag tag = tags.get(entry.pos);
            if (tag != null) {
                tag = tag.copy();
                tag.remove("x");
                tag.remove("y");
                tag.remove("z");
            }
            blocks.add(new StructureTemplate.StructureBlockInfo(
                    entry.pos.offset(-minX, -minY, -minZ), entry.state, tag));
        }

        StructureTemplate template = new StructureTemplate();
        StructureTemplateAccessor accessor = (StructureTemplateAccessor) (Object) template;
        accessor.buildingGadgetsExtra$getPalettes().add(
                StructurePaletteInvoker.buildingGadgetsExtra$create(blocks));
        accessor.buildingGadgetsExtra$setSize(
                new BlockPos(maxX - minX + 1, maxY - minY + 1, maxZ - minZ + 1));
        template.setAuthor(player.getGameProfile().name());

        try {
            ByteArrayOutputStream output = new ByteArrayOutputStream();
            NbtIo.writeCompressed(template.save(new CompoundTag()), output);
            byte[] result = output.toByteArray();
            if (result.length > ExtraConstants.MAX_STRUCTURE_FILE_BYTES) {
                message(player, ExtraConstants.STRUCTURE_TOO_LARGE, name);
                return null;
            }
            return result;
        } catch (Exception error) {
            message(player, ExtraConstants.STRUCTURE_SAVE_FAILED, name);
            return null;
        }
    }

    public static boolean canManageUploads(net.minecraft.commands.CommandSourceStack source) {
        return source.permissions().hasPermission(net.minecraft.server.permissions.Permissions.COMMANDS_GAMEMASTER);
    }

    public static boolean isUploadOperator(ServerPlayer player) {
        return player.level().getServer() != null && player.level().getServer().getPlayerList().isOp(player.nameAndId());
    }

    public static void denyUpload(ServerPlayer player) {
        message(player, ExtraConstants.STRUCTURE_UPLOAD_DENIED);
    }

    private static boolean allowImport(ServerPlayer player) {
        if (StructureUploadPolicy.current().allows(player.getUUID(), isUploadOperator(player))) return true;
        denyUpload(player);
        return false;
    }

    public static void importStructure(ServerPlayer player, String name, byte[] bytes) {
        if (!allowImport(player)) return;
        ItemStack gadget = importGadget(player);
        if (gadget == null) return;

        StructureTemplate template = new StructureTemplate();
        try {
            CompoundTag tag = NbtIo.readCompressed(new ByteArrayInputStream(bytes),
                    NbtAccounter.create(ExtraConstants.MAX_STRUCTURE_NBT_BYTES));
            int dataVersion = NbtUtils.getDataVersion(tag, 500);
            tag = DataFixTypes.STRUCTURE.updateToCurrentVersion(
                    Objects.requireNonNull(player.level().getServer()).getFixerUpper(), tag, dataVersion);
            template.load(BuiltInRegistries.BLOCK, tag);
        } catch (Exception error) {
            message(player, ExtraConstants.STRUCTURE_LOAD_FAILED, name);
            return;
        }

        StructureTemplateAccessor accessor = (StructureTemplateAccessor) (Object) template;
        if (accessor.buildingGadgetsExtra$getPalettes().isEmpty()
                || template.getSize().getX() <= 0 || template.getSize().getY() <= 0
                || template.getSize().getZ() <= 0) {
            message(player, ExtraConstants.STRUCTURE_LOAD_FAILED, name);
            return;
        }
        int sizeX = template.getSize().getX();
        int sizeY = template.getSize().getY();
        int sizeZ = template.getSize().getZ();
        long volume = StructureLimits.checkedVolume(sizeX, sizeY, sizeZ, ExtraConfig.maxCopyVolume());
        if (!StructureLimits.fitsIndexArray(volume)) {
            message(player, ExtraConstants.STRUCTURE_TOO_LARGE, name);
            return;
        }

        List<StructureTemplate.StructureBlockInfo> paletteBlocks = accessor.buildingGadgetsExtra$getPalettes().getFirst().blocks();
        if (!StructureLimits.validPaletteEntryCount(paletteBlocks.size(), volume, ExtraConfig.maxCopyVolume())) {
            message(player, ExtraConstants.STRUCTURE_TOO_LARGE, name);
            return;
        }
        Map<BlockPos, StructureTemplate.StructureBlockInfo> nativeBlocks = new HashMap<>();
        for (StructureTemplate.StructureBlockInfo info : paletteBlocks) {
            BlockPos pos = info.pos();
            if (!StructureLimits.isWithinBounds(pos.getX(), pos.getY(), pos.getZ(), sizeX, sizeY, sizeZ)) {
                message(player, ExtraConstants.STRUCTURE_LOAD_FAILED, name);
                return;
            }
            nativeBlocks.put(pos, info);
        }

        ArrayList<StatePos> blocks = new ArrayList<>((int) volume);
        boolean strippedBlockEntityData = false;
        BlockPos max = new BlockPos(sizeX - 1, sizeY - 1, sizeZ - 1);
        for (BlockPos mutable : BlockPos.betweenClosed(BlockPos.ZERO, max)) {
            BlockPos pos = mutable.immutable();
            StructureTemplate.StructureBlockInfo info = nativeBlocks.get(pos);
            BlockState state = Blocks.AIR.defaultBlockState();
            if (info != null) {
                strippedBlockEntityData |= info.nbt() != null;
                BlockState imported = info.state();
                if (!imported.is(Blocks.STRUCTURE_VOID)
                        && !(imported.getBlock() instanceof RenderBlock)
                        && GadgetUtils.isValidBlockState(imported, player.level(), player.blockPosition())) {
                    state = GadgetUtils.cleanBlockState(imported);
                }
            }
            blocks.add(new StatePos(state, pos));
        }

        UUID gadgetId = GadgetNBT.getUUID(gadget);
        BG2Data data = data(player);
        if (!allowImport(player)) return;
        data.addToCopyPaste(gadgetId, blocks);
        data.addToTEMap(gadgetId, new ArrayList<>());
        GadgetNBT.setCopyUUID(gadget);
        message(player, strippedBlockEntityData
                ? ExtraConstants.STRUCTURE_BLOCK_ENTITY_STRIPPED
                : ExtraConstants.STRUCTURE_LOADED, name);
    }

    private static BG2Data data(ServerPlayer player) {
        return BG2Data.get(Objects.requireNonNull(player.level().getServer()).overworld());
    }

    private static ItemStack gadget(ServerPlayer player) {
        ItemStack stack = BaseGadget.getGadget(player);
        return stack.getItem() instanceof GadgetCopyPaste || stack.getItem() instanceof GadgetCutPaste
                ? stack : null;
    }

    private static ItemStack importGadget(ServerPlayer player) {
        ItemStack stack = BaseGadget.getGadget(player);
        if (stack.getItem() instanceof GadgetCutPaste || !(stack.getItem() instanceof GadgetCopyPaste)) {
            message(player, ExtraConstants.STRUCTURE_IMPORT_REQUIRES_COPY);
            return null;
        }
        if (stack.getItem() instanceof BuildersMultitool
                && MultitoolState.getActiveMode(stack) != MultitoolMode.COPY_PASTE) {
            message(player, ExtraConstants.STRUCTURE_IMPORT_REQUIRES_COPY);
            return null;
        }
        return stack;
    }

    private static boolean unavailable(ServerPlayer player, ItemStack gadget, boolean requireTemplate) {
        if (requireTemplate && !GadgetNBT.hasCopyUUID(gadget)) {
            message(player, ExtraConstants.NO_TEMPLATE);
            return true;
        }
        if (isCut(gadget) && ServerTickHandler.gadgetWorking(GadgetNBT.getUUID(gadget))) {
            message(player, ExtraConstants.BUSY);
            return true;
        }
        return false;
    }

    private static boolean isCut(ItemStack gadget) {
        return gadget.getItem() instanceof GadgetCutPaste
                || gadget.getItem() instanceof BuildersMultitool
                && MultitoolState.getActiveMode(gadget) == MultitoolMode.CUT_PASTE;
    }

    private static void message(ServerPlayer player, String key, Object... arguments) {
        player.sendOverlayMessage(Component.translatable(key, arguments));
    }
}
