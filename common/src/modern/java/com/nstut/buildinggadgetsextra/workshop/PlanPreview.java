package com.nstut.buildinggadgetsextra.workshop;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/** Server-to-owner visual data only. Confirmation always reconstructs the server plan. */
public record PlanPreview(UUID gadget, String request, List<Cell> cells) {
    public static final int REMOVE=-1, FINISH=-2, FILTERED=-3, CONFLICT=-4, SHORT=-5, UNASSIGNED=-6;
    public record Cell(BlockPos pos,int state) {
        public Cell(BlockPos pos,BlockState state) { this(pos,Block.getId(state)); }
    }
    // 12 bytes per cell, plus 32 filtered, 32 conflicts and 32 shortfalls. Below 1 MiB.
    private static final int LIMIT=65536+96;
    public PlanPreview {
        if (cells.size()>LIMIT || !request.matches("(?:[0-9a-f]{32})?"))
            throw new IllegalArgumentException("Invalid preview");
        cells=List.copyOf(cells);
    }
    public void write(FriendlyByteBuf buf) {
        buf.writeUUID(gadget);
        buf.writeUtf(request,32);
        buf.writeVarInt(cells.size());
        for (Cell cell:cells) {
            buf.writeBlockPos(cell.pos);
            buf.writeInt(cell.state);
        }
    }
    public static PlanPreview read(FriendlyByteBuf buf) {
        UUID gadget=buf.readUUID();
        String request=buf.readUtf(32);
        int size=buf.readVarInt();
        if (size<0 || size>LIMIT || buf.readableBytes()<12*size)
            throw new IllegalArgumentException("Invalid preview size");
        List<Cell> cells=new ArrayList<>(size);
        for (int i=0;i<size;i++) cells.add(new Cell(buf.readBlockPos(),buf.readInt()));
        return new PlanPreview(gadget,request,cells);
    }
}
