package com.nstut.buildinggadgetsextra.mixin;

import com.direwolf20.buildinggadgets2.client.screen.CopyGUI;
import com.direwolf20.buildinggadgets2.client.screen.PasteGUI;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Inspect the actual screen owner, even when a different gadget is in the other hand. */
@Mixin(value={CopyGUI.class, PasteGUI.class}, remap=false)
public interface SelectionScreenAccessor {
    @Accessor("copyPasteTool") ItemStack buildingGadgetsExtra$selectionTool();
}
