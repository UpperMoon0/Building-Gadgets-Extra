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
    private boolean layoutOnly;

    // Trigger the runtime's real viewport layout with a zero-delta probe outside the panel.
    public WorkshopScreenChecks(WorkshopScreen screen) {
        this(screen, name -> {}, () -> {
            screen.uiRuntime().mouseScrolled(-1,-1,0);
            // Older published OpenUI runtimes defer layout until their first render.
            int width=com.nstut.buildinggadgetsextra.client.ui.WorkshopView.panelWidth(screen.width);
            int height=Math.min(364,screen.height-8);
            screen.uiRuntime().root().layoutTree(net.minecraft.client.Minecraft.getInstance().font,
                    com.nstut.buildinggadgetsextra.client.ui.WorkshopView.centered()?(screen.width-width)/2:screen.width-width-4,
                    (screen.height-height)/2,width,height);
        });
        layoutOnly=true;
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

    private void checkHelp(UIComponent node) {
        if ((node instanceof ButtonWidget || node instanceof TextField)
                && (node.tooltip()==null || node.tooltip().getString().isBlank()))
            throw new IllegalStateException("Missing help on "+(node instanceof ButtonWidget b?b.getLabel().getString():"input"));
        for (var child:node.children()) checkHelp(child);
    }

    private UIComponent control(String label) {
        checkHelp(screen.uiRuntime().root());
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

    private void checkLeadingIcon(String label) {
        UIComponent button=control(label);
        checkInsets(button,button);
        if(button.childCount()!=1 || button.child(0).childCount()<2 ||
                !(button.child(0).child(0) instanceof com.nstut.openui.controls.IconWidget))
            throw new IllegalStateException("Missing leading condition icon for "+label);
    }

    private void checkCards(String... labels) {
        for (String label:labels) {
            UIComponent button=control(label);
            checkInsets(button,button);
        }
    }

    // OpenUI resolves its dirty viewport and overlay geometry in inputTarget.
    // Do not redraw the whole 1080p world for every intermediate field edit.
    // Real paint probes (including the library EditBox) and captures still render.
    private void layoutForInput() {
        if (layoutOnly) {
            frame.run();
            return;
        }
        screen.uiRuntime().requestLayout();
        screen.uiRuntime().mouseScrolled(-1, -1, 0);
    }

    private void press(String label) {
        layoutForInput();
        UIComponent b=control(label);
        if (b.parent() instanceof com.nstut.buildinggadgetsextra.client.ui.ToolTabs strip) {
            for (int i=0;i<6;i++) {
                int direction=b.getX()<strip.getX()?1:b.getX()+b.getWidth()>strip.getX()+strip.getWidth()?-1:0;
                if (direction==0) break;
                screen.uiRuntime().mouseScrolled(strip.getX()+5,strip.getY()+5,direction);
                layoutForInput();
            }
            if (b.getX()<strip.getX() || b.getX()+b.getWidth()>strip.getX()+strip.getWidth())
                throw new IllegalStateException("Cannot reveal tab "+label);
        }
        // A short window can put the last row behind the fixed editor.
        // Scroll the actual viewport before hit testing, just as a player would.
        for (UIComponent p=b.parent();p!=null;p=p.parent()) {
            if (!(p instanceof com.nstut.openui.controls.ScrollView)) continue;
            for (int i=0;i<12;i++) {
                int direction=b.getY()<p.getY()?1:b.getY()+b.getHeight()>p.getY()+p.getHeight()?-1:0;
                if (direction==0) break;
                screen.uiRuntime().mouseScrolled(p.getX()+p.getWidth()/2.0,p.getY()+p.getHeight()/2.0,direction);
                layoutForInput();
            }
            if (b.getY()<p.getY() || b.getY()+b.getHeight()>p.getY()+p.getHeight())
                throw new IllegalStateException("Cannot reveal "+label);
        }
        double x=b.getX()+b.getWidth()/2.0, y=b.getY()+b.getHeight()/2.0;
        if (!screen.uiRuntime().mouseClicked(x,y,0))
            throw new IllegalStateException("Workshop button unreachable: "+label);
        if (screen.uiRuntime()!=null) screen.uiRuntime().mouseReleased(x,y,0);
    }

    private void expect(String part) {
        layoutForInput();
        if (!screen.pendingOptions().contains(part))
            throw new IllegalStateException("Workshop draft missing "+part);
    }

    private void enter(String value) {
        layoutForInput();
        ((TextField)control(null)).setValue(value);
        layoutForInput();
        if (!((TextField)control(null)).getValue().equals(value)) throw new IllegalStateException("Entry failed");
    }

    private void raw(String value) {
        press("Find"); enter("raw"); press("Raw configuration"); enter(value); press("Done"); press("Patterns");
    }

    public void automatic() {
        frame.run();
        for(String label:new String[]{"Apply","Discard","Preview"})
            if(find(screen.uiRuntime().root(),label)!=null)
                throw new IllegalStateException("Unexpected manual step: "+label);
    }
    public void run() {
        automatic();
        frame.run();
        for(String label:new String[]{"Material","Settings","Undo","Redo"}) control(label);
        if(find(screen.uiRuntime().root(),"Library")!=null || find(screen.uiRuntime().root(),"Confirm")!=null)
            throw new IllegalStateException("Unrelated controls visible before review");
        if (find(screen.uiRuntime().root(),"Align")!=null || find(screen.uiRuntime().root(),"Presets")!=null)
            throw new IllegalStateException("Settings leaked into primary actions");
        checkCards("Tools","Close","Find","Undo","Redo","Controls","Patterns","Material","Settings");
        for (String name:new String[]{"Controls","Patterns","Material","Settings"}) checkLeadingIcon(name);
        UIComponent strip=control("Patterns").parent();
        UIComponent last=control("Settings");
        if (last.getX()+last.getWidth()>strip.getX()+strip.getWidth()) {
            double x=strip.getX()+5, y=strip.getY()+23;
            var runtime=screen.uiRuntime();
            runtime.mouseClicked(x,y,0);
            runtime.mouseDragged(x+strip.getWidth(),y+8,0,strip.getWidth(),8);
            runtime.mouseReleased(x+strip.getWidth(),y+8,0);
            frame.run();
            if (last.getX()+last.getWidth()>strip.getX()+strip.getWidth())
                throw new IllegalStateException("Scrollbar drag failed to reveal Settings");
        }
        press("Tools");
        var game=net.minecraft.client.Minecraft.getInstance();
        if (!(game.screen instanceof com.nstut.buildinggadgetsextra.client.MultitoolRadialScreen wheel)
                || find(wheel.uiRuntime().root(),"Build")==null)
            throw new IllegalStateException("Tools did not return directly to wheel");
        wheel.openActiveProfile();
        wheel.uiRuntime().root().layoutTree(game.font,0,0,wheel.width,wheel.height);
        var patternTab=find(wheel.uiRuntime().root(),"Patterns");
        if (patternTab==null || !wheel.uiRuntime().mouseClicked(patternTab.getX()+6,patternTab.getY()+6,0)
                || game.screen!=screen) throw new IllegalStateException("Cannot reopen Patterns");
        press("Controls");
        var mc=net.minecraft.client.Minecraft.getInstance();
        if (!(mc.screen instanceof com.nstut.buildinggadgetsextra.client.MultitoolRadialScreen radial))
            throw new IllegalStateException("Missing native controls");
        radial.uiRuntime().root().layoutTree(mc.font,0,0,radial.width,radial.height);
        for (String name:new String[]{"Tools","Find","Close","Controls","Patterns","Material","Settings"})
            if (find(radial.uiRuntime().root(),name)==null) throw new IllegalStateException("Header missing "+name);
        var modes=find(radial.uiRuntime().root(),"Patterns");
        if (modes==null || !radial.uiRuntime().mouseClicked(modes.getX()+6,modes.getY()+6,0) || mc.screen!=screen)
            throw new IllegalStateException("Cannot return to mode grid");
        press("Find"); frame.run();
        control(null).requestFocus();
        if (!screen.uiRuntime().hasTextInputFocus() ||
                com.nstut.buildinggadgetsextra.client.ui.WorkshopView.inventoryBack(screen.uiRuntime()))
            throw new IllegalStateException("Inventory key stole search input");
        screen.uiRuntime().keyPressed(69,18,0);
        screen.uiRuntime().charTyped('e',0);
        if (!((TextField)control(null)).getValue().equals("e")) throw new IllegalStateException("Search lost E");
        enter("cone"); press("Choose cone"); frame.run();
        capture.accept("inspector-shapes.png");
        press("Cone"); press("Hollow"); automatic();
        expect("shape=cone"); expect("shell=1");
        // A resumed integration world can retain a previous inspector size.
        raw("shape=cone size=5,3,5 shell=1");
        press("+"); expect("size=6,3,5");
        press("+"); expect("size=7,3,5");
        raw("shape=cone size=7,5,7 shell=1");
        capture.accept("workshop-build.png");
        press("Material");
        frame.run();
        if (find(screen.uiRuntime().root(),"Custom palette")!=null || find(screen.uiRuntime().root(),"Mix 3:1")!=null)
            throw new IllegalStateException("Duplicate palette navigation");
        press("Add block"); enter("no_such_block");
        if (find(screen.uiRuntime().root(),"Stone")!=null) throw new IllegalStateException("Block search did not filter");
        enter("minecraft:stone"); checkCards("Stone");
        capture.accept("material-search.png");
        press("Stone"); expect("palette=stone");
        press("+"); press("+"); expect("stone*3");
        press("Add block"); enter("ANDESITE"); press("Andesite");
        expect("palette=stone*3,andesite");
        capture.accept("workshop-palette.png");
        frame.run(); checkCards("Stone","Andesite","Add block");
        if (control("Stone").childCount()==0) throw new IllegalStateException("Missing palette icon");
        press("+"); expect("stone*4"); capture.accept("palette-weights.png");
        press("Add block"); enter("block of gold"); control("Block of Gold"); enter("minecraft:gold_block"); control("Block of Gold"); enter("oak planks"); control("Oak Planks"); enter("minecraft:oak_planks"); press("Oak Planks"); expect("oak_planks");
        press("Patterns"); press("Bezier"); expect("points=");
        press("Add point"); expect(";6,0,0;0,0,0"); press("Remove point 4");
        capture.accept("workshop-bezier.png");
        press("Patterns"); press("Cone"); press("Settings"); expect("shape=cone");
        frame.run(); capture.accept("settings-index.png");
        boolean startedCentered=find(screen.uiRuntime().root(),"Panel: Center")!=null;
        if (startedCentered) press("Panel: Center");
        try {
            press("Panel: Right"); frame.run();
            var centered=screen.uiRuntime().root();
            if (Math.abs(centered.getX()*2+centered.getWidth()-screen.width)>1)
                throw new IllegalStateException("Center preference ignored");
            capture.accept("centered-panel.png");
        } finally {
            frame.run();
            if (!startedCentered && find(screen.uiRuntime().root(),"Panel: Center")!=null) press("Panel: Center");
        }
        frame.run();
        press("Raw configuration"); enter("grid=0"); press("Done"); expect("shape=cone");
        enter("grid=3 offset=0,1,0"); capture.accept("raw-options.png"); press("Cancel"); expect("shape=cone");
        press("Align"); press("+"); press("Lock Y"); expect("grid="); expect("lock=");
        checkCards("Reset XYZ","Air +5","Pin hit","Unpin","Relative");
        capture.accept("workshop-align.png");
        press("Settings"); press("Filters"); press("Clear all");
        press("Add condition"); frame.run(); capture.accept("condition-picker.png");
        press("Logs"); press("Include"); press("Add condition"); enter("non-air"); press("Non-air");
        expect("mask=!#logs&solid"); checkCards("Add condition","Clear all","Exclude","Include");
        checkLeadingIcon("Logs"); checkLeadingIcon("Non-air");
        capture.accept("workshop-filters.png");
        press("Non-air"); enter("minecraft:gold_block"); press("Block of Gold");
        expect("mask=!#logs&gold_block"); checkLeadingIcon("Block of Gold");
        press("Block of Gold"); enter("non-air"); press("Non-air");
        press("Match any"); expect("mask=!#logs|solid"); press("Match all"); expect("mask=!#logs&solid");
        press("Non-air"); enter("replaceable"); press("Replaceable"); expect("mask=!#logs&replaceable");
        press("Replaceable"); enter("non-air"); press("Non-air"); expect("mask=!#logs&solid");
        press("X"); expect("mask=solid"); press("Add condition"); press("Logs"); press("Include"); expect("mask=!solid&#logs");
        press("Clear all"); press("Exclude logs"); press("Add condition"); press("Non-air");
        press("Area"); press("Connected"); expect("connected=1"); expect("mask=!#logs&solid");
        capture.accept("filter-area.png");
        press("All matches"); expect("connected=0");
        press("Output"); frame.run(); checkCards("Remap","Variant");
        press("Variant"); press("Choose variant"); press("stairs"); expect("variant=stairs");
        press("facing   Default"); press("south"); press("half   Default"); press("bottom"); expect("properties=facing:south,half:bottom");
        capture.accept("workshop-stairs.png");
        raw("shape=cone"); press("Find"); enter("remap"); press("Output blocks"); press("Remap");
        press("Add pair"); enter("oak_planks"); press("Oak Planks"); enter("spruce_planks"); press("Spruce Planks");
        expect("remap=oak_planks>spruce_planks");
        if (net.minecraft.client.Minecraft.getInstance().font.width("Remap")+8>control("Remap").getWidth())
            throw new IllegalStateException("Remap caption truncated");
        capture.accept("workshop-wood.png");
        press("Settings"); press("Presets"); press("2"); frame.run(); checkCards("Save","Load");
        capture.accept("workshop-tools.png");
        press("Patterns"); press("Cone"); expect("shape=cone");
        press("Settings"); press("Geometry"); screen.onClose(); frame.run(); control("Filters");
        screen.onClose(); frame.run(); control("Cone"); expect("shape=cone");
    }

    public void pyramid() {
        raw("shape=pyramid size=5,3,5 palette=gold_block offset=1,-1,-2");
    }

    private static boolean hasText(UIComponent node,String text) {
        if (!node.isVisible()) return false;
        if (node instanceof com.nstut.openui.api.TextWidget t && t.getText().getString().equals(text)) return true;
        for (var child:node.children()) if (hasText(child,text)) return true;
        return false;
    }

    public void summaryAndBack(java.util.function.BooleanSupplier inventory) {
        frame.run();
        var root=screen.uiRuntime().root();
        if (!hasText(root,"blocks") || !hasText(root,"2") || !hasText(root,"Creative"))
            throw new IllegalStateException("Expected live two-block creative estimate");
        capture.accept("preview-summary.png");
        UIComponent undo=control("Undo");
        int y=undo.getY()-11;
        root.preRender(undo.getX()+12,y);
        screen.tick();
        frame.run();
        if (!hasText(root,"Stone") || !hasText(root,"No energy required") || undo.getY()-11!=y)
            throw new IllegalStateException("Hover should reveal the stone breakdown above a stable footer");
        capture.accept("preview-materials.png");
        root.preRender(-1,-1);
        screen.tick();
        if (hasText(root,"No energy required")) throw new IllegalStateException("Hover details stayed open");
        com.nstut.buildinggadgetsextra.client.PreviewChecks.energyBar(screen,undo.getX()+12,y,frame);
        if (!hasText(root,"3k FE / 3.88k FE") || hasText(root,"880 FE short")
                || hasText(root,"3000 FE available") || hasText(root,"Creative"))
            throw new IllegalStateException("Survival estimate did not expose energy shortfall");
        capture.accept("preview-energy-fixture.png");
        screen.tick();
        press("Settings");
        if (!inventory.getAsBoolean() || net.minecraft.client.Minecraft.getInstance().screen!=screen)
            throw new IllegalStateException("Inventory key did not return to Patterns");
        frame.run();
        control("Cone");
    }

    public void preview() {
        raw("shape=line size=2,1,1 palette=stone mask=air offset=0,0,0");
        automatic();
    }

    public boolean openPagedLibrary() {
        press("Library");
        frame.run();
        return find(screen.uiRuntime().root(),">")!=null;
    }

    public void templates() {
        frame.run();
        if(find(screen.uiRuntime().root(),"Shapes")!=null) throw new IllegalStateException("Shapes on template profile");
        if (!screen.pendingOptions().isEmpty()) throw new IllegalStateException("Crop shortcut staged an example");
        press("+"); expect("crop=");
        checkCards("Crop","Trim","Stamp","Rotate","Settings");
        if (net.minecraft.client.Minecraft.getInstance().font.width("Remapped")+8>control("Remapped").getWidth())
            throw new IllegalStateException("Export label exceeds button");
        capture.accept("workshop-crop.png");
        press("Stamp"); press("+"); expect("repeat=");
        press("Copies 2"); enter("3"); press("Done"); expect("repeat=3");
        press("X 1"); enter("5"); press("Done"); expect("step=5,0,0");
        capture.accept("workshop-repeat.png");
        press("Library"); frame.run(); control("Access"); press("Transform"); expect("repeat=");
        press("Settings"); press("Filters"); press("Source"); press("Exclude logs"); expect("source=!#logs"); checkLeadingIcon("Logs");
        press("Destination"); press("Only empty spaces"); expect("mask=air"); expect("source=!#logs"); press("Transform");
        press("Library"); frame.run(); control("Access"); control("Go");
        TextField lookup=(TextField)control(null);
        UIComponent hint=lookup.parent().child(1);
        if (!hint.isVisible() || hint.getX()!=lookup.getX()+4 || hint.getWidth()!=lookup.getWidth()-8)
            throw new IllegalStateException("Library placeholder outside input padding");
        if (layoutOnly) {
            // NeoForge's fixture lays out without painting. EditBoxWrapper normally does this in render.
            var box=lookup.getEditBox();
            box.setX(lookup.getX()+4);
            box.setY(lookup.getY()+(lookup.getHeight()-net.minecraft.client.Minecraft.getInstance().font.lineHeight)/2);
            box.setWidth(Math.max(10,lookup.getWidth()-8));
        }
        double x=lookup.getX()+6,y=lookup.getY()+lookup.getHeight()/2.0;
        if (!screen.uiRuntime().mouseClicked(x,y,0)) throw new IllegalStateException("Hint intercepted click");
        if (screen.uiRuntime()!=null) screen.uiRuntime().mouseReleased(x,y,0);
        if (!lookup.isFocused()) throw new IllegalStateException("Library input did not gain focus");
        enter("*arch");
        if (hint.isVisible()) throw new IllegalStateException("Hint covers typed query");
        enter("");
        if (!hint.isVisible()) throw new IllegalStateException("Clearing did not restore hint");
        capture.accept("workshop-library.png");
        press("Transform");
    }
}
