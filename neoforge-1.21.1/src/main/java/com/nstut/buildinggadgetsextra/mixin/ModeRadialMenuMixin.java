package com.nstut.buildinggadgetsextra.mixin;

import com.direwolf20.buildinggadgets2.client.screen.ModeRadialMenu;
import com.direwolf20.buildinggadgets2.common.items.BaseGadget;
import com.direwolf20.buildinggadgets2.common.items.GadgetCopyPaste;
import com.direwolf20.buildinggadgets2.common.items.GadgetCutPaste;
import com.direwolf20.buildinggadgets2.util.GadgetNBT;
import com.nstut.buildinggadgetsextra.client.ClientStructureFiles;
import com.nstut.buildinggadgetsextra.client.MirrorIconButton;
import com.nstut.buildinggadgetsextra.common.ExtraConstants;
import com.nstut.buildinggadgetsextra.common.RadialButtonPolicy;
import com.nstut.buildinggadgetsextra.common.RadialIconLayout;
import com.nstut.buildinggadgetsextra.network.MirrorPayload;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;
import com.nstut.buildinggadgetsextra.setup.ExtraConfig;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ModeRadialMenu.class)
public abstract class ModeRadialMenuMixin extends Screen {
    @ModifyConstant(method = "init", constant = @Constant(doubleValue = 15.0D), remap = false)
    private double bge$sliderLimit(double original) {
        return ExtraConfig.NATIVE_RANGE.get();
    }

    protected ModeRadialMenuMixin(Component title) {
        super(title);
    }

    @Inject(method = "init", at = @At("TAIL"))
    private void buildingGadgetsExtra$addMirrorButtons(CallbackInfo ci) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player == null) {
            return;
        }

        ItemStack gadget = BaseGadget.getGadget(minecraft.player);
        if (!(gadget.getItem() instanceof GadgetCopyPaste)
                && !(gadget.getItem() instanceof GadgetCutPaste)) {
            return;
        }

        AbstractWidget rotateButton = this.children().stream()
                .filter(AbstractWidget.class::isInstance)
                .map(AbstractWidget.class::cast)
                .filter(widget -> widget.getMessage().equals(
                        Component.translatable("buildinggadgets2.radialmenu.rotate")))
                .findFirst()
                .orElse(null);
        if (rotateButton == null) {
            return;
        }

        int x = rotateButton.getX() - 34;
        int y = rotateButton.getY();
        String mode = GadgetNBT.getMode(gadget).getId().getPath();
        int fileY = y;
        if (RadialButtonPolicy.showMirrorButtons(mode)) {
            this.addRenderableWidget(new MirrorIconButton(
                    x, y, "mirror_horizontal",
                    Component.translatable(ExtraConstants.MIRROR_HORIZONTAL),
                    () -> PacketDistributor.sendToServer(new MirrorPayload(false))));
            this.addRenderableWidget(new MirrorIconButton(
                    x, y + RadialIconLayout.BUTTON_SPACING, "mirror_vertical",
                    Component.translatable(ExtraConstants.MIRROR_VERTICAL),
                    () -> PacketDistributor.sendToServer(new MirrorPayload(true))));
            fileY += RadialIconLayout.BUTTON_SPACING * 2;
        }

        RadialButtonPolicy.FileAction fileAction = RadialButtonPolicy.fileAction(
                gadget.getItem() instanceof GadgetCutPaste, mode);
        if (fileAction != RadialButtonPolicy.FileAction.NONE) {
            boolean load = fileAction == RadialButtonPolicy.FileAction.LOAD;
            this.addRenderableWidget(new MirrorIconButton(
                    x, fileY, load ? "load" : "save",
                    Component.translatable(load
                            ? ExtraConstants.LOAD_STRUCTURE : ExtraConstants.SAVE_STRUCTURE),
                    load ? ClientStructureFiles::chooseLoad : ClientStructureFiles::chooseSave));
        }
    }
}
