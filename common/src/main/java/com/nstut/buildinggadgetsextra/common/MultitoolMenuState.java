package com.nstut.buildinggadgetsextra.common;

import java.util.Objects;

/** Loader-independent two-level navigation state for the multitool radial menu. */
public final class MultitoolMenuState {
    private Page page = Page.GENERAL;
    private MultitoolMode selectedTool;

    public MultitoolMenuState(MultitoolMode selectedTool) {
        this.selectedTool = Objects.requireNonNull(selectedTool, "selectedTool");
    }

    public Page page() {
        return page;
    }

    public MultitoolMode selectedTool() {
        return selectedTool;
    }

    public void openTool(MultitoolMode tool) {
        selectedTool = Objects.requireNonNull(tool, "tool");
        page = Page.SUBMENU;
    }

    public void back() {
        page = Page.GENERAL;
    }

    /** The empty center and a short tap always leave the wheel open. */
    public static MultitoolMode gesture(double dx,double dy,long heldMillis) {
        if (heldMillis<180 || !Double.isFinite(dx) || !Double.isFinite(dy) || dx*dx+dy*dy<40*40) return null;
        MultitoolMode[] tools=MultitoolMode.values();
        double angle=Math.atan2(dy,dx)+Math.PI/2;
        return tools[Math.floorMod((int)Math.round(angle*tools.length/(2*Math.PI)),tools.length)];
    }

    public enum Page {
        GENERAL,
        SUBMENU
    }
}
