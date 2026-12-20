package com.nstut.buildinggadgetsextra.client;

import com.direwolf20.buildinggadgets2.common.worlddata.BG2DataClient;
import com.direwolf20.buildinggadgets2.setup.Registration;
import com.direwolf20.buildinggadgets2.util.GadgetNBT;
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
                && owner.equals(GadgetNBT.getUUID(held.copy()));
    }

    void edit(ItemStack tool,String draft) {
        if (!request.isEmpty()) { request=""; ticks=0; }
        var mc=Minecraft.getInstance();
        if (mc.player==null || !Workshop.planned(tool,draft)) {
            planning=false;
            lastDraft=null;
            lastTool=null;
            update(List.of());
            return;
        }
        planning=true;
        var hit=com.direwolf20.buildinggadgets2.util.VectorHelper.getLookingAt(mc.player,tool);
        String key=MultitoolState.getActiveMode(tool)+" "+Workshop.configured(tool)+" "+draft;
        if (lastTool==tool && key.equals(lastDraft) && hit.getBlockPos().equals(lastTarget)
                && lastFace==hit.getDirection() && ++ticks<(cells.size()>4096?20:4)) return;
        lastTool=tool;
        lastTarget=hit.getBlockPos();
        lastFace=hit.getDirection();
        lastDraft=key;
        ticks=0;
        List<StatePos> template=null;
        var player=Minecraft.getInstance().player;
        if (MultitoolState.getActiveMode(tool)==MultitoolMode.COPY_PASTE) {
            if (!GadgetNBT.hasCopyUUID(tool) || !BG2DataClient.isClientUpToDate(tool)) { update(List.of()); return; }
            template=BG2DataClient.getLookupFromUUID(GadgetNBT.getUUID(tool));
        }
        try { update(Workshop.sketch(player,tool,draft,template)); }
        catch (IllegalArgumentException | ArithmeticException incomplete) { update(List.of()); }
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

    String estimate(ItemStack tool) {
        if (!planning) return "";
        long count=blocks.size()+markers.stream().filter(c->c.state()==PlanPreview.REMOVE).count();
        long energy=Minecraft.getInstance().player.isCreative()?0:count*com.direwolf20.buildinggadgets2.util.BuildingUtils.getEnergyCost(tool);
        return count+" blocks / "+energy+" FE";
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
