package com.nstut.buildinggadgetsextra.workshop;

import com.direwolf20.buildinggadgets2.common.worlddata.BG2Data;
import com.direwolf20.buildinggadgets2.util.GadgetNBT;
import com.direwolf20.buildinggadgets2.util.GadgetUtils;
import com.direwolf20.buildinggadgets2.util.datatypes.StatePos;
import com.nstut.buildinggadgetsextra.common.MultitoolMode;
import com.nstut.buildinggadgetsextra.common.planner.*;
import com.nstut.buildinggadgetsextra.common.transform.MirrorPlane;
import com.nstut.buildinggadgetsextra.item.MultitoolState;
import com.nstut.buildinggadgetsextra.setup.ExtraConfig;
import com.nstut.buildinggadgetsextra.transform.MirrorTransforms;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;

import java.util.*;

final class Blueprint {
    record Change(BlockPos pos, BlockState before, BlockState after) {
        Change reverse() { return new Change(pos,after,before); }
    }
    private final ServerPlayer player;
    private final ServerLevel world;
    private final ItemStack tool;
    private final MultitoolMode mode;
    private final WorkshopOptions options;
    private final int limit;
    final List<BlockPos> filtered=new ArrayList<>();
    final List<BlockPos> conflicts=new ArrayList<>();

    Blueprint(ServerPlayer player, ItemStack tool, WorkshopOptions options) {
        this.player=player;
        world=(ServerLevel)player.level();
        this.tool=tool;
        mode=MultitoolState.getActiveMode(tool);
        this.options=options;
        limit=ExtraConfig.PLAN_LIMIT.get();
    }

    static BlockPos block(PlanPos p) { return new BlockPos(p.x(),p.y(),p.z()); }
    static PlanPos point(BlockPos p) { return new PlanPos(p.getX(),p.getY(),p.getZ()); }

    private List<StatePos> template() {
        if (!GadgetNBT.hasCopyUUID(tool)) throw new IllegalArgumentException("Copy a template first");
        var data=BG2Data.get(world.getServer().overworld());
        var raw=data.getCopyPasteList(GadgetNBT.getUUID(tool),false);
        return checkedTemplate(raw,options,limit);
    }

    static List<StatePos> checkedTemplate(List<StatePos> raw,WorkshopOptions options,int budget) {
        if (raw==null || raw.isEmpty()) throw new IllegalArgumentException("Copy or load a template first");
        int max=Math.min(budget,ExtraConfig.maxCopyVolume());
        if (raw.size()>max) throw new IllegalArgumentException("Template exceeds "+max+" positions");
        return crop(raw,options);
    }

    private static List<StatePos> crop(List<StatePos> raw,WorkshopOptions options) {
        BlockPos min=BlockPos.ZERO,max=BlockPos.ZERO;
        boolean first=true,trim=options.number("trim",0,0,1)==1;
        for(StatePos entry:raw) {
            if (trim && entry.state.isAir()) continue;
            BlockPos p=entry.pos;
            min=first?p:new BlockPos(Math.min(min.getX(),p.getX()),Math.min(min.getY(),p.getY()),Math.min(min.getZ(),p.getZ()));
            max=first?p:new BlockPos(Math.max(max.getX(),p.getX()),Math.max(max.getY(),p.getY()),Math.max(max.getZ(),p.getZ()));
            first=false;
        }
        String[] faces=options.get("crop","0,0,0;0,0,0").split(";",-1);
        if (faces.length!=2) throw new IllegalArgumentException("Expected crop=lowX,lowY,lowZ;highX,highY,highZ");
        min=min.offset(block(WorkshopOptions.vector(faces[0],0,1024)));
        max=max.subtract(block(WorkshopOptions.vector(faces[1],0,1024)));
        String pivot=options.get("origin",trim?"min":"0,0,0");
        BlockPos origin=pivot.equals("min")?min:block(WorkshopOptions.vector(pivot,-1024,1024));
        List<StatePos> result=new ArrayList<>();
        for(StatePos e:raw) {
            BlockPos p=e.pos;
            if (e.state.isAir() || p.getX()<min.getX() || p.getY()<min.getY() || p.getZ()<min.getZ()
                    || p.getX()>max.getX() || p.getY()>max.getY() || p.getZ()>max.getZ()) continue;
            result.add(new StatePos(e.state,p.subtract(origin)));
        }
        return result;
    }

    // BG2 supplies the native offsets. Apply the shared modifier pass once, after collection.
    private static List<StatePos> geometry(net.minecraft.world.entity.player.Player player,ItemStack tool,
            WorkshopOptions options,BlockPos origin,int limit,boolean finish) {
        var selected=GadgetNBT.getGadgetBlockState(tool);
        if (finish || !options.get("shape","").isEmpty())
            return options.geometry(limit).stream().map(p->new StatePos(selected,block(p))).toList();
        var face=GadgetNBT.getAnchorSide(tool);
        if(face==null || GadgetNBT.getAnchorPos(tool).equals(GadgetNBT.nullPos))
            face=com.direwolf20.buildinggadgets2.util.VectorHelper.getLookingAt(player,tool).getDirection();
        if(MultitoolState.getActiveMode(tool)==MultitoolMode.DESTRUCTION)
            return GadgetUtils.getDestructionArea(player.level(),origin,face,player,tool).stream()
                    .map(e->new StatePos(e.state,e.pos.subtract(origin))).toList();
        var state=selected.isAir() && !options.get("palette","").isEmpty()?Blocks.STONE.defaultBlockState():selected;
        var anchored=GadgetNBT.getAnchorList(tool);
        if(!anchored.isEmpty()) return anchored.stream().map(p->new StatePos(state,p)).toList();
        return GadgetNBT.getMode(tool).collectWorld(face,player,origin,state);
    }

    private List<StatePos> source(boolean finish,BlockPos origin) {
        List<StatePos> raw=new ArrayList<>();
        if (mode==MultitoolMode.COPY_PASTE && !finish) raw=template();
        else raw=geometry(player,tool,options,origin,limit,finish);
        return repeat(raw,options);
    }

    private static List<StatePos> repeat(List<StatePos> raw,WorkshopOptions options) {
        int repeat=options.number("repeat",1,1,32);
        if ((long)raw.size()*repeat>65536) throw new IllegalArgumentException("Repeat budget exceeded");
        BlockPos step=block(WorkshopOptions.vector(options.get("step","1,0,0"),-128,128));
        Rotation turn=Rotation.values()[options.number("turn",0,0,3)];
        List<StatePos> result=new ArrayList<>();
        for(int i=0;i<repeat;i++) for(StatePos e:raw)
            result.add(new StatePos(e.state.rotate(turn),e.pos.rotate(turn).offset(step.multiply(i))));
        return result;
    }

    private static boolean reachable(net.minecraft.world.entity.player.Player player,BlockPos p) {
        var world=player.level();
        double reach=ExtraConfig.multitoolReach(com.direwolf20.buildinggadgets2.setup.Config.RAYTRACE_RANGE.get());
        return player.getEyePosition().distanceToSqr(net.minecraft.world.phys.Vec3.atCenterOf(p))<=reach*reach
                && !world.isOutsideBuildHeight(p) && world.getWorldBorder().isWithinBounds(p) && world.hasChunkAt(p);
    }

    boolean available(BlockPos p) {
        return reachable(player,p) && world.mayInteract(player,p);
    }

    private static boolean usable(net.minecraft.world.level.Level world,BlockPos p,BlockState before,
                                  BlockState after,MultitoolMode mode,boolean replace) {
        if (before==after || before.hasBlockEntity() || !before.getFluidState().isEmpty()
                || !GadgetUtils.isValidBlockState(before,world,p)) return false;
        if (mode==MultitoolMode.DESTRUCTION) return after.isAir();
        return (mode==MultitoolMode.EXCHANGING?!before.isAir():replace || before.isAir())
                && !after.isAir() && !after.hasBlockEntity() && GadgetUtils.isValidBlockState(after,world,p)
                && after.getBlock().asItem()!=net.minecraft.world.item.Items.AIR
                && after.canSurvive(world,p) && after.getFluidState().isEmpty();
    }

    static BlockState transform(BlockState state,PlannedPosition entry) {
        for(StateTransform t:entry.stateTransforms()) state=switch(t) {
            case MIRROR_X -> MirrorTransforms.mirrorState(state,MirrorPlane.X);
            case MIRROR_Y -> MirrorTransforms.mirrorState(state,MirrorPlane.Y);
            case MIRROR_Z -> MirrorTransforms.mirrorState(state,MirrorPlane.Z);
            case ROTATE_90 -> state.rotate(Rotation.CLOCKWISE_90);
            case ROTATE_180 -> state.rotate(Rotation.CLOCKWISE_180);
            case ROTATE_270 -> state.rotate(Rotation.COUNTERCLOCKWISE_90);
        };
        return state;
    }

    private static List<PlannedPosition> expand(net.minecraft.world.entity.player.Player player,
            ItemStack tool,List<StatePos> cells,int limit) {
        List<PlanPos> offsets=cells.stream().map(e->point(e.pos)).toList();
        return OperationPlanner.compose(offsets,PlanPos.ZERO,
                player.getDirection().getAxis()==Direction.Axis.X?MirrorAxis.Z:MirrorAxis.X,
                MultitoolState.isLiveMirrorHorizontal(tool),MultitoolState.isLiveMirrorVertical(tool),
                MultitoolState.getLiveModifiers(tool),limit);
    }

    static List<PlanPreview.Cell> sketch(net.minecraft.world.entity.player.Player player,ItemStack tool,
                                        WorkshopOptions options,BlockPos anchor,List<StatePos> template) {
        int budget=Math.min(65536,ExtraConfig.PLAN_LIMIT.get());
        if (budget==0) return List.of();
        if (!reachable(player,anchor)) throw new IllegalArgumentException("Origin unavailable or outside reach");
        var mode=MultitoolState.getActiveMode(tool);
        var selected=GadgetNBT.getGadgetBlockState(tool);
        List<StatePos> raw;
        if (mode==MultitoolMode.COPY_PASTE) {
            raw=checkedTemplate(template,options,budget);
        } else raw=geometry(player,tool,options,anchor,budget,false);
        var cells=repeat(raw,options);
        var expanded=expand(player,tool,cells,budget);
        var materials=new Materials(options,player,tool);
        boolean replace=mode==MultitoolMode.COPY_PASTE && GadgetNBT.getPasteReplace(tool);
        Map<BlockPos,PlanPreview.Cell> visible=new LinkedHashMap<>();
        for (var entry:expanded) {
            var p=anchor.offset(block(entry.position()));
            if (!reachable(player,p)) continue;
            var input=cells.get(entry.sourceIndex()).state;
            var before=player.level().getBlockState(p);
            if (!materials.accepts(input,before)) continue;
            if (mode==MultitoolMode.DESTRUCTION) {
                if (usable(player.level(),p,before,Blocks.AIR.defaultBlockState(),mode,replace)) visible.put(p,new PlanPreview.Cell(p,PlanPreview.REMOVE));
            } else if (input.isAir() && options.get("palette","").isEmpty()) {
                visible.put(p,new PlanPreview.Cell(p,PlanPreview.UNASSIGNED));
            } else {
                var after=transform(materials.resolve(input,p),entry);
                if (usable(player.level(),p,before,after,mode,replace)) visible.put(p,new PlanPreview.Cell(p,after));
            }
        }
        if (options.number("connected",0,0,1)==1) retainConnected(anchor,visible,null);
        return List.copyOf(visible.values());
    }

    List<Change> plan(BlockPos anchor, boolean finish) {
        Materials materials=new Materials(options,player,tool);
        List<StatePos> cells=source(finish,anchor);
        var expanded=expand(player,tool,cells,limit);
        boolean replace=mode==MultitoolMode.COPY_PASTE && GadgetNBT.getPasteReplace(tool);
        Map<BlockPos,Change> chosen=new LinkedHashMap<>();
        for(PlannedPosition e:expanded) {
            BlockPos p=anchor.offset(block(e.position()));
            if (!available(p)) { conflicts.add(p); continue; }
            BlockState before=world.getBlockState(p),input=cells.get(e.sourceIndex()).state;
            if (!materials.accepts(input,before)) { filtered.add(p); continue; }
            BlockState after=finish?before:mode==MultitoolMode.DESTRUCTION?Blocks.AIR.defaultBlockState()
                    :transform(materials.resolve(input,p),e);
            if (!finish && mode!=MultitoolMode.DESTRUCTION && after.isAir()) { filtered.add(p); continue; }
            if (finish ? before.hasBlockEntity() || !before.getFluidState().isEmpty()
                    || !GadgetUtils.isValidBlockState(before,world,p) || !Finishing.allowed(player,before)
                    || !world.getBlockState(p.above()).isAir() : !usable(world,p,before,after,mode,replace)) {
                conflicts.add(p);
                continue;
            }
            chosen.put(p,new Change(p,before,after));
        }
        if (options.number("connected",0,0,1)==1) retainConnected(anchor,chosen,filtered);
        return List.copyOf(chosen.values());
    }

    private static void retainConnected(BlockPos anchor,Map<BlockPos,?> chosen,List<BlockPos> filtered) {
        Set<BlockPos> seen=new HashSet<>();
        Queue<BlockPos> queue=new ArrayDeque<>();
        if (chosen.containsKey(anchor)) { seen.add(anchor); queue.add(anchor); }
        while(!queue.isEmpty()) {
            BlockPos p=queue.remove();
            for(Direction d:Direction.values()) {
                BlockPos adjacent=p.relative(d);
                if (chosen.containsKey(adjacent) && seen.add(adjacent)) queue.add(adjacent);
            }
        }
        if (filtered!=null) for (BlockPos p:chosen.keySet()) if (!seen.contains(p)) filtered.add(p);
        chosen.keySet().retainAll(seen);
    }
}
