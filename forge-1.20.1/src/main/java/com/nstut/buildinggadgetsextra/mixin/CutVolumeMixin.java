package com.nstut.buildinggadgetsextra.mixin;

import com.direwolf20.buildinggadgets2.common.items.GadgetCutPaste;
import com.nstut.buildinggadgetsextra.setup.ExtraConfig;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;

/** Keep upstream cut semantics and validation, replacing only its fixed volume cap. */
@Mixin(value = GadgetCutPaste.class, remap = false)
public abstract class CutVolumeMixin {
    @ModifyConstant(method = "cutAndStore", constant = @Constant(intValue = 100000), require = 1)
    private int buildingGadgetsExtra$configuredCutVolume(int original,
            net.minecraft.world.entity.player.Player player, net.minecraft.world.item.ItemStack gadget) {
        int cost=((GadgetCutPaste)(Object)this).getEnergyCost();
        return com.nstut.buildinggadgetsextra.common.StructureLimits.affordableCutCeiling(
                ExtraConfig.maxCutVolume(),cost,player.isCreative());
    }
}
