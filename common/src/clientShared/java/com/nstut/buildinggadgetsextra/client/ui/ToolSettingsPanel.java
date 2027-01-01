package com.nstut.buildinggadgetsextra.client.ui;

import com.nstut.openui.api.*;
import com.nstut.openui.controls.TextField;
import com.nstut.openui.state.*;
import java.util.Arrays;
import java.util.function.Consumer;
import java.util.function.Predicate;

/** Shared inline editors; native adapters supply values, bounds and server packets. */
public final class ToolSettingsPanel {
    private final String kind;
    private final int[] original, values;
    private final Signal<String>[] text;
    private final TextField[] fields;
    private final Consumer<int[]> save;
    private final Predicate<int[]> valid;
    private final int minimum,maximum;
    private boolean relative,relativeOnly,invalid,noSelection;
    private int[] clearValues;
    private final VStack content=new VStack().gap(4);
    private SaveFeedback feedback=new SaveFeedback();
    private final TextWidget status=new TextWidget("").color(0xFFB8BEC8);
    private final ButtonWidget coordinates=ModifierPanel.button("Coordinates: World",this::switchCoordinates);

    public ToolSettingsPanel(String kind,int[] initial,int minimum,int maximum,Predicate<int[]> valid,Consumer<int[]> save) {
        this.kind=kind;this.values=initial.clone();this.original=initial.clone();this.minimum=minimum;this.maximum=maximum;this.valid=valid;this.save=save;
        text=new Signal[initial.length];fields=new TextField[initial.length];
        for(int i=0;i<initial.length;i++) {
            final int index=i; text[i]=Signals.of(Integer.toString(initial[i]));
            fields[i]=new TextField(text[i]).maxLength(11).onCommit(value->flush());
            fields[i].radius(2);fields[i].height(24);fields[i].tooltip(label(index)+" / "+(kind.equals("copy")?"Enter a corner coordinate. Enter saves both corners.":
                    kind.equals("paste")?"Shift the paste by -16 to 16 blocks on this axis.":
                    i==4?"Number of layers to remove.":"Extend removal in this direction, in blocks."));
        }
        rebuild();
    }
    public ToolSettingsPanel emptySelection() {
        noSelection=true;updateText();status.setText("No selection");rebuild();return this;
    }
    public ToolSettingsPanel clearTo(int[] values) { clearValues=values.clone();return this; }
    public ToolSettingsPanel relativeOnly() { relativeOnly=true;relative=true;updateText();rebuild();return this; }
    private java.util.function.Supplier<int[]> actual;
    public ToolSettingsPanel watch(java.util.function.Supplier<int[]> read) { actual=read; return this; }
    private void submit(int[] next) {
        if(actual!=null) feedback.watch(()->Arrays.equals(next,actual.get()));
        save.accept(next);
    }
    void tick() {
        if(invalid) return;
        boolean dirty=false;
        for(int i=0;i<text.length;i++) dirty |= !text[i].get().equals(formatted(i));
        SaveFeedback.show(status,dirty?"Unsaved":"",feedback.message(),noSelection?"No selection":summary());
    }
    public TextWidget status() { return status; }
    public UIComponent content() { return content; }
    public TextField field(int index) { return fields[index]; }
    public String kind() { return kind; }
    public void restoreFrom(ToolSettingsPanel previous) {
        if(previous==null || !kind.equals(previous.kind)) return;
        System.arraycopy(previous.original,0,original,0,original.length);
        System.arraycopy(previous.values,0,values,0,values.length);
        relative=relativeOnly || previous.relative;noSelection=previous.noSelection;
        for(int i=0;i<text.length;i++) text[i].set(previous.text[i].get());
        feedback=previous.feedback; invalid=previous.invalid;status.setText(previous.status.getText().getString());status.color(invalid?0xFFFF8888:0xFFB8BEC8);rebuild();
    }
    private String label(int index) {
        if(kind.equals("destruction")) return new String[]{"Left","Right","Up","Down","Depth"}[index];
        return (kind.equals("copy")?(index<3?"Start ":"End "):"Offset ")+new String[]{"X","Y","Z"}[index%3];
    }
    private void rebuild() {
        content.clearChildren();
        content.child(new TextWidget(kind.equals("copy")?"Selection":kind.equals("paste")?"Paste offset":"Destruction dimensions"));
        if(kind.equals("copy")) {
            coordinates.enabled(!noSelection);
            coordinates.tooltip(noSelection?"Set both corners first.":relative?
                    "Offsets from the start corner. Switch to world coordinates.":
                    "Absolute block positions. Switch to offsets from the start corner.");
            for(int i=0;i<fields.length;i++) fields[i].tooltip(label(i)+(relative?
                    (i<3?" / Move both corners by this offset.":" / Distance from the edited start corner.") :
                    " / World block coordinate. Enter saves both corners."));
            coordinates.setLabel(relative?"Coordinates: Relative":"Coordinates: World");
            if(!relativeOnly) content.child(coordinates);
            for(int group=0;group<2;group++) {
                content.child(new TextWidget(group==0?"Start corner":"End corner"));
                content.child(coordinatesRow(group*3));
            }
        } else if(kind.equals("destruction")) {
            content.child(Ui.row(new Spacer().flex(),axis(2,"Up"),new Spacer().flex()).gap(4));
            content.child(Ui.row(axis(0,"Left"),axis(4,"Depth"),axis(1,"Right")).gap(4));
            content.child(Ui.row(new Spacer().flex(),axis(3,"Down"),new Spacer().flex()).gap(4));
        } else {
            content.child(coordinatesRow(0));
        }
        content.child(ModifierPanel.button(kind.equals("destruction")?"Revert dimensions":kind.equals("copy")?"Clear selection":"Reset offset",this::reset));
        tick();
    }
    private UIComponent coordinatesRow(int first) {
        HStack row=new HStack().gap(4);
        for(int axis=0;axis<3;axis++) {
            int index=first+axis;
            HStack step=Ui.row(nudge(index,-1),new TextWidget("XYZ".substring(axis,axis+1)).centered().flex(),
                    nudge(index,1)).align(com.nstut.openui.layout.Alignment.CENTER);
            row.child(Ui.column(step,fields[index]).gap(2).flex());
        }
        return row;
    }

    private UIComponent nudge(int index,int delta) {
        ButtonWidget step=ModifierPanel.button(delta<0?"-":"+",()->{
            int current;
            try { current=Integer.parseInt(text[index].get()); }
            catch(NumberFormatException e) { error(label(index)+": enter a number"); return; }
            long next=(long)current+delta;
            if(next<minimum || next>maximum) { error(label(index)+": out of range"); return; }
            fields[index].setValue(Long.toString(next));
            flush();
        });
        step.tooltip(noSelection?"Select both corners first.":(delta<0?"Decrease ":"Increase ")+label(index)+" by one block and save.");
        return step.enabled(!noSelection).height(18).width(15);
    }

    private UIComponent axis(int index,String label) {
        return Ui.column(new TextWidget(label).centered(),fields[index]).gap(3).flex();
    }
    public boolean flush() {
        if(noSelection) {
            boolean untouched=true;for(Signal<String> value:text) untouched &= value.get().isEmpty();
            if(untouched) return true;
        }
        int[] parsed=new int[values.length];
        for(int i=0;i<parsed.length;i++) {
            try { parsed[i]=Integer.parseInt(text[i].get()); }
            catch(NumberFormatException e) { return error(label(i)+": enter a number"); }
            if(parsed[i]<minimum || parsed[i]>maximum) return error(label(i)+": out of range");
        }
        if(kind.equals("copy") && relative) for(int i=0;i<parsed.length;i++) {
            // BG2 measures End from the newly entered Start, including in a single edit.
            long absolute=(long)parsed[i]+(i<3?values[i]:parsed[i-3]);
            if(absolute<minimum || absolute>maximum) return error("Coordinates out of range");
            parsed[i]=(int)absolute;
        }
        if(kind.equals("copy") && (parsed[1]<-2048 || parsed[1]>2047 || parsed[4]<-2048 || parsed[4]>2047))
            return error("Y coordinates: use -2048..2047");
        if(!valid.test(parsed)) return error("Dimensions exceed the allowed size");
        if(!Arrays.equals(values,parsed)) {
            boolean wasEmpty=noSelection;noSelection=false;
            System.arraycopy(parsed,0,values,0,values.length);submit(parsed.clone());
            if(relative) updateText();
            if(wasEmpty) rebuild();
        }
        invalid=false;updateText();tick();return true;
    }
    private boolean error(String message) { invalid=true;status.setText(message);status.color(0xFFFF8888);return false; }
    private void switchCoordinates() { if(flush()) { relative=!relative;updateText();rebuild(); } }
    private String formatted(int i) {
        return noSelection?"":Integer.toString(relative?values[i]-values[i%3]:values[i]);
    }
    private void updateText() {
        for(int i=0;i<text.length;i++) text[i].set(formatted(i));
    }
    private String summary() {
        return kind.equals("destruction")?"Size: "+(1+values[0]+values[1])+" x "+(1+values[2]+values[3])+" x "+values[4]:"";
    }
    private void reset() {
        int[] reset=kind.equals("destruction")?original.clone():clearValues!=null?clearValues.clone():new int[values.length];
        System.arraycopy(reset,0,values,0,values.length);relative=relativeOnly;noSelection=kind.equals("copy");updateText();invalid=false;submit(reset);rebuild();
    }
}
