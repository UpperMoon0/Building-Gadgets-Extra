package com.nstut.buildinggadgetsextra.client.ui;

import com.nstut.buildinggadgetsextra.common.ExtraConstants;
import com.nstut.buildinggadgetsextra.common.TemplateLibrary;
import com.nstut.buildinggadgetsextra.common.planner.Geometry;
import com.nstut.buildinggadgetsextra.common.planner.WorkshopDraft;
import com.nstut.buildinggadgetsextra.common.planner.WorkshopOptions;
import com.nstut.openui.api.*;
import com.nstut.openui.controls.IconWidget;
import com.nstut.openui.controls.ScrollView;
import com.nstut.openui.controls.TextField;
import com.nstut.openui.layout.Alignment;
import com.nstut.openui.layout.Justification;
import com.nstut.openui.state.Signal;
import com.nstut.openui.state.Signals;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Path;
import java.util.*;
import java.util.function.Consumer;

/** One OpenUI component tree across BG1 and BG2. The adapter owns game and network calls. */
public final class WorkshopView {
    private static final int INK=0xFF101923, TILE=0xFF223344, HOVER=0xFF324C62;
    private static final int ACTIVE=0xFF126257, MINT=0xFF86F5D6, WHITE=0xFFF1F7FB;
    private static final String[] TABS={"Build","Align","Filters","Tools","Library"};
    private static final String[] ICONS={"cube","move","filter","tools","files"};
    private final boolean legacy;
    private final Runnable refresh,close,open,save;
    private final Consumer<String> send;
    private final Consumer<Path> load;
    private final Path folder;
    private final Signal<String> draft=Signals.of(""), search=Signals.of("");
    private final Map<String,ButtonWidget> shapes=new HashMap<>();
    private String filter="", join="&", notice="", lastShape="";
    private int tab,page,slot=1;
    private boolean negate,compact,narrow;
    private TextWidget feedback;
    private final TextWidget[] dimensions=new TextWidget[3];
    private String lastSize="", lastAxis="y";

    public void restore(String stored) {
        lastShape=WorkshopDraft.option(stored,"shape",lastShape);
        lastSize=WorkshopDraft.option(stored,"size",lastSize);
        lastAxis=WorkshopDraft.option(stored,"axis",lastAxis);
    }

    private void updateDimensions() {
        String[] values=WorkshopDraft.option(draft.get(),"size",lastSize.isEmpty()?"1,1,1":lastSize).split(",",-1);
        for (int i=0;i<3;i++) if (dimensions[i]!=null)
            dimensions[i].setText("XYZ".charAt(i)+" "+(values.length==3 ? values[i] : "?"));
    }

    private void adjust(int i,int delta) {
        try {
            String[] values=WorkshopDraft.option(draft.get(),"size",lastSize.isEmpty()?"1,1,1":lastSize).split(",",-1);
            if (values.length!=3) throw new IllegalArgumentException();
            int value=WorkshopOptions.bounded(values[i],1,128);
            values[i]=Integer.toString(Math.max(1,Math.min(128,value+delta)));
            patch("size="+String.join(",",values));
        } catch (IllegalArgumentException invalid) { status("Use size=X,Y,Z"); }
    }

    public WorkshopView(boolean legacy, Runnable refresh, Runnable close, Consumer<String> send,
                        Path folder, Consumer<Path> load, Runnable open, Runnable save) {
        this.legacy=legacy;
        this.refresh=refresh;
        this.close=close;
        this.send=send;
        this.folder=folder;
        this.load=load;
        this.open=open;
        this.save=save;
        draft.subscribe(value -> {
            String selected=WorkshopDraft.option(value,"shape",lastShape);
            updateDimensions();
            shapes.forEach((key,button)->highlight(button,key.equals(selected)));
            status(value.trim().isEmpty() ? "" : "Apply changes");
        });
    }

    public static IconWidget icon(String id,int size) {
        return IconWidget.texture(ExtraConstants.MOD_ID,"textures/gui/workshop/"+id+".png",48,48).size(size);
    }

    private static TextWidget label(String value) {
        return new TextWidget(value).color(WHITE).centered().ellipsis();
    }

    private static ButtonWidget button(String name, String tip, int height, Runnable click) {
        ButtonWidget b=new ButtonWidget(name,TILE,HOVER,WHITE).radius(4).height(height).onPress(click);
        if (!tip.isEmpty()) b.tooltip(tip);
        return b;
    }

    public static ButtonWidget action(String art, String name, String tip, Runnable click) {
        ButtonWidget b=button(name,tip,24,click);
        b.content(Ui.row(icon(art,14),label(name)).gap(4).align(Alignment.CENTER).justify(Justification.CENTER));
        return b;
    }

    private void highlight(ButtonWidget b,boolean selected) {
        b.setColors(TILE,selected?ACTIVE:HOVER);
        b.setActive(selected);
    }

    private ButtonWidget tile(String art,String title,String tip,Runnable click) {
        int size=compact?18:26;
        ButtonWidget b=button(title,tip,size+22,click);
        b.content(Ui.column(icon(art,size),label(title)).gap(2).align(Alignment.CENTER).justify(Justification.CENTER));
        b.setColors(TILE,art.equals("remove")?0xFF7B403F:HOVER);
        return b;
    }

    private void status(String info) {
        notice=info;
        if (feedback!=null) feedback.setText(info);
    }

    private void exit(String command) {
        send.accept(command);
        close.run();
    }

    private boolean ready() {
        if (draft.get().trim().isEmpty()) return true;
        status("Apply or clear first");
        return false;
    }

    private void run(String command) {
        if (ready()) exit(command);
    }

    private void patch(String text) {
        try { draft.set(WorkshopDraft.merge(draft.get(),text)); }
        catch (IllegalArgumentException error) { status(error.getMessage()); }
    }

    private void apply() {
        String value=draft.get().trim();
        if (value.isEmpty()) { status("Choose a setting"); return; }
        try {
            WorkshopOptions options=new WorkshopOptions(value);
            if (legacy) options.requireLegacyOptions();
            restore(value);
            send.accept("set "+value);
            draft.set("");
            status("Sent to server");
        } catch (IllegalArgumentException error) {
            status("Check options");
        }
    }

    private HStack equal(UIComponent... children) {
        HStack row=new HStack().gap(4);
        for (UIComponent c:children) row.child(c.flex());
        return row;
    }

    private void grid(VStack body,int cols,List<ButtonWidget> buttons) {
        for(int start=0;start<buttons.size();start+=cols) {
            HStack row=new HStack().gap(4);
            for(int i=start;i<start+cols;i++) {
                UIComponent cell=i<buttons.size()?buttons.get(i):new Spacer();
                row.child(cell.flex());
            }
            body.child(row);
        }
    }

    public UIComponent build(int width,int height) {
        compact=height<276;
        narrow=width<390;
        shapes.clear();
        Arrays.fill(dimensions,null);
        feedback=label(notice).color(MINT);
        HStack header=Ui.row(icon("cube",16),new TextWidget("Workshop").color(WHITE),
                feedback.flex(),button("X","Close workshop",18,close).width(22)).gap(5).align(Alignment.CENTER);
        HStack tabs=new HStack().gap(3);
        for(int i=0;i<TABS.length;i++) {
            if (legacy && i==2) continue;
            final int index=i;
            Runnable select=()->{tab=index;status("");refresh.run();};
            ButtonWidget b=narrow?button(TABS[i],"",22,select):action(ICONS[i],TABS[i],"",select);
            b.setColors(0xFF182636,ACTIVE);
            b.setActive(i==tab);
            tabs.child(b.flex());
        }
        VStack body=new VStack().gap(4);
        switch(tab) {
            case 0: buildShapes(body); break;
            case 1: alignment(body); break;
            case 2: filters(body); break;
            case 3: tools(body); break;
            case 4: library(body); break;
            default: throw new IllegalStateException();
        }
        VStack root=Ui.column(header,tabs,new ScrollView(body).flex()).gap(compact?4:6);
        if (tab==4) {
            root.child(equal(action("files","Open","Choose an external NBT file",()->{if(ready()) open.run();}),
                    action("save","Export","Save the current template",()->{if(ready()) save.run();}),
                    action("lock","Access","Check server upload permission",()->run("uploads"))));
        } else {
            TextField options=new TextField(draft).maxLength(WorkshopDraft.MAX_LENGTH)
                    .placeholder("Choose a tile or enter options");
            ButtonWidget apply=action("check","Apply","Send edited settings to the server",this::apply);
            apply.setColors(ACTIVE,0xFF168674);
            root.child(Ui.row(options.flex(),button("X","Discard pending edits",24,()->draft.set("")).width(24),
                    apply.width(64)).gap(4));
            if (!legacy) {
                ButtonWidget preview=action("eye","Preview","Review cost and positions",()->run("preview"));
                preview.setColors(0xFF214E75,0xFF306DA0);
                ButtonWidget confirm=action("check","Confirm","Commit the last server preview",()->run("confirm"));
                confirm.setColors(ACTIVE,0xFF168674);
                root.child(equal(action("undo","Undo","Preview undo",()->run("undo")),
                        action("redo","Redo","Preview redo",()->run("redo")),preview,confirm));
            }
        }
        return new Panel().radius(7).padding(compact?7:10).colors(INK,0xFF456474).child(root);
    }

    private void buildShapes(VStack body) {
        List<ButtonWidget> cells=new ArrayList<>();
        for (Geometry.Shape s:Geometry.Shape.values()) {
            String key=s.name().toLowerCase(Locale.ROOT);
            String title=key.substring(0,1).toUpperCase(Locale.ROOT)+key.substring(1);
            ButtonWidget b=tile(key,title,"Edit "+key+" dimensions",()->{
                try { draft.set(WorkshopDraft.shape(s,draft.get(),lastSize)); }
                catch (IllegalArgumentException error) { status(error.getMessage()); }
            });
            highlight(b,key.equals(WorkshopDraft.option(draft.get(),"shape",lastShape)));
            shapes.put(key,b);
            cells.add(b);
        }
        cells.add(legacy ? tile("grid","Grid","Grid interval",()->patch("grid=2")) :
                tile("palette","Material","Weighted palette • edit block IDs and weights",()->patch("palette=stone*3,andesite*1")));
        grid(body,narrow?4:6,cells);
        HStack adjusters=new HStack().gap(4);
        for(int i=0;i<3;i++) {
            final int axis=i;
            dimensions[i]=label("").color(new int[]{0xFFFFA898,0xFF8EE5B1,0xFF92C9FF}[i]);
            adjusters.child(Ui.row(
                    button("-","Decrease "+"XYZ".charAt(i),22,()->adjust(axis,-1)).width(18),
                    dimensions[i].flex(),
                    button("+","Increase "+"XYZ".charAt(i),22,()->adjust(axis,1)).width(18))
                    .align(Alignment.CENTER).flex());
        }
        updateDimensions();
        HStack options=equal(button("Hollow","One-block shell",22,()->patch("shell=1")),
                button("Solid","Filled shape",22,()->patch("shell=0")),
                button("Axis","Cycle local Y through X, Z and Y",22,()->{
                    String axis=WorkshopDraft.option(draft.get(),"axis",lastAxis);
                    patch("axis="+(axis.equals("y")?"x":axis.equals("x")?"z":"y"));
                }));
        if (narrow) body.child(adjusters).child(options);
        else body.child(Ui.row(adjusters.flex(),options.width(144)).gap(6));
    }

    private void alignment(VStack body) {
        body.child(equal(tile("grid","Grid","Snap to a grid",()->patch("grid=2")),
                tile("move","Offset","Nudge X, Y and Z",()->patch("offset=0,1,0")),
                tile("axis","Reset XYZ","Clear grid and offset",()->patch(legacy?"grid=1 offset=-":"grid=1 offset=- relative=- lock=-"))));
        if (legacy) return;
        body.child(equal(tile("air","Air anchor","Pin five blocks ahead",()->run("anchor 5")),
                tile("pin","Pin hit","Pin the targeted position",()->run("anchor")),
                tile("remove","Unpin","Release the anchor",()->run("clear")),
                tile("target","Relative","Snap relative to anchor",()->patch("relative=1"))));
        body.child(equal(button("Lock X","Keep anchor X",22,()->patch("lock=x")),
                button("Lock Y","Keep anchor Y",22,()->patch("lock=y")),
                button("Lock Z","Keep anchor Z",22,()->patch("lock=z")),
                button("Unlock","Release axis locks",22,()->patch("lock=-"))));
    }

    private void mask(String token) {
        String value=WorkshopDraft.option(draft.get(),"mask","");
        if (value.equals("-")) value="";
        if (value.split("[&|]").length>=16) {status("16 terms maximum");return;}
        patch("mask="+value+(value.isEmpty()?"":join)+(negate?"!":"")+token);
        negate=false;
    }

    private void filters(VStack body) {
        String[] tokens={"air","solid","selected","exact","offhand","replaceable","any","#logs"};
        String[] names={"Air","Solid","Selected","Exact","Offhand","Replace","Any","Logs"};
        String[] art={"air","cube","target","lock","tools","swap","grid","tag"};
        List<ButtonWidget> cells=new ArrayList<>();
        for(int i=0;i<tokens.length;i++) {
            final String token=tokens[i];
            cells.add(tile(art[i],names[i],"Add "+token+" to destination mask",()->mask(token)));
        }
        grid(body,4,cells);
        body.child(equal(button("AND","Require both terms",22,()->{join="&";status("Next term: AND");}),
                button("OR","Accept either term",22,()->{join="|";status("Next term: OR");}),
                button("NOT","Invert next term",22,()->{negate=!negate;status(negate?"Next term: NOT":"");}),
                button("Clear","Remove mask",22,()->{negate=false;join="&";patch("mask=-");})));
        body.child(equal(action("chain",narrow?"Linked":"Connected","Only the island touching the anchor",()->patch("connected=1")),
                action("grid","All","Include all islands",()->patch("connected=0")),
                action("swap","Remap","Change template materials",()->patch("remap=oak_planks>spruce_planks")),
                action("family","Variant","Choose a block family variant",()->patch("variant=stairs properties=facing:north,half:bottom"))));
    }

    private void tools(VStack body) {
        body.child(equal(button("Slot "+slot+" >","Cycle through eight presets",24,()->{slot=slot%8+1;refresh.run();}),
                action("save","Save","Store current settings",()->{if(ready())exit("save "+slot);}),
                action("load","Load","Restore saved settings",()->run("load "+slot))));
        if (!legacy) {
            body.child(equal(tile("crop","Crop","Trim low and high faces",()->patch("crop=0,0,0;0,0,0")),
                    tile("pivot",narrow?"Trim":"Trim & pivot","Trim air and pivot at the minimum corner",()->patch("trim=1 origin=min")),
                    tile("stamp","Stamp","Repeat along a vector",()->patch("repeat=3 step=5,0,0")),
                    tile("rotate","Rotate","Quarter turn around Y",()->patch("turn=1"))));
            body.child(equal(action("tools","Finish","Preview offhand tool use",()->run("finish")),
                    action("limits","Limits","Show active server limits",()->run("")),
                    action("show","Settings","Show current profile",()->run("show"))));
        }
        ButtonWidget reset=action("remove","Reset","Clear settings and anchor for this profile",()->run("reset"));
        reset.setColors(0xFF492F39,0xFF783F4A);
        if (legacy) body.child(equal(action("show","Settings","Show settings",()->run("show")),reset));
        else body.child(equal(button("Export remap","Export derived states",22,()->patch("export=1")),
                button("Original","Export original template",22,()->patch("export=0")),reset));
    }

    private void library(VStack body) {
        ButtonWidget next=button(">","Next page",22,()->{page++;refresh.run();}).enabled(false);
        Runnable find=()->{filter=search.get();page=0;refresh.run();};
        body.child(Ui.row(new TextField(search).maxLength(128).placeholder("Name or * for favorites").flex(),
                button("Find","Search local templates",22,find).width(48),
                button("<","Previous page",22,()->{page--;refresh.run();}).enabled(page>0).width(24),
                label(""+(page+1)).width(26),
                next.width(24)).gap(3).align(Alignment.CENTER));
        try {
            List<Path> files=TemplateLibrary.page(folder,filter,page,4);
            next.enabled(files.size()>4 && page<4095);
            if(files.isEmpty()) {
                body.child(Ui.column(icon("files",30),label("No matching structures"),
                        new TextWidget("Open an .nbt file or export a template").color(0xFFA2BDD0))
                        .align(Alignment.CENTER).gap(5));
            }
            for(int i=0;i<Math.min(files.size(),4);i++) {
                Path path=files.get(i);
                String name=path.getFileName().toString();
                ButtonWidget file=button(name,"Load "+name,compact?22:26,()->{if(ready()){load.accept(path);close.run();}});
                file.content(Ui.row(icon("cube",14),new TextWidget(name).ellipsis().flex()).gap(6).align(Alignment.CENTER));
                boolean favorite=TemplateLibrary.favorite(path);
                ButtonWidget star=action("star",favorite?"Unstar":"Star","Toggle local favorite",()->{
                    try {
                        TemplateLibrary.toggleFavorite(folder,path);
                        if (filter.startsWith("*") && files.size()==1 && page>0) page--;
                        refresh.run();
                    } catch(IOException failure) { status("Cannot change star"); }
                });
                star.setActive(favorite);
                body.child(Ui.row(file.flex(),star.width(76)).gap(4));
            }
        } catch(IOException | UncheckedIOException failure) {
            body.child(label("Cannot read template folder"));
        }
    }
}
