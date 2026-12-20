package com.nstut.buildinggadgetsextra.structure;

import com.direwolf20.buildinggadgets.common.blocks.OurBlocks;
import com.direwolf20.buildinggadgets.common.capability.CapabilityTemplate;
import com.direwolf20.buildinggadgets.common.items.AbstractGadget;
import com.direwolf20.buildinggadgets.common.items.GadgetCopyPaste;
import com.direwolf20.buildinggadgets.common.tainted.building.BlockData;
import com.direwolf20.buildinggadgets.common.tainted.building.Region;
import com.direwolf20.buildinggadgets.common.tainted.building.tilesupport.NBTTileEntityData;
import com.direwolf20.buildinggadgets.common.tainted.building.tilesupport.TileSupport;
import com.direwolf20.buildinggadgets.common.tainted.template.ITemplateKey;
import com.direwolf20.buildinggadgets.common.tainted.template.ITemplateProvider;
import com.direwolf20.buildinggadgets.common.tainted.template.TemplateHeader;
import com.google.common.collect.ImmutableMap;
import com.google.common.collect.ImmutableSet;
import com.nstut.buildinggadgetsextra.common.ExtraConstants;
import com.nstut.buildinggadgetsextra.common.StructureUploadPolicy;
import com.nstut.buildinggadgetsextra.common.MultitoolMode;
import com.nstut.buildinggadgetsextra.common.StructureLimits;
import com.nstut.buildinggadgetsextra.setup.ExtraConfig;
import com.nstut.buildinggadgetsextra.item.BuildersMultitool;
import com.nstut.buildinggadgetsextra.item.MultitoolState;
import com.nstut.buildinggadgetsextra.mixin.TemplateAccessor;
import com.nstut.buildinggadgetsextra.mixin.VanillaPaletteAccessor;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.CropsBlock;
import net.minecraft.block.DoorBlock;
import net.minecraft.block.DoublePlantBlock;
import net.minecraft.block.FlowingFluidBlock;
import net.minecraft.entity.player.ServerPlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.CompoundNBT;
import net.minecraft.nbt.CompressedStreamTools;
import net.minecraft.nbt.NBTSizeTracker;
import net.minecraft.state.Property;
import net.minecraft.state.properties.BlockStateProperties;
import net.minecraft.state.properties.DoubleBlockHalf;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.TranslationTextComponent;
import net.minecraft.world.gen.feature.template.Template;
import net.minecraftforge.fml.network.PacketDistributor;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.zip.GZIPInputStream;

public final class NativeStructureBridge {
    // Mirrors InventoryHelper's Copy/Paste state cleanup. External NBT must not bypass the
    // same state restrictions that native world-copy applies before a template is created.
    private static final Set<Property<?>> UNSAFE_IMPORTED_PROPERTIES = ImmutableSet.<Property<?>>builder()
            .add(CropsBlock.AGE)
            .add(DoublePlantBlock.HALF)
            .add(BlockStateProperties.WATERLOGGED)
            .build();

    private NativeStructureBridge() {}

    public static byte[] exportStructure(ServerPlayerEntity player, String name) {
        Context c = context(player, false);
        if (c == null) return null;
        com.direwolf20.buildinggadgets.common.tainted.template.Template source = c.provider.getTemplateForKey(c.key);
        Map<BlockPos, BlockData> map = ((TemplateAccessor) (Object) source).buildingGadgetsExtra$getMap();
        if (map.isEmpty()) {
            message(player, ExtraConstants.NO_TEMPLATE);
            return null;
        }

        int minX = Integer.MAX_VALUE, minY = Integer.MAX_VALUE, minZ = Integer.MAX_VALUE;
        int maxX = Integer.MIN_VALUE, maxY = Integer.MIN_VALUE, maxZ = Integer.MIN_VALUE;
        for (BlockPos p : map.keySet()) {
            minX = Math.min(minX, p.getX()); minY = Math.min(minY, p.getY()); minZ = Math.min(minZ, p.getZ());
            maxX = Math.max(maxX, p.getX()); maxY = Math.max(maxY, p.getY()); maxZ = Math.max(maxZ, p.getZ());
        }

        List<Template.BlockInfo> blocks = new ArrayList<>(map.size());
        for (Map.Entry<BlockPos, BlockData> e : map.entrySet()) {
            CompoundNBT nbt = null;
            if (e.getValue().getTileData() instanceof NBTTileEntityData) {
                nbt = ((NBTTileEntityData) e.getValue().getTileData()).getNBT().copy();
                nbt.remove("x"); nbt.remove("y"); nbt.remove("z");
            }
            blocks.add(new Template.BlockInfo(e.getKey().offset(-minX, -minY, -minZ), e.getValue().getState(), nbt));
        }

        Template template = new Template();
        template.palettes.add(VanillaPaletteAccessor.buildingGadgetsExtra$create(blocks));
        template.size = new BlockPos(maxX - minX + 1, maxY - minY + 1, maxZ - minZ + 1);
        template.setAuthor(player.getGameProfile().getName());
        try {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            CompressedStreamTools.writeCompressed(template.save(new CompoundNBT()), out);
            byte[] bytes = out.toByteArray();
            if (bytes.length > ExtraConstants.MAX_STRUCTURE_FILE_BYTES) {
                message(player, ExtraConstants.STRUCTURE_TOO_LARGE, name);
                return null;
            }
            return bytes;
        } catch (Exception e) {
            message(player, ExtraConstants.STRUCTURE_SAVE_FAILED, name);
            return null;
        }
    }

    public static boolean isUploadOperator(ServerPlayerEntity player) {
        return player.hasPermissions(2);
    }

    public static void denyUpload(ServerPlayerEntity player) {
        message(player, ExtraConstants.STRUCTURE_UPLOAD_DENIED);
    }

    private static boolean allowImport(ServerPlayerEntity player) {
        if (StructureUploadPolicy.current().allows(player.getUUID(), isUploadOperator(player))) return true;
        denyUpload(player);
        return false;
    }

    public static void importStructure(ServerPlayerEntity player, String name, byte[] bytes) {
        if (!allowImport(player)) return;
        Context c = context(player, true);
        if (c == null) return;
        final Template template;
        try (DataInputStream input = new DataInputStream(
                new GZIPInputStream(new ByteArrayInputStream(bytes)))) {
            CompoundNBT root = CompressedStreamTools.read(
                    input, new NBTSizeTracker(ExtraConstants.MAX_STRUCTURE_NBT_BYTES));
            template = player.getServer().getStructureManager().readStructure(root);
        } catch (Exception e) {
            message(player, ExtraConstants.STRUCTURE_LOAD_FAILED, name);
            return;
        }

        if (template.palettes.isEmpty()
                || template.getSize().getX() <= 0 || template.getSize().getY() <= 0 || template.getSize().getZ() <= 0) {
            message(player, ExtraConstants.STRUCTURE_LOAD_FAILED, name);
            return;
        }
        int sizeX = template.getSize().getX();
        int sizeY = template.getSize().getY();
        int sizeZ = template.getSize().getZ();
        long volume = StructureLimits.checkedVolume(sizeX, sizeY, sizeZ, ExtraConfig.maxCopyVolume());
        if (volume < 0) {
            message(player, ExtraConstants.STRUCTURE_TOO_LARGE, name);
            return;
        }

        List<Template.BlockInfo> paletteBlocks = template.palettes.get(0).blocks();
        if (!StructureLimits.validPaletteEntryCount(paletteBlocks.size(), volume, ExtraConfig.maxCopyVolume())) {
            message(player, ExtraConstants.STRUCTURE_TOO_LARGE, name);
            return;
        }
        Map<BlockPos, Template.BlockInfo> nativeBlocks = new HashMap<>();
        for (Template.BlockInfo info : paletteBlocks) {
            if (!StructureLimits.isWithinBounds(info.pos.getX(), info.pos.getY(), info.pos.getZ(), sizeX, sizeY, sizeZ)) {
                message(player, ExtraConstants.STRUCTURE_LOAD_FAILED, name);
                return;
            }
            nativeBlocks.put(info.pos, info);
        }

        boolean strippedBlockEntityData = false;
        ImmutableMap.Builder<BlockPos, BlockData> builder = ImmutableMap.builder();
        BlockPos max = new BlockPos(sizeX - 1, sizeY - 1, sizeZ - 1);
        for (BlockPos p : BlockPos.betweenClosed(BlockPos.ZERO, max)) {
            Template.BlockInfo info = nativeBlocks.get(p);
            if (info == null) {
                builder.put(p.immutable(), BlockData.AIR);
                continue;
            }

            strippedBlockEntityData |= info.nbt != null;
            BlockState imported = cleanImportedState(c.gadget, info.state);
            builder.put(p.immutable(), imported.isAir()
                    ? BlockData.AIR
                    : new BlockData(imported, TileSupport.dummyTileEntityData()));
        }

        Region bounds = new Region(BlockPos.ZERO, max);
        TemplateHeader header = TemplateHeader.builder(bounds)
                .name(name).author(player.getGameProfile().getName()).build();
        if (!allowImport(player)) return;
        c.provider.setTemplate(c.key,
                new com.direwolf20.buildinggadgets.common.tainted.template.Template(builder.build(), header).normalize());
        c.provider.requestRemoteUpdate(c.key, PacketDistributor.PLAYER.with(() -> player));
        message(player, strippedBlockEntityData
                ? ExtraConstants.STRUCTURE_BLOCK_ENTITY_STRIPPED
                : ExtraConstants.STRUCTURE_LOADED, name);
    }

    private static BlockState cleanImportedState(ItemStack gadget, BlockState source) {
        if (source.is(Blocks.STRUCTURE_VOID)
                || source.getBlock() == OurBlocks.CONSTRUCTION_BLOCK.get()
                || source.getBlock() instanceof FlowingFluidBlock
                || !((GadgetCopyPaste) gadget.getItem()).isAllowedBlock(source.getBlock())
                || source.getBlock() instanceof DoorBlock
                    && source.getValue(BlockStateProperties.DOUBLE_BLOCK_HALF) == DoubleBlockHalf.UPPER) {
            return Blocks.AIR.defaultBlockState();
        }

        BlockState placeState = source.getBlock().defaultBlockState();
        for (Property<?> property : placeState.getProperties()) {
            if (!UNSAFE_IMPORTED_PROPERTIES.contains(property)) {
                placeState = applyProperty(placeState, source, property);
            }
        }
        return placeState;
    }

    private static <T extends Comparable<T>> BlockState applyProperty(BlockState target, BlockState source, Property<T> property) {
        return target.setValue(property, source.getValue(property));
    }

    private static Context context(ServerPlayerEntity player, boolean importing) {
        ItemStack gadget = AbstractGadget.getGadget(player);
        if (!(gadget.getItem() instanceof GadgetCopyPaste)) return null;
        if (importing && gadget.getItem() instanceof BuildersMultitool
                && MultitoolState.getActiveMode(gadget) != MultitoolMode.COPY_PASTE) {
            message(player, ExtraConstants.STRUCTURE_IMPORT_REQUIRES_COPY);
            return null;
        }
        ITemplateProvider provider = player.level.getCapability(CapabilityTemplate.TEMPLATE_PROVIDER_CAPABILITY).orElse(null);
        ITemplateKey key = gadget.getCapability(CapabilityTemplate.TEMPLATE_KEY_CAPABILITY).orElse(null);
        return provider == null || key == null ? null : new Context(provider, key, gadget);
    }

    private static void message(ServerPlayerEntity player, String key, Object... args) {
        player.displayClientMessage(new TranslationTextComponent(key, args), true);
    }

    private static final class Context {
        final ITemplateProvider provider;
        final ITemplateKey key;
        final ItemStack gadget;

        Context(ITemplateProvider provider, ITemplateKey key, ItemStack gadget) {
            this.provider = provider;
            this.key = key;
            this.gadget = gadget;
        }
    }
}
