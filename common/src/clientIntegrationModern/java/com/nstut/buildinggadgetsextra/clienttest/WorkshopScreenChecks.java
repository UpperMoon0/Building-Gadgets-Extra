package com.nstut.buildinggadgetsextra.clienttest;

import com.nstut.buildinggadgetsextra.client.WorkshopScreen;
import com.nstut.openui.api.ButtonWidget;
import com.nstut.openui.api.UIComponent;
import com.nstut.openui.controls.TextField;
import java.util.function.Consumer;

/** Real hit testing, with no placement or file operations. */
public final class WorkshopScreenChecks {
    private final WorkshopScreen screen;
    private final Consumer<String> capture;
    private final Runnable frame;

    public WorkshopScreenChecks(WorkshopScreen screen, Consumer<String> capture, Runnable frame) {
        this.screen=screen;
        this.capture=capture;
        this.frame=frame;
    }

    private UIComponent find(UIComponent root, String label) {
        if (label==null && root instanceof TextField) return root;
        if (root instanceof ButtonWidget b && b.getLabel().getString().equals(label)) return b;
        for (UIComponent child:root.children()) {
            UIComponent hit=find(child,label);
            if (hit!=null) return hit;
        }
        return null;
    }

    private UIComponent control(String label) {
        UIComponent hit=find(screen.uiRuntime().root(),label);
        if (hit==null || hit.getWidth()<1 || hit.getHeight()<1)
            throw new IllegalStateException("Missing workshop control "+label);
        return hit;
    }

    private void press(String label) {
        frame.run();
        UIComponent b=control(label);
        double x=b.getX()+b.getWidth()/2.0, y=b.getY()+b.getHeight()/2.0;
        if (!screen.uiRuntime().mouseClicked(x,y,0))
            throw new IllegalStateException("Workshop button unreachable: "+label);
        screen.uiRuntime().mouseReleased(x,y,0);
    }

    private void expect(String part) {
        frame.run();
        if (!((TextField)control(null)).getValue().contains(part))
            throw new IllegalStateException("Workshop draft missing "+part);
    }

    private void enter(String value) {
        frame.run();
        ((TextField)control(null)).setValue(value);
        expect(value);
    }

    public void run() {
        frame.run();
        for(String label:new String[]{"Material","Apply","Preview","Confirm","Undo","Redo"}) control(label);
        press("Cone"); press("Hollow"); expect("shape=cone"); expect("shell=1");
        press("+"); expect("size=6,3,5");
        press("+"); expect("size=7,3,5");
        enter("shape=cone size=7,5,7 shell=1");
        capture.accept("workshop-build.png");
        enter(""); press("Material"); expect("palette=");
        capture.accept("workshop-palette.png");
        enter(""); press("Bezier"); expect("points=");
        capture.accept("workshop-bezier.png");
        enter("shape=cone");
        press("Align"); expect("shape=cone");
        enter(""); press("Grid"); press("Lock Y"); expect("grid=2 lock=y");
        capture.accept("workshop-align.png");
        enter("");
        press("Filters"); press("Air"); press("NOT"); press("Logs"); expect("mask=air&!#logs");
        capture.accept("workshop-filters.png");
        enter(""); press("Variant"); expect("variant=stairs");
        capture.accept("workshop-stairs.png");
        enter(""); press("Remap"); expect("remap=");
        capture.accept("workshop-wood.png");
        enter(""); press("Tools"); press("Slot 1 >"); frame.run(); control("Slot 2 >");
        capture.accept("workshop-tools.png");
        press("Crop"); expect("crop=");
        capture.accept("workshop-crop.png");
        enter(""); press("Stamp"); expect("step=");
        capture.accept("workshop-repeat.png");
        press("Library"); frame.run(); control("Access");
        capture.accept("workshop-library.png");
        press("Shapes"); expect("repeat=3"); enter(""); press("Cone"); expect("shape=cone");
    }
}
