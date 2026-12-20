package com.nstut.buildinggadgetsextra.mixin;

import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;
import com.nstut.buildinggadgetsextra.setup.ExtraConfig;
import org.spongepowered.asm.mixin.Mixin;
import com.direwolf20.buildinggadgets2.client.events.EventKeyInput;

@Mixin(value = EventKeyInput.class, remap = false)
public abstract class NativeRangeKeyMixin {
    @ModifyConstant(method = "handleEventInput", constant = @Constant(intValue = 15))
    private static int bge$keyLimit(int original) {
        return ExtraConfig.NATIVE_RANGE.get();
    }
}
