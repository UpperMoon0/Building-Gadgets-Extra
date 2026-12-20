package com.nstut.buildinggadgetsextra.client;

import com.direwolf20.buildinggadgets2.client.events.RenderLevelLast;
import com.direwolf20.buildinggadgets2.client.renderer.DestructionRenderer;
import com.direwolf20.buildinggadgets2.client.renderer.VBORenderer;
import com.direwolf20.buildinggadgets2.setup.Registration;
import com.direwolf20.buildinggadgets2.util.GadgetNBT;
import com.nstut.buildinggadgetsextra.common.MultitoolMode;
import com.nstut.buildinggadgetsextra.item.MultitoolState;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;

public final class MultitoolPreviewRenderer {
    private MultitoolPreviewRenderer() {
    }

    public static void render(RenderLevelStageEvent event, Player player, ItemStack multitool) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS) return;
        var preview=WorkshopPreview.active(multitool);
        if (preview!=null) {
            ItemStack model=preview.model();
            if (!model.isEmpty()) {
                VBORenderer.buildRender(event,player,model);
                VBORenderer.drawRender(event,player,model);
            }
            if (!preview.markers.isEmpty()) {
                var mc=net.minecraft.client.Minecraft.getInstance();
                var camera=mc.gameRenderer.getMainCamera().getPosition();
                var pose=event.getPoseStack();
                var buffers=mc.renderBuffers().bufferSource();
                var layer=com.direwolf20.buildinggadgets2.client.renderer.OurRenderTypes.MissingBlockOverlay;
                var builder=buffers.getBuffer(layer);
                pose.pushPose();
                try {
                    pose.translate(-camera.x(),-camera.y(),-camera.z());
                    for (var cell:preview.markers) {
                        int color=preview.color(cell);
                        com.direwolf20.buildinggadgets2.client.renderer.MyRenderMethods.renderBoxSolid(
                                pose.last().pose(),builder,cell.pos(),(color>>16)/255f,((color>>8)&255)/255f,(color&255)/255f,0.35f);
                    }
                } finally {
                    pose.popPose();
                    buffers.endBatch(layer);
                }
            }
            return;
        }
        MultitoolMode mode = MultitoolState.getActiveMode(multitool);
        Item delegate = switch (mode) {
            case BUILD -> Registration.Building_Gadget.get();
            case EXCHANGING -> Registration.Exchanging_Gadget.get();
            case COPY_PASTE -> Registration.CopyPaste_Gadget.get();
            case CUT_PASTE -> Registration.CutPaste_Gadget.get();
            case DESTRUCTION -> Registration.Destruction_Gadget.get();
        };
        ItemStack view = new ItemStack(delegate);
        view.applyComponents(multitool.getComponentsPatch());

        if (mode == MultitoolMode.DESTRUCTION) {
            DestructionRenderer.render(event, player, view);
        } else {
            VBORenderer.buildRender(event, player, view);
            VBORenderer.drawRender(event, player, view);
        }

        BlockPos anchor = GadgetNBT.getAnchorPos(multitool);
        if (anchor != null && !anchor.equals(GadgetNBT.nullPos)) {
            RenderLevelLast.renderSelectedBlock(event, anchor);
        }
    }
}
