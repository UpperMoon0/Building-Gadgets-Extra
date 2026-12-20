package com.nstut.buildinggadgetsextra.client;

import com.direwolf20.buildinggadgets2.client.renderer.VBORenderer;
import com.direwolf20.buildinggadgets2.common.worlddata.BG2DataClient;
import com.direwolf20.buildinggadgets2.util.GadgetNBT;
import net.minecraft.client.Minecraft;
import net.minecraft.world.level.block.Blocks;

public final class PreviewChecks {
    public static void draft() { check(false); }
    public static boolean rendered() {
        var preview=WorkshopPreview.active(Minecraft.getInstance().player.getMainHandItem());
        if (preview==null) return false;
        var model=preview.model();
        return !model.isEmpty() && VBORenderer.copyPasteUUIDCache.equals(GadgetNBT.getCopyUUID(model));
    }
    public static void reviewed() { check(true); }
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
