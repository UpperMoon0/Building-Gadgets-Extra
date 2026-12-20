package com.nstut.buildinggadgetsextra.client;

import com.nstut.buildinggadgetsextra.mixin.SelectionScreenAccessor;
import com.nstut.buildinggadgetsextra.mixin.DestructionGUIAccessor;

import com.direwolf20.buildinggadgets.client.KeyBindings;
import com.direwolf20.buildinggadgets.common.items.AbstractGadget;
import com.nstut.buildinggadgetsextra.common.ExtraConstants;
import com.nstut.buildinggadgetsextra.item.BuildersMultitool;
import net.minecraft.client.Minecraft;
import net.minecraft.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid=ExtraConstants.MOD_ID,value=Dist.CLIENT)
public final class LegacyMultitoolClientEvents {
    @SubscribeEvent
    public static void onGadgetScreen(net.minecraftforge.client.event.GuiOpenEvent event) {
        Object screen=event.getGui();
        ItemStack owner;
        if (screen instanceof SelectionScreenAccessor)
            owner=((SelectionScreenAccessor)screen).buildingGadgetsExtra$selectionTool();
        else if (screen instanceof DestructionGUIAccessor)
            owner=((DestructionGUIAccessor)screen).buildingGadgetsExtra$getTool();
        else return;
        if (owner.getItem() instanceof BuildersMultitool)
            event.setGui(new LegacyMultitoolScreen(owner).settingsPage());
    }

    @SubscribeEvent
    public static void onSave(net.minecraftforge.client.event.ClientChatReceivedEvent event) {
        net.minecraft.client.gui.screen.Screen screen=net.minecraft.client.Minecraft.getInstance().screen;
        if(screen instanceof LegacyWorkshopScreen && ((LegacyWorkshopScreen)screen).response(event.getMessage())) event.setCanceled(true);
    }

    private LegacyMultitoolClientEvents() {}
    @SubscribeEvent
    public static void hud(net.minecraftforge.client.event.RenderGameOverlayEvent.Post event) {
        Minecraft mc=Minecraft.getInstance();
        if (event.getType()!=net.minecraftforge.client.event.RenderGameOverlayEvent.ElementType.ALL
                || mc.player==null || mc.screen!=null || mc.options.hideGui) return;
        ItemStack held=mc.player.getMainHandItem();
        if (!(held.getItem() instanceof BuildersMultitool)) return;
        com.nstut.buildinggadgetsextra.common.MultitoolMode mode=
                com.nstut.buildinggadgetsextra.item.MultitoolState.getActiveMode(held);
        String title=com.nstut.buildinggadgetsextra.client.ui.ProfileControls.name(mode);
        String hint=KeyBindings.menuSettings.getTranslatedKeyMessage().getString()+" Tools";
        if (mode==com.nstut.buildinggadgetsextra.common.MultitoolMode.CUT_PASTE)
            hint+=held.hasTag() && held.getTag().getBoolean("cutBufferActive")?"  /  Place once":"  /  Select area";
        else if(mode==com.nstut.buildinggadgetsextra.common.MultitoolMode.COPY_PASTE)
            hint+="  /  F6 in menu for Library";
        else if(mode!=com.nstut.buildinggadgetsextra.common.MultitoolMode.DESTRUCTION)
            hint+="  /  F6 for tool options";
        net.minecraft.client.gui.AbstractGui.fill(event.getMatrixStack(),6,6,mc.font.width(hint)+22,35,0xD7101923);
        mc.font.draw(event.getMatrixStack(),title,14,11,0xFF86F5D6);
        mc.font.draw(event.getMatrixStack(),hint,14,22,0xFFF1F7FB);
    }

    @SubscribeEvent(priority=EventPriority.HIGHEST)
    public static void tick(TickEvent.ClientTickEvent event){
        if(event.phase!=TickEvent.Phase.END)return;
        ClientStructureFiles.tick();
        Minecraft mc=Minecraft.getInstance();if(mc.player==null||mc.screen!=null)return;
        ItemStack stack=AbstractGadget.getGadget(mc.player);
        if(stack.getItem() instanceof BuildersMultitool&&KeyBindings.menuSettings.consumeClick())mc.setScreen(new LegacyMultitoolScreen(stack).quickWheel());
    }
}
