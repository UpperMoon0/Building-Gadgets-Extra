package com.nstut.buildinggadgetsextra.client;

import com.nstut.buildinggadgetsextra.mixin.SelectionScreenAccessor;
import com.nstut.buildinggadgetsextra.mixin.DestructionGUIAccessor;

import com.direwolf20.buildinggadgets2.client.KeyBindings;
import com.direwolf20.buildinggadgets2.common.items.BaseGadget;
import com.direwolf20.buildinggadgets2.util.GadgetNBT;
import com.nstut.buildinggadgetsextra.common.ExtraConstants;
import com.nstut.buildinggadgetsextra.common.MultitoolRangePolicy;
import com.nstut.buildinggadgetsextra.item.BuildersMultitool;
import com.nstut.buildinggadgetsextra.item.MultitoolState;
import com.nstut.buildinggadgetsextra.network.ExtraNetwork;
import com.nstut.buildinggadgetsextra.network.MultitoolRangePacket;
import com.nstut.buildinggadgetsextra.setup.ExtraConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.OptionalInt;

@Mod.EventBusSubscriber(modid = ExtraConstants.MOD_ID, value = Dist.CLIENT)
public final class MultitoolClientEvents {
    private MultitoolClientEvents() {}

    @SubscribeEvent
    public static void onGadgetScreen(net.minecraftforge.client.event.ScreenEvent.Opening event) {
        Object screen=event.getNewScreen();
        ItemStack owner;
        if (screen instanceof SelectionScreenAccessor)
            owner=((SelectionScreenAccessor)screen).buildingGadgetsExtra$selectionTool();
        else if (screen instanceof DestructionGUIAccessor)
            owner=((DestructionGUIAccessor)screen).buildingGadgetsExtra$getTool();
        else return;
        if (owner.getItem() instanceof BuildersMultitool)
            event.setNewScreen(new MultitoolRadialScreen(owner).settingsPage());
    }

    @SubscribeEvent
    public static void onReview(net.minecraftforge.client.event.ClientChatReceivedEvent event) {
        if (event.isSystem() && Minecraft.getInstance().screen instanceof WorkshopScreen inspector) {
            if (inspector.response(event.getMessage())) event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onHud(net.minecraftforge.client.event.RenderGuiEvent.Post event) {
        var mc=Minecraft.getInstance();
        if (mc.player==null || mc.screen!=null || mc.options.hideGui) return;
        var held=mc.player.getMainHandItem();
        if (!(held.getItem() instanceof BuildersMultitool)) return;
        var gfx=event.getGuiGraphics();
        String title=ToolHud.title(held);
        String next=ToolHud.hint(held);
        int w=Math.max(mc.font.width(title),mc.font.width(next))+16;
        gfx.fill(6,6,6+w,35,0xD7101923);
        gfx.fill(6,6,8,35,0xFF72F2CA);
        com.nstut.openui.api.UiRender.text(gfx,mc.font,title,14,11,0xFF86F5D6);
        com.nstut.openui.api.UiRender.text(gfx,mc.font,next,14,22,0xFFF1F7FB);
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        ClientStructureFiles.tick();
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player == null || minecraft.screen != null) return;
        ItemStack stack = BaseGadget.getGadget(minecraft.player);
        if (!(stack.getItem() instanceof BuildersMultitool)) return;

        if (KeyBindings.menuSettings.consumeClick()) {
            minecraft.setScreen(new MultitoolRadialScreen(stack).quickWheel());
            return;
        }
        if (KeyBindings.range.consumeClick()) {
            OptionalInt nextRange = MultitoolRangePolicy.next(
                    MultitoolState.getActiveMode(stack),
                    GadgetNBT.getToolRange(stack),
                    ExtraConfig.multitoolMaxRange());
            if (!nextRange.isPresent()) return;
            ExtraNetwork.sendToServer(new MultitoolRangePacket(nextRange.getAsInt()));
        }
    }
}
