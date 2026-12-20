package com.nstut.buildinggadgetsextra.client;

import com.direwolf20.buildinggadgets2.client.KeyBindings;
import com.direwolf20.buildinggadgets2.util.GadgetNBT;
import com.nstut.buildinggadgetsextra.client.ui.ProfileControls;
import com.nstut.buildinggadgetsextra.common.MultitoolMode;
import com.nstut.buildinggadgetsextra.item.MultitoolState;
import net.minecraft.client.Minecraft;
import com.nstut.buildinggadgetsextra.client.ui.ProfileControls.Status;
import com.nstut.openui.controls.IconWidget;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

/** Read the synchronized native profile, never predict a completed selection or cut. */
final class ToolHud {
    private static Status shape(ItemStack tool) {
        var mode=MultitoolState.getActiveMode(tool);
        if (mode==MultitoolMode.COPY_PASTE || mode==MultitoolMode.CUT_PASTE) return null;
        String settings=com.nstut.buildinggadgetsextra.workshop.Workshop.configured(tool);
        String name=com.nstut.buildinggadgetsextra.common.planner.WorkshopDraft.option(settings,"shape","");
        if (name.isEmpty()) return null;
        String size=com.nstut.buildinggadgetsextra.common.planner.WorkshopDraft.option(settings,"size","1,1,1");
        String shell=com.nstut.buildinggadgetsextra.common.planner.WorkshopDraft.option(settings,"shell","0");
        return new Status(Character.toUpperCase(name.charAt(0))+name.substring(1),size.replace(","," x "),
                shell.equals("0")?"Solid":"Shell "+shell,null);
    }

    static String title(ItemStack tool) {
        var mode=MultitoolState.getActiveMode(tool);
        String name=ProfileControls.name(mode);
        Status selected=shape(tool);
        if (selected!=null) return name+"  /  "+selected.action+"  /  "+selected.measure;
        if (mode==MultitoolMode.BUILD || mode==MultitoolMode.EXCHANGING)
            return name+"  /  "+GadgetNBT.getMode(tool).getId().getPath().replace('_',' ')+"  /  Range "+GadgetNBT.getToolRange(tool);
        if (mode==MultitoolMode.DESTRUCTION) return name+"  /  Depth "+GadgetNBT.getToolValue(tool,"depth");
        if (placing(tool)) return name+"  /  "+(mode==MultitoolMode.CUT_PASTE?"Place once":"Paste");
        var a=GadgetNBT.getCopyStartPos(tool);
        var b=GadgetNBT.getCopyEndPos(tool);
        if (a.equals(GadgetNBT.nullPos) || b.equals(GadgetNBT.nullPos)) return name+"  /  Corners";
        return name+"  /  "+(Math.abs(a.getX()-b.getX())+1)+" x "+(Math.abs(a.getY()-b.getY())+1)+" x "+(Math.abs(a.getZ()-b.getZ())+1);
    }

    static Status wheelDetail(ItemStack tool,String top,String fuzzy,String tiles) {
        Status selected=shape(tool);
        if (selected!=null) return selected;
        var mode=MultitoolState.getActiveMode(tool);
        if (mode==MultitoolMode.BUILD || mode==MultitoolMode.EXCHANGING) {
            var block=GadgetNBT.getGadgetBlockState(tool);
            var item=new ItemStack(block.getBlock().asItem());
            String option=mode==MultitoolMode.BUILD
                    ? "Place on top "+(GadgetNBT.getSetting(tool,top)?"on":"off")
                    : "Fuzzy match "+(GadgetNBT.getSetting(tool,fuzzy)?"on":"off");
            return new Status(Component.translatable(GadgetNBT.getMode(tool).i18n()).getString(),
                    "Range "+GadgetNBT.getToolRange(tool),block.isAir()?"Pick a block":option,
                    item.isEmpty()?null:IconWidget.of(item));
        }
        if (mode==MultitoolMode.DESTRUCTION) {
            int width=1+GadgetNBT.getToolValue(tool,"left")+GadgetNBT.getToolValue(tool,"right");
            int height=1+GadgetNBT.getToolValue(tool,"up")+GadgetNBT.getToolValue(tool,"down");
            return new Status(width+" x "+height+" face","Depth "+GadgetNBT.getToolValue(tool,"depth"),
                    GadgetNBT.getSetting(tool,tiles)?"Tiles included":"Skip tiles",null);
        }
        boolean move=mode==MultitoolMode.CUT_PASTE;
        if (placing(tool)) {
            var offset=GadgetNBT.getRelativePaste(tool);
            return Status.paste(move,offset.getX(),offset.getY(),offset.getZ());
        }
        var a=GadgetNBT.getCopyStartPos(tool);
        var b=GadgetNBT.getCopyEndPos(tool);
        if (a.equals(GadgetNBT.nullPos) || b.equals(GadgetNBT.nullPos))
            return new Status(move?"Cut":"Copy","Pick corner",a.equals(GadgetNBT.nullPos)?"1 of 2":"2 of 2",null);
        return Status.selection(move?"Review cut":"Copy",Math.abs(a.getX()-b.getX())+1,
                Math.abs(a.getY()-b.getY())+1,Math.abs(a.getZ()-b.getZ())+1);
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
        if (com.nstut.buildinggadgetsextra.workshop.Workshop.planned(tool,""))
            return use+(mode==MultitoolMode.DESTRUCTION?" Review removal":" Use")+"   "+menu+" Adjust";
        return menu+" Tools   /   Hold + point to switch";
    }
}
