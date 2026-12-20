package com.nstut.buildinggadgetsextra.client;

import com.direwolf20.buildinggadgets2.client.KeyBindings;
import com.direwolf20.buildinggadgets2.util.GadgetNBT;
import com.nstut.buildinggadgetsextra.client.ui.ProfileControls;
import com.nstut.buildinggadgetsextra.common.MultitoolMode;
import com.nstut.buildinggadgetsextra.item.MultitoolState;
import net.minecraft.client.Minecraft;
import net.minecraft.world.item.ItemStack;

/** Read the synchronized native profile, never predict a completed selection or cut. */
final class ToolHud {
    static String title(ItemStack tool) {
        var mode=MultitoolState.getActiveMode(tool);
        String name=ProfileControls.name(mode);
        if (mode==MultitoolMode.BUILD || mode==MultitoolMode.EXCHANGING)
            return name+"  /  "+GadgetNBT.getMode(tool).getId().getPath().replace('_',' ')+"  /  Range "+GadgetNBT.getToolRange(tool);
        if (mode==MultitoolMode.DESTRUCTION) return name+"  /  Depth "+GadgetNBT.getToolValue(tool,"depth");
        if (placing(tool)) return name+"  /  "+(mode==MultitoolMode.CUT_PASTE?"Place once":"Paste");
        var a=GadgetNBT.getCopyStartPos(tool);
        var b=GadgetNBT.getCopyEndPos(tool);
        if (a.equals(GadgetNBT.nullPos) || b.equals(GadgetNBT.nullPos)) return name+"  /  Corners";
        return name+"  /  "+(Math.abs(a.getX()-b.getX())+1)+" x "+(Math.abs(a.getY()-b.getY())+1)+" x "+(Math.abs(a.getZ()-b.getZ())+1);
    }

    static String wheelDetail(ItemStack tool) {
        var mode=MultitoolState.getActiveMode(tool);
        if (mode==MultitoolMode.BUILD || mode==MultitoolMode.EXCHANGING)
            return "Range "+GadgetNBT.getToolRange(tool);
        if (mode==MultitoolMode.DESTRUCTION) {
            int width=1+GadgetNBT.getToolValue(tool,"left")+GadgetNBT.getToolValue(tool,"right");
            int height=1+GadgetNBT.getToolValue(tool,"up")+GadgetNBT.getToolValue(tool,"down");
            int depth=GadgetNBT.getToolValue(tool,"depth");
            String dimensions=width+"x"+height+"x"+depth;
            return dimensions.length()<=8?dimensions:"Depth "+depth;
        }
        if (placing(tool)) return mode==MultitoolMode.CUT_PASTE?"Paste x1":"Paste";
        var a=GadgetNBT.getCopyStartPos(tool);
        var b=GadgetNBT.getCopyEndPos(tool);
        if (a.equals(GadgetNBT.nullPos)) return "Corner 1";
        if (b.equals(GadgetNBT.nullPos)) return "Corner 2";
        if (mode==MultitoolMode.CUT_PASTE) return "Cut ready";
        String size=(Math.abs(a.getX()-b.getX())+1)+"x"+(Math.abs(a.getY()-b.getY())+1)+"x"+(Math.abs(a.getZ()-b.getZ())+1);
        return size.length()<=8?size:"Selected";
    }

    private static boolean placing(ItemStack tool) {
        return MultitoolState.getActiveMode(tool)==MultitoolMode.CUT_PASTE ? GadgetNBT.hasCopyUUID(tool)
                : GadgetNBT.getMode(tool).getId().getPath().equals("paste");
    }

    static String hint(ItemStack tool) {
        var mode=MultitoolState.getActiveMode(tool);
        var keys=Minecraft.getInstance().options;
        String menu=KeyBindings.menuSettings.getTranslatedKeyMessage().getString();
        String use=keys.keyUse.getTranslatedKeyMessage().getString();
        if (mode==MultitoolMode.COPY_PASTE || mode==MultitoolMode.CUT_PASTE) {
            if (placing(tool)) return use+" Place   "+menu+" Adjust";
            if (GadgetNBT.getCopyStartPos(tool).equals(GadgetNBT.nullPos)) return use+" First corner";
            if (GadgetNBT.getCopyEndPos(tool).equals(GadgetNBT.nullPos))
                return keys.keyShift.getTranslatedKeyMessage().getString()+" + "+use+" Other corner";
            return menu+(mode==MultitoolMode.CUT_PASTE?" Review cut":" Paste or move");
        }
        return menu+" Tools   /   Hold + point to switch";
    }
}
