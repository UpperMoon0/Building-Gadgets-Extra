package com.nstut.buildinggadgetsextra.network;

import com.nstut.buildinggadgetsextra.common.ExtraConstants;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import com.nstut.buildinggadgetsextra.workshop.PlanPreview;

public record PreviewPayload(PlanPreview plan) implements CustomPacketPayload {
    public static final Type<PreviewPayload> TYPE=new Type<>(
            ResourceLocation.fromNamespaceAndPath(ExtraConstants.MOD_ID,"plan_preview"));
    public static final StreamCodec<RegistryFriendlyByteBuf,PreviewPayload> STREAM_CODEC=StreamCodec.of(
            (buf,value)->value.plan.write(buf),buf->new PreviewPayload(PlanPreview.read(buf)));
    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
}
