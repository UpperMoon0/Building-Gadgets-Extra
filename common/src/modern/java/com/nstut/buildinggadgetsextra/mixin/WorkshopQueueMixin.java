package com.nstut.buildinggadgetsextra.mixin;

import com.direwolf20.buildinggadgets2.common.events.ServerBuildList;
import com.direwolf20.buildinggadgets2.common.events.ServerTickHandler;
import com.nstut.buildinggadgetsextra.workshop.WorkshopQueue;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** BG2 dequeues one position per invocation. Only workshop-owned queue objects are guarded. */
@Mixin(value = ServerTickHandler.class, remap = false)
public abstract class WorkshopQueueMixin {
    @Inject(method={"build","exchange","remove"},at=@At("HEAD"),cancellable=true,require=3)
    private static void bge$validate(ServerBuildList job, Player player, CallbackInfo ci) {
        if (!WorkshopQueue.begin(job,player)) ci.cancel();
    }

    @Inject(method={"build","exchange","remove"},at=@At("RETURN"),require=3)
    private static void bge$record(ServerBuildList job, Player player, CallbackInfo ci) {
        WorkshopQueue.end(job);
    }
}
