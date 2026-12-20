package com.nstut.buildinggadgetsextra.workshop;

import com.direwolf20.buildinggadgets2.common.blockentities.RenderBlockBE;
import com.direwolf20.buildinggadgets2.common.events.ServerBuildList;
import com.direwolf20.buildinggadgets2.common.events.ServerTickHandler;
import com.nstut.buildinggadgetsextra.workshop.Blueprint.Change;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;

import java.util.*;
import java.util.function.Consumer;

/** Track only the exact queue instance submitted by the workshop. Native jobs pass through. */
public final class WorkshopQueue {
    private static final Map<ServerBuildList,WorkshopQueue> ACTIVE=new WeakHashMap<>();
    private final Map<BlockPos,Change> expected=new HashMap<>();
    private final List<Change> completed=new ArrayList<>();
    private final Consumer<List<Change>> record;
    private Change current;

    private WorkshopQueue(List<Change> changes,Consumer<List<Change>> record) {
        for (Change c:changes) expected.put(c.pos(),c);
        this.record=record;
    }

    static void track(UUID id,List<Change> changes,Consumer<List<Change>> record) {
        ServerBuildList job=ServerTickHandler.buildMap.get(id);
        if (job==null || job.statePosList.isEmpty()) throw new IllegalArgumentException("BG2 rejected every position");
        ACTIVE.put(job,new WorkshopQueue(changes,record));
    }

    public static boolean begin(ServerBuildList job,Player player) {
        WorkshopQueue queue=ACTIVE.get(job);
        if (queue==null || job.statePosList.isEmpty()) return true;
        var entry=job.statePosList.get(0);
        BlockPos pos=entry.pos.offset(job.lookingAt);
        Change c=queue.expected.get(pos);
        if (c==null || player.level()!=job.level || !player.mayBuild() || player.isSpectator()
                || !job.level.hasChunkAt(pos) || !job.level.getWorldBorder().isWithinBounds(pos)
                || !job.level.mayInteract(player,pos) || job.level.getBlockState(pos)!=c.before()) {
            job.statePosList.remove(0);
            queue.current=null;
            end(job);
            return false;
        }
        queue.current=c;
        return true;
    }

    public static void end(ServerBuildList job) {
        WorkshopQueue queue=ACTIVE.get(job);
        if(queue==null) return;
        Change c=queue.current;
        queue.current=null;
        if (c!=null && job.level.getBlockEntity(c.pos()) instanceof RenderBlockBE render && render.targetBlock!=null) {
            queue.completed.add(new Change(c.pos(),c.before(),render.targetBlock));
            queue.expected.remove(c.pos());
        }
        if (job.statePosList.isEmpty()) {
            ACTIVE.remove(job);
            if (!queue.completed.isEmpty()) queue.record.accept(List.copyOf(queue.completed));
        }
    }
}
