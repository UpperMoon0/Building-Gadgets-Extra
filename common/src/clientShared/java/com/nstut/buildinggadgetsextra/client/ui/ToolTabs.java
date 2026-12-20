package com.nstut.buildinggadgetsextra.client.ui;

import com.nstut.openui.api.*;
import com.nstut.openui.layout.Alignment;
import com.nstut.openui.layout.Justification;
import java.util.ArrayList;
import java.util.List;

/** A single clipped tab row. Reveal focus without moving the vertical settings viewport. */
public final class ToolTabs extends HStack {
    private final List<ButtonWidget> tabs=new ArrayList<>();
    private final Panel track=new Panel().radius(1).colors(0xFF324659,0xFF324659);
    private final Panel thumb=new Panel().radius(1).colors(0xFF68DDCC,0xFF68DDCC);
    private UIComponent reveal;
    private int offset,overflow,travel;
    private double grab=-1;

    ToolTabs() {
        height(26);
        on(com.nstut.openui.input.EventType.MOUSE_DOWN,event->{
            if (event.target()==track || event.target()==thumb || event.target()==this) event.capturePointer();
        });
        track.tooltip("Scroll or drag to see more tabs");
        thumb.tooltip("Drag to see more tabs");
    }
    void tab(String art,String title,String help,boolean active,Runnable click) {
        ButtonWidget b=WorkshopView.button(title,help,20,click);
        b.content(Ui.row(WorkshopView.icon(art,10),WorkshopView.label(title)).gap(2)
                .align(Alignment.CENTER).justify(Justification.CENTER));
        b.setColors(0xFF182636,0xFF126257);
        b.setActive(active);
        if (active) reveal=b;
        tabs.add(b);
        child(b);
    }

    ToolTabs finish() {
        child(track); child(thumb);
        return this;
    }

    @Override protected boolean clipsChildrenToBounds() { return true; }
    @Override protected boolean isFocusNavigationViewport() { return overflow>0; }
    @Override protected void revealFocusedDescendant(UIComponent node) {
        if (tabs.contains(node)) { reveal=node; invalidateLayout(); }
    }

    @Override public void layout(int x,int y,int w,int h) {
        setBounds(x,y,w,h);
        // Snap to whole tabs, even when GUI scaling leaves a fractional column.
        int slot=0;
        for (ButtonWidget b:tabs) slot=Math.max(slot,b.preferredWidth(measureFont()));
        int count=Math.min(tabs.size(),Math.max(1,(w+2)/(slot+2)));
        overflow=tabs.size()-count;
        offset=Math.min(offset,overflow);
        int selected=tabs.indexOf(reveal);
        if (selected>=0) offset=Math.max(0,Math.min(overflow,Math.min(selected,Math.max(offset,selected-count+1))));
        reveal=null;
        for (int i=0;i<tabs.size();i++) {
            int left=Math.floorDiv((i-offset)*(w+2),count);
            int right=Math.floorDiv((i-offset+1)*(w+2),count);
            tabs.get(i).layout(x+left,y,right-left-2,20);
        }
        int length=overflow==0?0:Math.max(12,w*count/tabs.size());
        travel=w-length;
        track.layout(x,y+22,overflow>0?w:0,overflow>0?3:0);
        thumb.layout(x+(overflow==0?0:offset*travel/overflow),y+22,length,overflow>0?3:0);
    }

    private boolean inside(double mx,double my) { return mx>=x && mx<x+width && my>=y && my<y+height; }
    private void move(int value) {
        reveal=null;
        offset=Math.max(0,Math.min(overflow,value));
        invalidateLayout();
    }
    @Override public boolean mouseScrolled(double mx,double my,double delta) {
        if (!inside(mx,my) || overflow==0 || delta==0) return false;
        move(offset+(delta>0?-1:1));
        return true;
    }
    @Override public boolean mouseClicked(double mx,double my,int button) {
        if (!inside(mx,my)) return false;
        if (button==0 && overflow>0 && my>=y+20) {
            grab=mx>=thumb.getX() && mx<thumb.getX()+thumb.getWidth()?mx-thumb.getX():thumb.getWidth()/2.0;
            return mouseDragged(mx,my,button,0,0);
        }
        return super.mouseClicked(mx,my,button);
    }
    @Override public boolean mouseDragged(double mx,double my,int button,double dx,double dy) {
        if (grab<0) return super.mouseDragged(mx,my,button,dx,dy);
        move((int)Math.round((mx-x-grab)*overflow/Math.max(1,travel)));
        return true;
    }
    @Override public boolean mouseReleased(double mx,double my,int button) {
        if (grab<0) return super.mouseReleased(mx,my,button);
        grab=-1;
        return true;
    }
}
