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

    // Trigger the runtime's real viewport layout with a zero-delta probe outside the panel.
    public WorkshopScreenChecks(WorkshopScreen screen) {
        this(screen, name -> {}, () -> {
            screen.uiRuntime().mouseScrolled(-1,-1,0);
            // Older published OpenUI runtimes defer layout until their first render.
            int width=com.nstut.buildinggadgetsextra.client.ui.WorkshopView.panelWidth(screen.width);
            int height=Math.min(364,screen.height-8);
            screen.uiRuntime().root().layoutTree(net.minecraft.client.Minecraft.getInstance().font,
                    screen.width-width-4,(screen.height-height)/2,width,height);
        });
    }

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
            throw new IllegalStateException("Missing workshop control "+label+" at "+screen.width+"x"+screen.height
                    +(hit==null?" absent":" size "+hit.getWidth()+"x"+hit.getHeight()));
        return hit;
    }

    private void checkInsets(UIComponent button, UIComponent node) {
        for (UIComponent child:node.children()) {
            if (child.getX()<button.getX()+4 || child.getY()<button.getY()+4
                    || child.getX()+child.getWidth()>button.getX()+button.getWidth()-4
                    || child.getY()+child.getHeight()>button.getY()+button.getHeight()-4)
                throw new IllegalStateException("Content exceeds inset of "+((ButtonWidget)button).getLabel().getString());
            checkInsets(button,child);
        }
    }

    private void checkCards(String... labels) {
        for (String label:labels) {
            UIComponent button=control(label);
            checkInsets(button,button);
        }
    }

    private void press(String label) {
        frame.run();
        UIComponent b=control(label);
        // A short window can put the last row behind the fixed editor.
        // Scroll the actual viewport before hit testing, just as a player would.
        for (UIComponent p=b.parent();p!=null;p=p.parent()) {
            if (!(p instanceof com.nstut.openui.controls.ScrollView)) continue;
            for (int i=0;i<12;i++) {
                int direction=b.getY()<p.getY()?1:b.getY()+b.getHeight()>p.getY()+p.getHeight()?-1:0;
                if (direction==0) break;
                screen.uiRuntime().mouseScrolled(p.getX()+p.getWidth()/2.0,p.getY()+p.getHeight()/2.0,direction);
                frame.run();
            }
            if (b.getY()<p.getY() || b.getY()+b.getHeight()>p.getY()+p.getHeight())
                throw new IllegalStateException("Cannot reveal "+label);
        }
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
        for(String label:new String[]{"Material","Apply","Preview","Advanced","Undo","Redo"}) control(label);
        if(find(screen.uiRuntime().root(),"Library")!=null || find(screen.uiRuntime().root(),"Confirm")!=null)
            throw new IllegalStateException("Unrelated controls visible before review");
        if (find(screen.uiRuntime().root(),"Align")!=null || find(screen.uiRuntime().root(),"Presets")!=null)
            throw new IllegalStateException("Settings leaked into primary actions");
        checkCards("Find");
        press("Find"); enter("cone"); press("Choose cone"); frame.run();
        capture.accept("inspector-shapes.png");
        press("Cone"); press("Hollow"); press("Advanced"); expect("shape=cone"); expect("shell=1");
        // A resumed integration world can retain a previous inspector size.
        enter("shape=cone size=5,3,5 shell=1");
        press("+"); expect("size=6,3,5");
        press("+"); expect("size=7,3,5");
        enter("shape=cone size=7,5,7 shell=1");
        capture.accept("workshop-build.png");
        enter(""); press("Material");
        enter("no_such_block");
        if (find(screen.uiRuntime().root(),"stone")!=null) throw new IllegalStateException("Block search did not filter");
        enter("OAK PLANKS"); control("oak planks");
        enter("minecraft:stone"); checkCards("stone");
        capture.accept("material-search.png");
        press("stone"); press("Shapes"); expect("palette=minecraft:stone");
        press("Material"); press("Clear"); frame.run(); control("oak planks");
        press("Mix 3:1");
        checkCards("stone");
        capture.accept("workshop-palette.png");
        press("Shapes"); expect("palette=stone*3,andesite*1"); enter(""); press("Bezier"); expect("points=");
        capture.accept("workshop-bezier.png");
        enter("shape=cone");
        press("Settings"); press("Align"); expect("shape=cone");
        enter(""); press("Grid"); press("Lock Y"); expect("grid=2 lock=y");
        checkCards("Grid","Offset","Reset XYZ","Air +5","Pin hit","Unpin","Relative");
        capture.accept("workshop-align.png");
        enter("");
        press("Filters"); press("Air"); press("NOT"); press("Logs"); expect("mask=air&!#logs");
        checkCards("Air","Non-air","Selected","Exact state","Offhand","Replaceable","Any block","Logs");
        capture.accept("workshop-filters.png");
        press("Area"); press("Connected"); expect("connected=1"); expect("mask=air&!#logs");
        capture.accept("filter-area.png");
        press("All matches"); expect("connected=0");
        press("Output"); checkCards("Remap","Variant");
        enter(""); press("Variant"); expect("variant=stairs");
        capture.accept("workshop-stairs.png");
        enter(""); press("Find"); enter("remap"); press("Output blocks"); press("Remap"); expect("remap=");
        if (net.minecraft.client.Minecraft.getInstance().font.width("Remap")+8>control("Remap").getWidth())
            throw new IllegalStateException("Remap caption truncated");
        capture.accept("workshop-wood.png");
        enter(""); press("Presets"); press("Slot 1 >"); frame.run(); control("Slot 2 >");
        capture.accept("workshop-tools.png");
        press("Back"); press("Shapes"); enter(""); press("Cone"); expect("shape=cone");
    }

    public void preview() {
        enter("shape=line size=2,1,1 palette=stone mask=air");
        press("Preview");
        frame.run();
        if (find(screen.uiRuntime().root(),"Edit")==null) throw new IllegalStateException("Missing review bar");
    }

    public boolean openPagedLibrary() {
        press("Library");
        frame.run();
        return find(screen.uiRuntime().root(),">")!=null;
    }

    public void templates() {
        frame.run();
        if(find(screen.uiRuntime().root(),"Shapes")!=null) throw new IllegalStateException("Shapes on template profile");
        expect("crop=");
        checkCards("Crop","Trim","Stamp","Rotate","Settings","Preview");
        if (net.minecraft.client.Minecraft.getInstance().font.width("Remapped")+8>control("Remapped").getWidth())
            throw new IllegalStateException("Export label exceeds button");
        capture.accept("workshop-crop.png");
        enter(""); press("Stamp"); expect("step=");
        capture.accept("workshop-repeat.png");
        press("Library"); frame.run(); control("Access"); control("Go");
        TextField lookup=(TextField)control(null);
        UIComponent hint=lookup.parent().child(1);
        if (!hint.isVisible() || hint.getX()!=lookup.getX()+4 || hint.getWidth()!=lookup.getWidth()-8)
            throw new IllegalStateException("Library placeholder outside input padding");
        double x=lookup.getX()+6,y=lookup.getY()+lookup.getHeight()/2.0;
        if (!screen.uiRuntime().mouseClicked(x,y,0)) throw new IllegalStateException("Hint intercepted click");
        screen.uiRuntime().mouseReleased(x,y,0);
        if (!lookup.isFocused()) throw new IllegalStateException("Library input did not gain focus");
        enter("*arch");
        if (hint.isVisible()) throw new IllegalStateException("Hint covers typed query");
        enter("");
        if (!hint.isVisible()) throw new IllegalStateException("Clearing did not restore hint");
        capture.accept("workshop-library.png");
        press("Transform"); expect("repeat=3"); enter("");
    }
}
