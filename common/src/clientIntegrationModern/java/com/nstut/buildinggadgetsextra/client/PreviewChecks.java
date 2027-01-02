package com.nstut.buildinggadgetsextra.client;

import com.direwolf20.buildinggadgets2.client.renderer.VBORenderer;
import com.direwolf20.buildinggadgets2.common.worlddata.BG2DataClient;
import com.direwolf20.buildinggadgets2.util.GadgetNBT;
import com.nstut.buildinggadgetsextra.clienttest.ModernServerRangeObserver;
import net.minecraft.client.Minecraft;
import net.minecraft.world.level.block.Blocks;

import com.nstut.buildinggadgetsextra.item.MultitoolState;
import com.nstut.buildinggadgetsextra.common.planner.LiveModifiers;

public final class PreviewChecks {
    public static boolean ready(net.minecraft.world.item.ItemStack stack,int ticks) {
        var client=Minecraft.getInstance();
        if (ticks==0) {
            // A failed run may have left an array enabled in the reusable test save.
            var server=client.getSingleplayerServer();
            var id=client.player.getUUID();
            if(server!=null) server.execute(()->{
                var player=server.getPlayerList().getPlayer(id);
                if (player!=null) MultitoolState.setLiveModifiers(player.getMainHandItem(),LiveModifiers.NONE);
            });
            client.getConnection().sendCommand("bge reset");
        }
        // A missing remote chunk reads as air. Require evidence that this
        // connection received the server's cleared fixture before testing it.
        if (!client.level.getBlockState(ModernServerRangeObserver.TERRAIN_MARKER).is(Blocks.DIAMOND_BLOCK)) {
            if (ticks == 200) System.out.println("[BGE client integration] awaiting preview terrain at " + client.player.position());
            return false;
        }
        return !(ticks<40 || client.getOverlay()!=null || MultitoolState.getLiveModifiers(stack).enabled()
                || com.nstut.buildinggadgetsextra.workshop.Workshop.planned(stack,""));
    }
    // Exercise the survival display without changing the integration player's game mode or inventory.
    public static void energyBar(WorkshopScreen screen,int x,int y,Runnable frame) {
        var bar=screen.view.previewBar();
        bar.show(194,3880,3000,false,null,com.nstut.openui.api.VStack::new);
        frame.run();
        screen.uiRuntime().root().preRender(x,y);
        bar.tick();
        frame.run();
    }

    public static void draft() { check(false); }
    public static boolean rendered() {
        var preview=WorkshopPreview.active(Minecraft.getInstance().player.getMainHandItem());
        if (preview==null) return false;
        var model=preview.model();
        return !model.isEmpty() && VBORenderer.copyPasteUUIDCache.equals(GadgetNBT.getCopyUUID(model));
    }
    private static java.util.List<net.minecraft.core.BlockPos> expected;
    public static void useLiveModel() {
        check(true);
        var mc=Minecraft.getInstance();
        if (mc.screen!=null) throw new IllegalStateException("Expected closed editor");
        var model=WorkshopPreview.active(mc.player.getMainHandItem()).model();
        var origin=GadgetNBT.getAnchorPos(model).above();
        expected=BG2DataClient.getLookupFromUUID(GadgetNBT.getUUID(model)).stream()
                .map(cell->origin.offset(cell.pos)).toList();
        System.out.println("[BGE client integration] preview cells " + expected);
        if (expected.stream().anyMatch(pos->!mc.level.hasChunkAt(pos) || !mc.level.getBlockState(pos).isAir()))
            throw new IllegalStateException("Preview placed blocks before use");
        mc.gameMode.useItem(mc.player,net.minecraft.world.InteractionHand.MAIN_HAND);
    }

    public static boolean placed(int elapsedTicks) {
        var mc=Minecraft.getInstance();
        // A dedicated server can trail the client by several hundred ticks
        // while loading terrain. Observe the original click, never replay it.
        if (expected.stream().anyMatch(pos->!mc.level.hasChunkAt(pos) || !mc.level.getBlockState(pos).is(Blocks.STONE))) {
            if (elapsedTicks >= 30 * 20) throw new IllegalStateException("Right-click preview not synchronized: "
                    + expected.stream().map(pos -> pos + "=" + (mc.level.hasChunkAt(pos)
                        ? mc.level.getBlockState(pos).toString() : "unloaded")).toList());
            return false;
        }
        var server=mc.getSingleplayerServer();
        var done=expected;
        if(server!=null) server.execute(()->done.forEach(pos->server.overworld().setBlockAndUpdate(pos,Blocks.AIR.defaultBlockState())));
        System.out.println("[BGE client integration] Right-click matched both BG2 model cells");
        return true;
    }
    private static void check(boolean reviewed) {
        var held=Minecraft.getInstance().player.getMainHandItem();
        var preview=WorkshopPreview.active(held);
        if (preview==null) throw new IllegalStateException("No active BG2 preview, reviewed="+reviewed);
        var model=preview.model();
        if (model.isEmpty() || !VBORenderer.copyPasteUUIDCache.equals(GadgetNBT.getCopyUUID(model)))
            throw new IllegalStateException("BG2 did not render the active model, reviewed="+reviewed);
        var id=GadgetNBT.getUUID(model);
        var data=BG2DataClient.getLookupFromUUID(id);
        if (id.equals(GadgetNBT.getUUID(held)) || data==null || (reviewed?data.size()!=2:data.size()<10)
                || data.stream().anyMatch(cell->!cell.state.is(reviewed?Blocks.STONE:Blocks.GOLD_BLOCK)))
            throw new IllegalStateException("Unexpected model contents or shared gadget ID");
    }
}
