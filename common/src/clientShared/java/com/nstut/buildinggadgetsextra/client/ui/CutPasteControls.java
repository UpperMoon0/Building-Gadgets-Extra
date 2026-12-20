package com.nstut.buildinggadgetsextra.client.ui;

import com.nstut.buildinggadgetsextra.common.CutPasteStep;
import com.nstut.openui.api.*;

/** One visible next action, with the same controls as the other tool settings. */
public final class CutPasteControls {
    final VStack instructions=new VStack().gap(4);
    ButtonWidget action;
    private CutPasteControls() {}

    public static CutPasteControls create(CutPasteStep step, Runnable cut) {
        CutPasteControls controls=new CutPasteControls();
        VStack content=controls.instructions;
        if (step == CutPasteStep.PASTE) {
            content.child(new TextWidget("2. Place cut blocks"));
            content.child(new TextWidget("Close menu, aim at destination.").wrap());
            content.child(new TextWidget("Right-click to paste once.").wrap());
            content.child(new TextWidget("Wait for cutting to finish first.").wrap());
        } else {
            content.child(new TextWidget(step == CutPasteStep.CUT ? "1. Ready to cut" : "1. Select an area"));
            content.child(new TextWidget("Right-click: first corner").wrap());
            content.child(new TextWidget("Shift + right-click: other corner").wrap());
            ButtonWidget button = ModifierPanel.button("Cut selection", cut);
            button.enabled(step == CutPasteStep.CUT);
            button.tooltip(step==CutPasteStep.CUT?"Remove the selected blocks and paste them once elsewhere.":"Set both corners to enable Cut.");
            controls.action=button;
        }
        return controls;
    }
}
