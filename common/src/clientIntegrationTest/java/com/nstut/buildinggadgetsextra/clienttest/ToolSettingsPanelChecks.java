package com.nstut.buildinggadgetsextra.clienttest;

import com.nstut.buildinggadgetsextra.client.ui.ToolSettingsPanel;
import com.nstut.openui.api.*;
import java.util.Arrays;

/** Runs against the real OpenUI fields in each native client. */
public final class ToolSettingsPanelChecks {
    public static void run(com.nstut.openui.runtime.UiRuntime runtime) {
        final int[][] sent={null};final int[] sends={0};
        ToolSettingsPanel copy=new ToolSettingsPanel("copy",new int[]{10,64,20,12,66,22},-30000000,30000000,v->true,v->{sent[0]=v;sends[0]++;});
        final int[][] synced={new int[6]};
        copy.watch(()->synced[0]);
        runtime.setRoot(copy.content());
        require(copy.status().getText().getString().isEmpty(),"untouched coordinates claimed a save");
        press(copy.content(),"+");
        require(sent[0][0]==11 && sent[0][3]==12,"world nudge changed the opposite corner");
        press(copy.content(),"-");
        press(copy.content(),"Coordinates: World");
        require(copy.field(0).getValue().equals("0") && copy.field(3).getValue().equals("2"),"relative coordinate conversion");
        copy.field(0).setValue("1");require(copy.flush(),"relative coordinate commit");
        require(Arrays.equals(sent[0],new int[]{11,64,20,13,66,22}),"relative edit changed selection extent or wrong origin");
        require(copy.status().getText().getString().equals("Saving..."),"coordinates claimed success before sync");
        synced[0]=sent[0].clone();
        require(copy.flush() && copy.status().getText().getString().equals("Saved"),"missing coordinate acknowledgement");
        copy.field(1).setValue("3000");require(!copy.flush(),"copy Y packing overflow accepted");
        copy.field(1).setValue("-");require(!copy.flush(),"invalid copy draft accepted");int before=sends[0];
        ToolSettingsPanel restored=new ToolSettingsPanel("copy",new int[6],-30000000,30000000,v->true,v->{sent[0]=v;sends[0]++;});
        restored.restoreFrom(copy);runtime.setRoot(restored.content());require(restored.field(1).getValue().equals("-"),"resize lost invalid coordinate draft");
        require(sends[0]==before,"restoring draft sent a packet");
        ToolSettingsPanel empty=new ToolSettingsPanel("copy",new int[]{-999,-999,-999,-999,-999,-999},-30000000,30000000,v->true,v->{sent[0]=v;sends[0]++;}).emptySelection();
        runtime.setRoot(empty.content());before=sends[0];
        require(empty.field(0).getValue().isEmpty() && empty.flush(),"empty selection leaked internal coordinates or blocked Back");
        require(before==sends[0],"empty selection sent unsolicited coordinates");
        empty.field(0).setValue("1");require(!empty.flush(),"partially entered selection accepted");
        ToolSettingsPanel paste=new ToolSettingsPanel("paste",new int[3],-16,16,v->true,v->{sent[0]=v;sends[0]++;});
        runtime.setRoot(paste.content());
        for(int axis=0;axis<3;axis++) {
            UIComponent controls=paste.content().child(1).child(axis);
            paste.field(axis).setValue("15");
            press(controls,"+");
            int[] expected=new int[3];expected[axis]=16;
            require(Arrays.equals(sent[0],expected),"nudge ignored typed axis");
            before=sends[0];press(controls,"+");require(sends[0]==before,"upper bound sent a packet");
            paste.field(axis).setValue("-15");press(controls,"-");expected[axis]=-16;
            require(Arrays.equals(sent[0],expected),"negative nudge changed another axis");
            before=sends[0];press(controls,"-");require(sends[0]==before,"lower bound sent a packet");
            press(paste.content(),"Reset offset");
        }
        paste.field(0).setValue("17");require(!paste.flush(),"paste bounds bypassed");
        paste.field(0).setValue("-16");require(paste.flush(),"valid paste offset rejected");press(paste.content(),"Reset offset");
        require(Arrays.equals(sent[0],new int[3]),"paste reset");
        ToolSettingsPanel destruction=new ToolSettingsPanel("destruction",new int[]{1,2,3,4,5},0,32,v->v[0]+v[1]<=32&&v[2]+v[3]<=32,v->{sent[0]=v;sends[0]++;});
        runtime.setRoot(destruction.content());
        destruction.field(0).setValue("32");require(!destruction.flush(),"destruction span validation bypassed");
        press(destruction.content(),"Revert dimensions");require(Arrays.equals(sent[0],new int[]{1,2,3,4,5}),"destruction revert");
    }
    private static void require(boolean value,String detail) { if(!value) throw new IllegalStateException(detail); }
    private static void press(UIComponent root,String label) {
        if(root instanceof ButtonWidget && ((ButtonWidget)root).getLabel().getString().equals(label)) { root.keyPressed(257,0,0);return; }
        for(UIComponent child:root.children()) if(find(child,label)) { press(child,label);return; }
        throw new IllegalStateException("missing control "+label);
    }
    private static boolean find(UIComponent root,String label) {
        if(root instanceof ButtonWidget && ((ButtonWidget)root).getLabel().getString().equals(label)) return true;
        for(UIComponent child:root.children()) if(find(child,label)) return true;
        return false;
    }
}
