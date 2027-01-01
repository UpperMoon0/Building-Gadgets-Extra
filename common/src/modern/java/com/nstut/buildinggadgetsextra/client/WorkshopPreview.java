package com.nstut.buildinggadgetsextra.client;

import com.direwolf20.buildinggadgets2.common.worlddata.BG2DataClient;
import com.direwolf20.buildinggadgets2.setup.Registration;
import com.direwolf20.buildinggadgets2.util.GadgetNBT;
import com.direwolf20.buildinggadgets2.util.BuildingUtils;
import com.nstut.buildinggadgetsextra.client.ui.PreviewBar;
import com.nstut.buildinggadgetsextra.client.ui.WorkshopView;
import com.nstut.openui.api.*;
import com.nstut.openui.controls.IconWidget;
import com.nstut.openui.layout.Alignment;
import com.direwolf20.buildinggadgets2.util.datatypes.StatePos;
import com.direwolf20.buildinggadgets2.util.modes.Paste;
import com.nstut.buildinggadgetsextra.common.MultitoolMode;
import com.nstut.buildinggadgetsextra.item.MultitoolState;
import com.nstut.buildinggadgetsextra.workshop.PlanPreview;
import com.nstut.buildinggadgetsextra.workshop.PlanPreview.Cell;
import com.nstut.buildinggadgetsextra.workshop.Workshop;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import java.util.*;

/** Adapt absolute plan cells to BG2's relative block model renderer on the client thread. */
public final class WorkshopPreview {
    // One render-only identity. Never write to the held tool or its real copy/cut data.
    private static final ItemStack MODEL=new ItemStack(Registration.CopyPaste_Gadget.get());
    private static final UUID MODEL_ID=GadgetNBT.setUUID(MODEL);
    private static final WorkshopPreview EMPTY=new WorkshopPreview();
    private static WorkshopPreview command;
    private static final WorkshopPreview LIVE=new WorkshopPreview();
    private long frameTick=Long.MIN_VALUE;
    private Object lastTool;
    private BlockPos lastTarget;
    private Object lastFace;
    private UUID owner,revision;
    private Object dimension;
    private Workshop.PasteState paste;
    private long expires;
    private String request="";
    private List<Cell> cells=List.of();
    private final ArrayList<StatePos> blocks=new ArrayList<>();
    final List<Cell> markers=new ArrayList<>();
    private BlockPos origin;
    private int ticks;
    private String lastDraft;
    private boolean planning;

    public static void receive(PlanPreview packet) {
        var mc=Minecraft.getInstance();
        if (mc.level==null || mc.player==null) return;
        WorkshopPreview target;
        if (packet.request().isEmpty()) {
            command=null;
            if (packet.cells().isEmpty()) return;
            target=command=new WorkshopPreview();
        } else {
            if (!(mc.screen instanceof WorkshopScreen screen) || !packet.request().equals(screen.request())) return;
            target=screen.preview;
        }
        target.owner=packet.gadget();
        target.paste=Workshop.PasteState.read(mc.player.getMainHandItem());
        target.request=packet.request();
        target.dimension=mc.level.dimension();
        target.expires=System.nanoTime()+20_000_000_000L;
        target.update(packet.cells());
    }

    static WorkshopPreview active(ItemStack held) {
        var mc=Minecraft.getInstance();
        if (mc.screen instanceof WorkshopScreen screen) {
            command=null;
            WorkshopPreview draft=screen.preview;
            // Do not flash the unrelated native range pattern while waiting for the server.
            if (!screen.request().equals(draft.request)) return EMPTY;
            if (draft.request.isEmpty()) return draft.planning?draft:null;
            return draft.valid(held)?draft:EMPTY;
        }
        if (command!=null && !command.valid(held)) command=null;
        if (command!=null) return command;
        if (mc.player==null || mc.level==null || mc.player.getMainHandItem()!=held) return null;
        if (LIVE.frameTick!=mc.level.getGameTime() || LIVE.lastTool!=held) {
            LIVE.frameTick=mc.level.getGameTime();
            LIVE.edit(held,"");
        }
        return LIVE.planning?LIVE:null;
    }

    private boolean valid(ItemStack held) {
        return System.nanoTime()<expires && Minecraft.getInstance().level.dimension()==dimension
                && owner.equals(GadgetNBT.getUUID(held.copy()))
                && Objects.equals(paste,Workshop.PasteState.read(held));
    }

    void edit(ItemStack tool,String draft) {
        if (!request.isEmpty()) { request=""; ticks=0; lastDraft=null; }
        var mc=Minecraft.getInstance();
        if (mc.player==null || !Workshop.planned(tool,draft)) {
            planning=false;
            lastDraft=null;
            lastTool=null;
            update(List.of());
            return;
        }
        planning=true;
        nativeDelay=0;
        var hit=com.direwolf20.buildinggadgets2.util.VectorHelper.getLookingAt(mc.player,tool);
        String key=MultitoolState.getActiveMode(tool)+" "+Workshop.configured(tool)+" "+draft;
        var currentPaste=Workshop.PasteState.read(tool);
        if (currentPaste!=null) key+=" "+currentPaste;
        if (lastTool==tool && key.equals(lastDraft) && hit.getBlockPos().equals(lastTarget)
                && lastFace==hit.getDirection() && ++ticks<(cells.size()>4096?20:4)) return;
        lastTool=tool;
        lastTarget=hit.getBlockPos();
        lastFace=hit.getDirection();
        lastDraft=key;
        ticks=0;
        issue="";
        List<StatePos> template=null;
        var player=Minecraft.getInstance().player;
        if (MultitoolState.getActiveMode(tool)==MultitoolMode.COPY_PASTE) {
            if (!GadgetNBT.hasCopyUUID(tool) || !BG2DataClient.isClientUpToDate(tool)) {
                issue=GadgetNBT.hasCopyUUID(tool)?"Loading template":"Copy or load a template";
                update(List.of());
                return;
            }
            template=BG2DataClient.getLookupFromUUID(GadgetNBT.getUUID(tool));
        }
        try { update(Workshop.sketch(player,tool,draft,template)); }
        catch (IllegalArgumentException | ArithmeticException incomplete) {
            issue=incomplete.getMessage()==null?"Check pattern settings":incomplete.getMessage();
            update(List.of());
        }
    }

    private void update(List<Cell> next) {
        if (cells.equals(next)) return;
        cells=next;
        revision=UUID.randomUUID();
        origin=null;
        blocks.clear();
        markers.clear();
        for (Cell cell:cells) {
            if (cell.state()<0) { markers.add(cell); continue; }
            if (origin==null) origin=cell.pos();
            blocks.add(new StatePos(Block.stateById(cell.state()),cell.pos().subtract(origin)));
        }
    }

    private String issue="";
    private int nativeDelay;
    private long count;
    private Map<Block,Integer> materials=Map.of();
    private Object counted;
    private UUID countedTemplate;

    private void count(List<StatePos> positions,long removed) {
        countedTemplate=null;
        Map<Block,Integer> next=new LinkedHashMap<>();
        count=removed;
        for (var entry:positions) {
            if (entry.state.isAir()) continue;
            count++;
            next.merge(entry.state.getBlock(),1,Integer::sum);
        }
        if (!next.equals(materials)) materials=next;
    }

    // Native modes use BG2's own collection routines. Never publish a second render model.
    private void nativeEstimate(ItemStack tool,MultitoolMode mode) {
        var player=Minecraft.getInstance().player;
        issue="";
        count=0;
        var hit=com.direwolf20.buildinggadgets2.util.VectorHelper.getLookingAt(player,tool);
        var origin=GadgetNBT.getAnchorPos(tool);
        var face=hit.getDirection();
        if (origin.equals(GadgetNBT.nullPos)) {
            if (hit.getType()!=net.minecraft.world.phys.HitResult.Type.BLOCK) { issue="Aim at a block"; return; }
            origin=hit.getBlockPos();
        } else if (GadgetNBT.getAnchorSide(tool)!=null) face=GadgetNBT.getAnchorSide(tool);
        if (mode==MultitoolMode.DESTRUCTION) {
            count(List.of(),com.direwolf20.buildinggadgets2.util.GadgetUtils.getDestructionArea(
                    player.level(),origin,face,player,tool).size());
        } else if (mode==MultitoolMode.COPY_PASTE || mode==MultitoolMode.CUT_PASTE) {
            if (!GadgetNBT.hasCopyUUID(tool)) { issue="No template loaded"; return; }
            var id=GadgetNBT.getUUID(tool);
            UUID version=GadgetNBT.getCopyUUID(tool);
            if (!version.equals(BG2DataClient.getCopyUUID(id))) { issue="Loading template"; return; }
            // BG2 changes the copy UUID on every new buffer. Large templates may contain a million cells.
            if (version.equals(countedTemplate)) {
                count=materials.values().stream().mapToLong(Integer::longValue).sum();
                return;
            }
            var template=BG2DataClient.getLookupFromUUID(id);
            if (template==null) { issue="Loading template"; return; }
            count(template,0);
            countedTemplate=version;
        } else {
            var state=GadgetNBT.getGadgetBlockState(tool);
            if (state.isAir()) { issue="Select a material"; return; }
            if (!player.level().getBlockState(origin).isAir())
                count(GadgetNBT.getMode(tool).collect(hit.getDirection(),player,origin,state),0);
        }
    }

    void describe(PreviewBar bar,ItemStack tool) {
        var mode=MultitoolState.getActiveMode(tool);
        if (planning) {
            if (counted!=cells) {
                counted=cells;
                count(blocks,markers.stream().filter(c->c.state()==PlanPreview.REMOVE).count());
            }
            if (count==0 && issue.isEmpty() && markers.stream().anyMatch(c->c.state()==PlanPreview.UNASSIGNED))
                issue="Select a material";
        } else {
            counted=null;
            if ((mode==MultitoolMode.COPY_PASTE || mode==MultitoolMode.CUT_PASTE)
                    && !GadgetNBT.getMode(tool).getId().getPath().equals("paste")) {
                var a=GadgetNBT.getCopyStartPos(tool);
                var b=GadgetNBT.getCopyEndPos(tool);
                if (a.equals(GadgetNBT.nullPos) || b.equals(GadgetNBT.nullPos))
                    bar.hint("crop","Select both corners","Set the start and end of the selection.");
                else bar.hint("crop",(Math.abs(a.getX()-b.getX())+1)+" x "+(Math.abs(a.getY()-b.getY())+1)
                        +" x "+(Math.abs(a.getZ()-b.getZ())+1),"Selection size in blocks, including empty spaces.");
                return;
            }
            if (nativeDelay--<=0) {
                nativeDelay=4;
                nativeEstimate(tool,mode);
            }
        }
        if (count==0) {
            String reason=issue.isEmpty()?"No matching blocks":issue;
            bar.hint(reason.equals("Select a material")?"palette":"target",reason,
                    issue.isEmpty()?"Check the available space and Settings > Filters > Match.":reason);
            return;
        }
        boolean creative=Minecraft.getInstance().player.isCreative();
        long cost=creative?0:count*BuildingUtils.getEnergyCost(tool);
        bar.show(count,cost,creative?0:BuildingUtils.getEnergyStored(tool),creative,materials,()->{
            VStack rows=new VStack().gap(2);
            rows.child(WorkshopView.heading(switch(mode) {
                case DESTRUCTION -> "Blocks to remove";
                case CUT_PASTE -> "Moving";
                case EXCHANGING -> "Replacement blocks";
                default -> "Blocks to place";
            }));
            materials.forEach((block,n)->{
                ItemStack item=new ItemStack(block.asItem());
                rows.child(Ui.row(item.isEmpty()?WorkshopView.icon("cube",14):IconWidget.of(item),
                        new TextWidget(block.getName().getString()).marquee().flex(),new TextWidget(n.toString()))
                        .gap(4).align(Alignment.CENTER));
            });
            return rows;
        });
        bar.tick();
    }

    int color(Cell cell) {
        return switch (cell.state()) {
            case PlanPreview.FILTERED -> 0x838B96;
            case PlanPreview.CONFLICT -> 0xFF9A27;
            case PlanPreview.UNASSIGNED,PlanPreview.FINISH -> 0x50EBCF;
            default -> 0xFF3030;
        };
    }

    ItemStack model() {
        if (blocks.isEmpty()) return ItemStack.EMPTY;
        if (!revision.equals(BG2DataClient.getCopyUUID(MODEL_ID))) {
            GadgetNBT.setMode(MODEL,new Paste());
            GadgetNBT.setAnchorPos(MODEL,origin.below());
            GadgetNBT.setRelativePaste(MODEL,BlockPos.ZERO);
            GadgetNBT.setCopyUUID(MODEL,revision);
            // Publishing an already-local list must not acknowledge a pending real template request.
            boolean awaiting=BG2DataClient.awaitingUpdate;
            int timer=BG2DataClient.updateTimer;
            BG2DataClient.updateLookupFromNBT(MODEL_ID,revision,new ArrayList<>(blocks));
            BG2DataClient.awaitingUpdate=awaiting;
            BG2DataClient.updateTimer=timer;
        }
        return MODEL;
    }
}
