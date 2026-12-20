package com.nstut.buildinggadgetsextra.client.ui;

import com.nstut.buildinggadgetsextra.common.PreviewNumbers;
import com.nstut.openui.api.*;
import com.nstut.openui.controls.ScrollView;
import com.nstut.openui.layout.Alignment;
import com.nstut.openui.layout.Justification;
import java.util.function.Supplier;
import static com.nstut.buildinggadgetsextra.client.ui.WorkshopView.*;

/** Pinned metrics. Expand upwards so hovering never moves the readout away from the pointer. */
public final class PreviewBar {
    private static final int MUTED=0xFFB3C5D6, AMBER=0xFFFFCB72, RED=0xFFFF8888;
    private VStack root;
    private String last="";
    private Object revision;

    UIComponent mount() {
        last="";
        root=new VStack().gap(2);
        root.setVisible(false);
        return root;
    }

    private boolean changed(String key,Object data) {
        if (root==null || (last.equals(key) && revision==data)) return false;
        last=key;
        revision=data;
        root.clearChildren();
        root.setVisible(true);
        return true;
    }

    private static HStack line() {
        return new HStack().gap(3).align(Alignment.CENTER).justify(Justification.CENTER);
    }

    private static Panel surface(UIComponent content) {
        return new Panel(0xFF182737,0xFF30485C).padding(3).radius(4).child(content);
    }

    public void hint(String art,String message,String help) {
        if (!changed(message+help,null)) return;
        Panel hint=surface(line().child(icon(art,12)).child(label(message).color(AMBER).flex()));
        hint.tooltip(help);
        root.child(hint.height(21));
    }

    public void show(long count,long cost,long available,boolean creative,Object data,Supplier<VStack> breakdown) {
        if (!changed(count+"/"+cost+"/"+available+"/"+creative,data)) return;
        boolean shortfall=!creative && cost>available;
        String amount=PreviewNumbers.compact(count);
        String readout=creative?"Creative":PreviewNumbers.energy(available,cost);
        HStack blocks=line().child(icon("cube",13)).child(label(amount));
        // Keep the cube as the unit when a long pair needs the extra space.
        if (!shortfall || amount.length()+readout.length()<=20)
            blocks.child(label(count==1?"block":"blocks").color(MUTED));
        HStack energy=line().child(icon(creative?"star":"energy",13));
        TextWidget value=label(readout).color(creative?0xFF86F5D6:shortfall?RED:0xFFF1F6FF);
        energy.child(shortfall?value.flex():value);
        if (shortfall && PreviewNumbers.compact(available).equals(PreviewNumbers.compact(cost)))
            energy.tooltip(available+" FE / "+cost+" FE");
        VStack details=breakdown.get();
        if (creative) details.child(label("No energy required").color(MUTED));
        if (details.childCount()>0) {
            Panel popup=surface(new ScrollView(details));
            popup.height(Math.min(76,details.childCount()*16));
            popup.setVisible(false);
            root.child(popup);
        }
        Panel bar=surface(Ui.row(shortfall?blocks:blocks.flex(),label("|").color(0xFF547087),energy.flex())
                .gap(4).align(Alignment.CENTER));
        root.child(bar.height(21));
    }

    public void tick() {
        if (root!=null && root.childCount()==2) {
            UIComponent details=root.child(0);
            details.setVisible(root.isHovered());
        }
    }
}
