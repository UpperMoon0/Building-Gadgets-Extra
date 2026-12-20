package com.nstut.buildinggadgetsextra.network;

import com.nstut.buildinggadgetsextra.common.ExtraConstants;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

public final class ExtraNetwork {
    private static final String VERSION = "10";
    private static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
            ResourceLocation.fromNamespaceAndPath(ExtraConstants.MOD_ID, "main"),
            () -> VERSION, VERSION::equals, VERSION::equals);

    private ExtraNetwork() {}

    public static void register() {
        CHANNEL.registerMessage(10, com.nstut.buildinggadgetsextra.workshop.PlanPreview.class,
                com.nstut.buildinggadgetsextra.workshop.PlanPreview::write,
                com.nstut.buildinggadgetsextra.workshop.PlanPreview::read, (packet,supplier)->{
                    var context=supplier.get();
                    context.enqueueWork(()->net.minecraftforge.fml.DistExecutor.unsafeRunWhenOn(
                            net.minecraftforge.api.distmarker.Dist.CLIENT,()->()->com.nstut.buildinggadgetsextra.client.WorkshopPreview.receive(packet)));
                    context.setPacketHandled(true);
                }, java.util.Optional.of(net.minecraftforge.network.NetworkDirection.PLAY_TO_CLIENT));
        CHANNEL.registerMessage(9, MultitoolCutSelectionPacket.class,
                MultitoolCutSelectionPacket::encode, MultitoolCutSelectionPacket::decode,
                MultitoolCutSelectionPacket::handle, java.util.Optional.of(net.minecraftforge.network.NetworkDirection.PLAY_TO_SERVER));
        CHANNEL.registerMessage(8, ModifierPacket.class, ModifierPacket::encode, ModifierPacket::decode, ModifierPacket::handle,
                java.util.Optional.of(net.minecraftforge.network.NetworkDirection.PLAY_TO_SERVER));
        CHANNEL.registerMessage(0, MirrorPacket.class,
                MirrorPacket::encode, MirrorPacket::decode, MirrorPacket::handle);
        CHANNEL.registerMessage(1, StructureFilePacket.class,
                StructureFilePacket::encode, StructureFilePacket::decode, StructureFilePacket::handle);
        CHANNEL.registerMessage(2, StructureUploadPacket.class,
                StructureUploadPacket::encode, StructureUploadPacket::decode, StructureUploadPacket::handle);
        CHANNEL.registerMessage(3, StructureDownloadPacket.class,
                StructureDownloadPacket::encode, StructureDownloadPacket::decode, StructureDownloadPacket::handle);
        CHANNEL.registerMessage(4, MultitoolSelectionPacket.class,
                MultitoolSelectionPacket::encode, MultitoolSelectionPacket::decode, MultitoolSelectionPacket::handle);
        CHANNEL.registerMessage(5, MultitoolCutPacket.class,
                MultitoolCutPacket::encode, MultitoolCutPacket::decode, MultitoolCutPacket::handle);
        CHANNEL.registerMessage(6, MultitoolRangePacket.class,
                MultitoolRangePacket::encode, MultitoolRangePacket::decode, MultitoolRangePacket::handle);
        CHANNEL.registerMessage(7, CopyDataPacket.class, CopyDataPacket::encode, CopyDataPacket::decode,
                CopyDataPacket::handle, java.util.Optional.of(net.minecraftforge.network.NetworkDirection.PLAY_TO_CLIENT));
    }

    public static void sendToServer(MultitoolCutSelectionPacket packet) { CHANNEL.sendToServer(packet); }
    public static void sendToServer(ModifierPacket packet) { CHANNEL.sendToServer(packet); }
    public static void sendToServer(MirrorPacket packet) { CHANNEL.sendToServer(packet); }
    public static void sendToServer(StructureFilePacket packet) { CHANNEL.sendToServer(packet); }
    public static void sendToServer(StructureUploadPacket packet) { CHANNEL.sendToServer(packet); }
    public static void sendToServer(MultitoolSelectionPacket packet) { CHANNEL.sendToServer(packet); }
    public static void sendToServer(MultitoolCutPacket packet) { CHANNEL.sendToServer(packet); }
    public static void sendToServer(MultitoolRangePacket packet) { CHANNEL.sendToServer(packet); }
    public static void sendToPlayer(ServerPlayer player, com.nstut.buildinggadgetsextra.workshop.PlanPreview packet) {
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player),packet);
    }
    public static void sendToPlayer(ServerPlayer player, CopyDataPacket packet) {
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), packet);
    }
    public static void sendToPlayer(ServerPlayer player, StructureDownloadPacket packet) {
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), packet);
    }
}
