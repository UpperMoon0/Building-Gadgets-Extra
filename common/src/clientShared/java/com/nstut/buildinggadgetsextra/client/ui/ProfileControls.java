package com.nstut.buildinggadgetsextra.client.ui;
import com.nstut.openui.api.*;
import com.nstut.buildinggadgetsextra.common.MultitoolMode;
import com.nstut.openui.controls.*;
import com.nstut.openui.layout.*;
import com.nstut.openui.state.*;
import java.util.*;
import java.util.function.*;

/** Framework composition shared by all native screens; no Minecraft drawing or hit logic. */
public final class ProfileControls {
    /** Keep the five profile positions consistent with the existing radial muscle memory. */
    private static final String[] NAMES={"Build","Replace","Select","Move","Remove"};
    private static final String[] ART={"tools","swap","crop","move","remove"};
    public static IconWidget iconFor(MultitoolMode mode) { return WorkshopView.icon(ART[mode.ordinal()],14); }
    public static String name(MultitoolMode mode) { return NAMES[mode.ordinal()]; }

    public static final class Status {
        final String action,measure,setting;
        final IconWidget material;
        public Status(String action,String measure,String setting,IconWidget material) {
            this.action=action;
            this.measure=measure;
            this.setting=setting;
            this.material=material;
        }
        public static Status selection(String action,int x,int y,int z) {
            long volume=(long)x*y*z;
            return new Status(action,x+" x "+y+" x "+z,volume==1?"1 cell":volume+" cells",null);
        }
        public static Status paste(boolean once,int x,int y,int z) {
            return new Status(once?"Paste once":"Paste","Offset X Y Z",x+"  "+y+"  "+z,null);
        }
    }

    static String help(String key) {
        switch(key) {
            case "Build": return "Place blocks using a building mode or a shape.";
            case "Replace": return "Swap matching blocks for a chosen material.";
            case "Select": return "Mark two corners, then copy or save the area.";
            case "Move": return "Cut an area and paste it once elsewhere.";
            case "Remove": return "Set the area and depth of blocks to remove.";
            case "Back": return "Return to the five tools on the wheel.";
            case "Shapes": return "Choose a shape, dimensions and shell thickness.";
            case "Target": return "Choose which existing blocks may be replaced.";
            case "Material": return "Add blocks and adjust their share of the mix.";
            case "Transform": return "Crop, rotate or repeat the selected template.";
            case "Library": return "Search, load or export local templates.";
            case "Settings": return "Browse settings for this tool.";
            case "Modes": return "Return to tool actions, range and modifiers.";
            case "Clear selection": return "Forget both corners without removing world blocks.";
            case "Reset offset": return "Set all three paste offsets to zero.";
            case "Revert dimensions": return "Restore removal dimensions from when this panel opened.";
            case "Reset Array": return "Restore the default array count and spacing.";
            case "Reset Radial": return "Restore the default radial count and pivot.";
            case "Horizontal mirror": return "Reflect the plan horizontally.";
            case "Vertical mirror": return "Reflect the plan vertically.";
            case "Array settings": return "Show or hide array count and spacing.";
            case "Radial settings": return "Show or hide radial count and rotation center.";
            case "Array": return "Repeat at a fixed spacing on X, Y and Z.";
            case "Radial": return "Repeat around a vertical axis.";
            default: return key;
        }
    }

    public static String modeHelp(String key,String title) {
        switch(key.substring(key.lastIndexOf('.')+1)) {
            case "build_to_me": return title+" / Extend from the target toward you.";
            case "grid": return title+" / Work on a spaced grid of blocks.";
            case "horizontal_column":
            case "horizontal_row": return title+" / Follow a level line from the target.";
            case "vertical_column": return title+" / Work along a vertical line.";
            case "vertical_wall": return title+" / Work on an upright plane.";
            case "horizontal_wall": return title+" / Work on a flat layer.";
            case "stairs": return title+" / Step up or down one layer at a time.";
            case "surface": return title+" / Follow the targeted surface.";
            case "copy": return title+" / Set two corners to capture an area.";
            case "cut": return title+" / Select two corners, then review before cutting.";
            case "paste": return title+" / Aim to place the stored structure.";
            default: return title;
        }
    }

    private static String iconHelp(String path,String label) {
        String icon=path.substring(path.lastIndexOf('/')+1);
        switch(icon) {
            case "anchor.png": return "Pin the target in place or release it.";
            case "undo.png": return "Undo the last gadget operation.";
            case "affecttiles.png": return "Allow affected blocks to include block entities.";
            case "raytrace_fluid.png": return "Allow aiming at fluids as well as solid blocks.";
            case "fuzzy.png": return "Match the block type while ignoring state differences.";
            case "connected_area.png": return "Limit the action to connected matching blocks.";
            case "paste_replace.png": return "Allow pasted blocks to replace existing blocks.";
            case "rotate.png": return "Rotate the copied structure by a quarter turn.";
            case "copypaste_materiallist.png": return "Show materials required for this copy.";
            default: return help(label);
        }
    }

    public UIComponent general(MultitoolMode selected, Consumer<MultitoolMode> choose, Status detail,int height) {
        int radius=Math.max(86,Math.min(95,height/2-32));
        Radial wheel = new Radial(radius,56);
        String[] names = NAMES;
        String[] art=ART;
        for (MultitoolMode mode : MultitoolMode.values()) {
            int index = mode.ordinal();
            ButtonWidget tile = new ButtonWidget(names[index]).radius(7)
                    .content(Ui.column(WorkshopView.icon(art[index],28), new TextWidget(names[index]).centered())
                            .gap(4).align(Alignment.CENTER).justify(Justification.CENTER))
                    .onPress(() -> choose.accept(mode));
            tile.tooltip(help(names[index]));
            tile.setColors(0xF014212F, mode == selected ? 0xFF126257 : 0xFF245A86);
            tile.setActive(mode == selected);
            wheel.item(tile);
        }
        IconWidget mark=detail.material!=null?detail.material:WorkshopView.icon(art[selected.ordinal()],16);
        HStack title=Ui.row(mark,new TextWidget(name(selected)).color(0xFF86F5D6))
                .align(Alignment.CENTER).justify(Justification.CENTER).gap(4);
        VStack status=Ui.column(title,
                new TextWidget(detail.action).color(0xFFFFFFFF).centered().marquee(),
                new TextWidget(detail.measure).color(0xFFB7DEFF).centered().marquee(),
                new TextWidget(detail.setting).color(0xFFCFDDE8).centered().marquee())
                .gap(2).justify(Justification.CENTER);
        // Radial reserves a square. Use a shorter rectangle so the bottom
        // corners stay clear of Move and Select even at the minimum GUI size.
        Panel readout=new Panel() {
            @Override public void layout(int x,int y,int w,int h) {
                super.layout(x,y+(h-70)/2,w,70);
            }
        };
        return wheel.center(readout.padding(3).radius(6).colors(0xE6101923,0xFF344758).child(status),96);
    }

    public static UIComponent selection(boolean complete,Runnable paste,Runnable move,Runnable library) {
        ButtonWidget files=WorkshopView.action("files","Library","Browse templates",library);
        if (!complete) return Ui.column(files,new TextWidget("Pick both corners in the world").wrap()).gap(3);
        ButtonWidget place=WorkshopView.action("stamp","Place","Place the copy",paste);
        ButtonWidget transfer=WorkshopView.action("move","Move","Review these corners before cutting",move);
        return Ui.column(Ui.row(place.flex(),transfer.flex()).gap(4),files).gap(3);
    }

    private final List<UIComponent> context=new ArrayList<>();
    private final List<Runnable> refresh=new ArrayList<>();
    private ScrollView scroll;
    private UIComponent undo;
    private UIComponent workflow;
    public enum Action { PRIMARY, SETTINGS, SHAPES, MATERIAL, TARGET, CROP, ROTATE, STAMP, LIBRARY }
    private MultitoolMode tool;
    private boolean legacy;
    private Consumer<Action> open;
    public void actions(MultitoolMode tool,boolean legacy,Consumer<Action> open) {
        this.tool=tool;
        this.legacy=legacy;
        this.open=open;
    }

    private ButtonWidget shortcut(String art,String label,Action action) {
        return WorkshopView.action(art,label,help(label),()->open.accept(action));
    }

    private boolean compactActions(int width) {
        return width<170 && !legacy && (tool==MultitoolMode.BUILD || tool==MultitoolMode.EXCHANGING);
    }

    private void primary(VStack body,int width) {
        if (open==null || tool==MultitoolMode.CUT_PASTE || compactActions(width)) return;
        if (tool==MultitoolMode.COPY_PASTE) {
            if (legacy) body.child(shortcut("files","Library",Action.LIBRARY));
            else {
                HStack transforms=new HStack().gap(3);
                for (Action a:new Action[]{Action.CROP,Action.ROTATE,Action.STAMP}) {
                    String id=a.name().toLowerCase(Locale.ROOT);
                    String title=id.substring(0,1).toUpperCase(Locale.ROOT)+id.substring(1);
                    transforms.child(WorkshopView.card(id,title,"Edit "+id+" before preview",14,()->open.accept(a)).flex());
                }
                body.child(transforms);
            }
        } else if (!legacy || tool!=MultitoolMode.DESTRUCTION) {
            ButtonWidget shape=shortcut("cube","Shapes",Action.SHAPES);
            if (legacy || tool==MultitoolMode.DESTRUCTION) body.child(shape);
            else {
                ButtonWidget source=tool==MultitoolMode.EXCHANGING?shortcut("filter","Target",Action.TARGET):shape;
                ButtonWidget block=shortcut("palette","Material",Action.MATERIAL);
                body.child(Ui.row(source.flex(),block.flex()).gap(4));
            }
        }
    }
    private ButtonWidget cutAction;
    public void workflow(CutPasteControls controls) {
        workflow=controls.instructions;
        cutAction=controls.action;
    }
    public void workflow(UIComponent value) { workflow=value; cutAction=null; }
    private boolean revealSettings;
    public void revealSettings() { revealSettings=true; }
    private double savedScroll;
    private int lastProfile=-1;
    public void clear() { if(scroll!=null) savedScroll=scroll.scrollOffset(); context.clear(); refresh.clear(); undo=null; workflow=null; cutAction=null; }
    public void icon(String namespace,String path,int source,String label,BooleanSupplier selected,Runnable action) {
        ButtonWidget button=ModifierPanel.button(label,action).content(IconWidget.texture(namespace,path,source,source).size(16));
        button.width(24); button.tooltip(iconHelp(path,label));
        if(path.endsWith("/undo.png")) undo=button; else context.add(button); refresh.add(()->button.setActive(selected.getAsBoolean()));
    }
    private Runnable updateFooter=()->{};
    private SaveFeedback rangeFeedback=new SaveFeedback();
    public void tick() { for(Runnable update:refresh) update.run(); updateFooter.run(); }
    public UIComponent root(String title,Radial wheel,String modeLabel,int panelWidth,UIComponent range,ModifierPanel modifiers) { return root(title,wheel,modeLabel,panelWidth,range,modifiers,null); }
    public UIComponent root(String title,Radial wheel,String modeLabel,int panelWidth,UIComponent range,ModifierPanel modifiers,ToolSettingsPanel extra) {
        int profile=modifiers==null?title.hashCode():modifiers.profile();
        if(lastProfile!=profile) { savedScroll=0; rangeFeedback=new SaveFeedback(); }
        lastProfile=profile;
        VStack settings=new VStack().gap(4);
        if(workflow!=null) settings.child(workflow);
        primary(settings,panelWidth);
        int columns=Math.max(1,(panelWidth-16+2)/26);
        int index=0;
        // Undo stays docked to the right of the first row, including wrapped toolbars.
        HStack first=new HStack().gap(2);
        int firstCount=Math.min(context.size(),Math.max(0,columns-(undo!=null?1:0)));
        while(index<firstCount) first.child(context.get(index++));
        if(undo!=null) first.child(new Spacer().flex()).child(undo);
        if(first.childCount()>0) settings.child(first);
        while(index<context.size()) {
            HStack row=new HStack().gap(2);
            for(int count=0;count<columns && index<context.size();count++) row.child(context.get(index++));
            settings.child(row);
        }
        if(range!=null) settings.child(range);
        if(extra!=null) settings.child(extra.content());
        if(modifiers!=null) settings.child(modifiers.content());
        scroll=new ScrollView(settings).scrollTo(savedScroll);
        if(revealSettings && extra!=null) {
            scroll.reveal(extra.content());
            revealSettings=false;
        }
        if(modifiers!=null) modifiers.onReveal(target->scroll.reveal(target));
        UIComponent heading=new TextWidget(tool==null?title:name(tool)).color(0xFF86F5D6);
        if (compactActions(panelWidth)) {
            boolean replace=tool==MultitoolMode.EXCHANGING;
            ButtonWidget options=new ButtonWidget("Settings").height(22).onPress(()->open.accept(Action.SETTINGS));
            options.content(WorkshopView.icon("limits",14)).tooltip(help("Settings"));
            String firstAction=replace?"Target":"Shapes";
            heading=Ui.row(WorkshopView.button(firstAction,help(firstAction),22,
                            ()->open.accept(replace?Action.TARGET:Action.SHAPES)).flex(),
                    WorkshopView.button("Material",help("Material"),22,()->open.accept(Action.MATERIAL)).flex(),
                    options.width(24)).gap(3);
        } else if (tool==MultitoolMode.CUT_PASTE && extra!=null) {
            heading=Ui.row(heading.flex(),WorkshopView.action("limits","Settings","Jump to coordinates and offsets",
                    ()->scroll.reveal(extra.field(0))).width(78)).align(Alignment.CENTER).gap(3);
        } else if (open!=null && tool!=MultitoolMode.CUT_PASTE
                && !(legacy && (tool==MultitoolMode.DESTRUCTION || tool==MultitoolMode.COPY_PASTE)))
            heading=Ui.row(heading.flex(),shortcut("limits","Settings",Action.SETTINGS).width(78))
                    .align(Alignment.CENTER).gap(3);
        if (open!=null && tool!=MultitoolMode.CUT_PASTE && !(legacy && tool==MultitoolMode.DESTRUCTION)) {
            ButtonWidget active=WorkshopView.choice("Modes","Range and modifiers",true,()->scroll.scrollTo(0));
            if (compactActions(panelWidth)) {
                active.content(WorkshopView.icon("tools",12)).tooltip(help("Modes"));
                heading=Ui.row(active.width(22),heading.flex()).gap(2);
            }
            else heading=Ui.row(active.width(42),heading.flex()).gap(5).align(Alignment.CENTER);
        }
        TextWidget footer=new TextWidget("");
        updateFooter=()->{
            if(extra!=null) extra.tick();
            SaveFeedback.show(footer,modifiers==null?"":modifiers.status().getText().getString(),
                    extra==null?"":extra.status().getText().getString(),rangeFeedback.message());
        };
        updateFooter.run();
        VStack right=Ui.column(heading).gap(4);
        if(cutAction!=null) right.child(cutAction);
        right.child(scroll.flex()).child(footer);
        Panel panel=new Panel().radius(6).padding(6).colors(0xFA101923,0xFF456474).child(right); panel.width(panelWidth);
        VStack left=Ui.column(new TextWidget(title).centered(),wheel,new TextWidget(modeLabel).centered()).gap(12).align(Alignment.CENTER).justify(Justification.CENTER);
        left.flex();
        return new Panel(0).radius(0).padding(8).child(Ui.row(left,panel).gap(12));
    }
    public UIComponent range(IntSupplier read,int maximum,IntConsumer save) {
        int initial=read.getAsInt();
        Signal<Double> value=Signals.of((double)initial);
        TextWidget label=new TextWidget("Range: "+initial);
        final int[] last={initial};
        value.subscribe(next->{ int rounded=Math.max(1,Math.min(maximum,(int)Math.round(next))); label.setText("Range: "+rounded); if(rounded!=last[0]) { last[0]=rounded; rangeFeedback.watch(()->read.getAsInt()==rounded); save.accept(rounded); } });
        ButtonWidget minus=ModifierPanel.button("-",()->value.set((double)Math.max(1,last[0]-1)));
        ButtonWidget plus=ModifierPanel.button("+",()->value.set((double)Math.min(maximum,last[0]+1)));
        minus.tooltip("Decrease the gadget range by one block.");
        plus.tooltip("Increase the gadget range by one block.");
        Slider slider=new Slider(value,1,maximum);
        slider.tooltip("Drag to set the range from 1 to "+maximum+" blocks.");
        return Ui.column(label, Ui.row(minus.width(24),slider.flex(),plus.width(24)).gap(6)).gap(4);
    }
}
