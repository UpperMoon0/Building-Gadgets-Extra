package com.nstut.buildinggadgetsextra.client.ui;

import com.nstut.buildinggadgetsextra.common.ExtraConstants;
import com.nstut.buildinggadgetsextra.common.MultitoolMode;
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
    private static final int INK=0xFF101923, TILE=0xFF223344, HOVER=0xFF30485C;
    private static final int ACTIVE=0xFF126257, MINT=0xFF86F5D6, WHITE=0xFFF1F7FB;
    private static final String[] TABS={"Shapes","Align","Filters","Presets","Library","Material","Find","Transform"};
    private static final String[] ICONS={"cube","move","filter","save","files","palette","target","crop"};
    private final boolean legacy;
    private final Runnable refresh,close,open,save;
    private final Consumer<String> send;
    private final Consumer<Path> load;
    private final Path folder;
    private final Signal<String> draft=Signals.of(""), search=Signals.of("");
    private final Signal<String> query=Signals.of("");
    private VStack results,materialList;
    private final Signal<String> blockSearch=Signals.of("");
    private ScrollView viewport;
    private enum FilterGroup { MATCH, AREA, OUTPUT }
    private FilterGroup group=FilterGroup.MATCH;
    private ButtonWidget and,or,not,link,all;
    private TextWidget areaHint;
    private TextWidget rule;
    private String savedMask="",savedArea="0";
    private final Map<String,ButtonWidget> shapes=new HashMap<>();
    private String filter="", join="&", notice="", lastShape="";
    private int tab,previousAction,page,widthForCards,heightForCards,slot=1;
    private boolean negate,compact,narrow,advanced;
    private MultitoolMode profile=MultitoolMode.BUILD;
    private String reviewing="",result="",request="";
    private long deadline;
    private boolean approved;
    private TextWidget summary;
    private String detail="";
    private final Map<String,IconWidget> blocks=new LinkedHashMap<>();

    public void material(String id,IconWidget icon) { blocks.putIfAbsent(id,icon); }

    // OpenUI insets button content by four on every side. Reserve the full
    // TextWidget line (9 + 2), plus the two-unit gap beneath the icon.
    private static int tileHeight(int iconSize) {
        return 8 + iconSize + 2 + 11;
    }

    private void materials(VStack body) {
        body.child(equal(button("Selected","Use gadget block",22,()->patch("palette=-")),
                button("Mix 3:1","Stone and andesite",22,()->patch("palette=stone*3,andesite*1"))));
        materialList=new VStack().gap(4);
        body.child(materialList);
        filterMaterials(blockSearch.get());
    }

    private void filterMaterials(String input) {
        materialList.clearChildren();
        String term=input.trim().toLowerCase(Locale.ROOT).replace(' ','_');
        List<ButtonWidget> choices=new ArrayList<>();
        for (Map.Entry<String,IconWidget> entry:blocks.entrySet()) {
            String id=entry.getKey();
            if (!id.contains(term)) continue;
            String name=id.substring(id.indexOf(':')+1).replace('_',' ');
            ButtonWidget b=button(name,id,tileHeight(16),()->patch("palette="+id));
            b.content(Ui.column(entry.getValue(),label(name)).gap(2).align(Alignment.CENTER).justify(Justification.CENTER));
            choices.add(b);
        }
        if (choices.isEmpty()) materialList.child(label("No matching blocks"));
        else grid(materialList,3,choices);
    }

    public void profile(MultitoolMode value) {
        profile=value;
        tab=previousAction=value==MultitoolMode.COPY_PASTE?(legacy?4:7):0;
    }

    public void start(ProfileControls.Action action) {
        switch (action) {
            case SETTINGS: tab=1; break;
            case MATERIAL: tab=5; break;
            case TARGET: tab=2; break;
            case LIBRARY: libraryTab(); break;
            case CROP: case STAMP: case ROTATE:
                tab=7;
                advanced=action!=ProfileControls.Action.ROTATE;
                patch(transformOption(action));
                break;
            default: break;
        }
    }

    private static String transformOption(ProfileControls.Action action) {
        switch (action) {
            case CROP: return "crop=0,0,0;0,0,0";
            case ROTATE: return "turn=1";
            case STAMP: return "repeat=3 step=5,0,0";
            default: throw new IllegalArgumentException(action.name());
        }
    }

    public static int panelWidth(int screen) {
        return screen>=470 ? Math.min(374,screen/2-6) : Math.min(screen-8,312);
    }

    public boolean reviewing() { return !request.isEmpty(); }
    public String draft() { return draft.get(); }
    public void libraryTab() { if (profile==MultitoolMode.COPY_PASTE) tab=4; }

    private void review(String action) {
        String value=draft.get().trim();
        if (!action.equals("preview") && !ready()) return;
        if (value.length()>200) { status("Apply first"); return; }
        try { new WorkshopOptions(value); }
        catch (IllegalArgumentException invalid) { status("Check options"); return; }
        request=UUID.randomUUID().toString().replace("-","");
        reviewing=action;
        detail="";
        result="Checking with server...";
        approved=false;
        deadline=System.nanoTime()+20000000000L;
        refresh.run();
        send.accept("review "+request+" "+action+(value.isEmpty()?"":" "+value));
    }

    public boolean response(String marker,String message) {
        if (!reviewing() || marker==null || !marker.startsWith("bge.review."+request+".")) return false;
        if (marker.endsWith(".detail")) { detail=message; return true; }
        approved=marker.endsWith(".ready") && System.nanoTime()<deadline;
        result=message;
        if (!approved) deadline=0;
        if (approved) {
            restore(draft.get());
            draft.set("");
        }
        refresh.run();
        return true;
    }

    public void tick() {
        if (!reviewing() || summary==null) return;
        long seconds=(deadline-System.nanoTime()+999999999L)/1000000000L;
        if (seconds<=0 && deadline!=0) {
            approved=false; deadline=0; result="Expired - preview again"; refresh.run();
        } else if (approved) summary.setText(result+"  /  "+seconds+"s");
    }

    private UIComponent reviewBar() {
        summary=label(result).color(approved?MINT:WHITE);
        summary.tooltip(result);
        TextWidget details=label(detail).color(0xFFB2CBE0);
        if (!detail.isEmpty()) details.tooltip(detail);
        ButtonWidget confirm=action("check",reviewing.equals("preview")?"Confirm":reviewing.equals("finish")?"Finish":reviewing.equals("undo")?"Undo":"Redo",
                "Commit this server preview",()->{
                    if (approved && System.nanoTime()<deadline) exit("accept "+request);
                });
        confirm.setColors(ACTIVE,0xFF168674);
        confirm.enabled(approved);
        return new Panel().radius(6).padding(6).colors(INK,0xFF456474).child(Ui.column(summary,details,
                equal(action("undo","Edit","Return to tool",()->{request="";refresh.run();}),
                        action("remove","Close","Leave without placing",close),confirm)).gap(5));
    }
    private TextWidget feedback;
    private final TextWidget[] dimensions=new TextWidget[3];
    private String lastSize="", lastAxis="y";

    public void restore(String stored) {
        savedMask=WorkshopDraft.option(stored,"mask",savedMask);
        savedArea=WorkshopDraft.option(stored,"connected",savedArea);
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
        blockSearch.subscribe(value -> {
            if (materialList!=null) {
                filterMaterials(value);
                if (viewport!=null) viewport.scrollTo(0);
            }
        });
        query.subscribe(value -> { if (results!=null) updateSearch(value); });
        draft.subscribe(value -> {
            String selected=WorkshopDraft.option(value,"shape",lastShape);
            updateDimensions();
            updateRule();
            shapes.forEach((key,button)->highlight(button,key.equals(selected)));
            status(value.trim().isEmpty() ? "" : "Edited");
        });
    }

    public static IconWidget icon(String id,int size) {
        return WorkshopIcons.create(ExtraConstants.MOD_ID,"textures/gui/workshop/"+id+".png",192,size);
    }

    // EditBoxWrapper truncates its own hint. Layer an OpenUI marquee over the
    // empty field instead, leaving input, selection and caret scrolling native.
    private static UIComponent input(Signal<String> value,int limit,String placeholder) {
        TextField field=new TextField(value).maxLength(limit);
        TextWidget hint=new TextWidget(placeholder) {
            @Override public boolean isVisible() {
                return super.isVisible() && field.getValue().isEmpty() && getWidth()>0;
            }
        }.color(0xFFA2B4C6).marquee();
        HStack overlay=new HStack() {
            @Override public void layout(int x,int y,int width,int height) {
                setBounds(x,y,width,height);
                field.layout(x,y,width,height);
                hint.layout(x+4,y+Math.max(0,(height-9)/2),Math.max(0,width-8),Math.min(11,height));
            }
        };
        return overlay.child(field).child(hint);
    }

    private static TextWidget label(String value) {
        return new TextWidget(value).color(WHITE).centered().marquee();
    }

    private static ButtonWidget button(String name, String tip, int height, Runnable click) {
        ButtonWidget b=new ButtonWidget(name,TILE,HOVER,WHITE).radius(5).height(height).onPress(click);
        if (!tip.isEmpty()) b.tooltip(tip);
        return b;
    }

    public static ButtonWidget action(String art, String name, String tip, Runnable click) {
        return action(art,name,tip,24,click);
    }

    private static ButtonWidget action(String art,String name,String tip,int height,Runnable click) {
        ButtonWidget b=button(name,tip,height,click);
        IconWidget image=icon(art,Math.min(14,height-8));
        TextWidget caption=label(name);
        // A fixed HStack measures each child against the entire row. Constrain
        // the caption to the remaining space only when the pair cannot fit.
        HStack row=new HStack() {
            @Override public void layout(int x,int y,int width,int height) {
                super.layout(x,y,width,height);
                if (image.getWidth()+4+caption.getWidth()>width) {
                    image.layout(x,image.getY(),image.getWidth(),image.getHeight());
                    int used=Math.min(width,image.getWidth()+4);
                    caption.layout(x+used,caption.getY(),width-used,caption.getHeight());
                }
            }
        };
        b.content(row.child(image).child(caption).gap(4).align(Alignment.CENTER).justify(Justification.CENTER));
        return b;
    }

    private void highlight(ButtonWidget b,boolean selected) {
        b.setColors(TILE,selected?ACTIVE:HOVER);
        b.setActive(selected);
    }

    private ButtonWidget tile(String art,String title,String tip,Runnable click) {
        return card(art,title,tip,compact?14:heightForCards<340?20:26,click);
    }

    static ButtonWidget card(String art,String title,String tip,int size,Runnable click) {
        ButtonWidget b=button(title,tip,tileHeight(size),click);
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
        if (!advanced && (text.startsWith("palette=") || text.startsWith("crop=") || text.startsWith("repeat=")
                || text.startsWith("remap=") || text.startsWith("variant=") || text.startsWith("offset="))) {
            advanced=true;
            refresh.run();
        }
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

    private boolean visibleTab(int i) {
        if (profile==MultitoolMode.COPY_PASTE) return legacy ? i==4 : i!=0 && i!=5;
        if (i==7) return false;
        if (i==4 || (legacy && i==2)) return false;
        return i!=5 || (!legacy && profile!=MultitoolMode.DESTRUCTION);
    }

    private void result(String term,String icon,String name,String keywords,int page,Runnable choose) {
        if (!visibleTab(page) || !(name+" "+keywords).toLowerCase(Locale.ROOT).contains(term)) return;
        results.child(action(icon,name,keywords,()->{
            tab=page;
            if (choose!=null) choose.run();
            refresh.run();
        }));
    }

    private void updateSearch(String input) {
        results.clearChildren();
        String term=input.trim().toLowerCase(Locale.ROOT);
        result(term,"cube","Shapes","dimensions size shell hollow solid axis",0,null);
        result(term,"palette","Materials","block palette mix weights inventory",5,null);
        result(term,"move","Align",legacy?"grid offset":"grid offset anchor pin lock relative",1,null);
        result(term,"filter","Match blocks","filters mask air solid non-air selected exact offhand replaceable logs any tags and or not clear",2,()->group=FilterGroup.MATCH);
        result(term,"chain","Area","filters connected anchor all islands",2,()->group=FilterGroup.AREA);
        if (profile!=MultitoolMode.DESTRUCTION)
            result(term,"swap","Output blocks","filters remap material type stairs variant",2,()->group=FilterGroup.OUTPUT);
        result(term,"save","Presets",legacy?"presets save load settings reset":"presets slots save load settings limits finish reset",3,null);
        if (profile==MultitoolMode.COPY_PASTE && !legacy)
            result(term,"stamp","Transform","crop rotate trim pivot repeat export",7,null);
        result(term,"files","Library","import upload access template export favorites",4,null);
        if (!term.isEmpty() && visibleTab(0)) for (Geometry.Shape shape:Geometry.Shape.values()) {
            String key=shape.name().toLowerCase(Locale.ROOT);
            result(term,key,"Choose "+key,"shape",0,()->chooseShape(shape));
        }
        if (results.childCount()==0) results.child(label("No matches for this tool"));
    }

    private void chooseShape(Geometry.Shape shape) {
        try { draft.set(WorkshopDraft.shape(shape,draft.get(),lastSize)); }
        catch (IllegalArgumentException error) { status(error.getMessage()); }
    }

    public UIComponent build(int width,int height) {
        if (reviewing()) return reviewBar();
        compact=height<300;
        widthForCards=width; heightForCards=height;
        narrow=width<360;
        shapes.clear();
        results=null;
        materialList=null;
        rule=null;
        areaHint=null;
        Arrays.fill(dimensions,null);
        feedback=label(notice).color(MINT);
        boolean settings=tab>=1 && tab<=3;
        if (!settings && tab!=6) previousAction=tab;
        HStack header=Ui.row(new TextWidget(ProfileControls.name(profile)).color(MINT),
                feedback.flex(),action("search","Find","Search this tool",20,()->{tab=6;query.set("");refresh.run();}).width(54),
                button("X","Close tool",18,close).width(22)).gap(4).align(Alignment.CENTER);
        HStack tabs=new HStack().gap(3);
        int[] pages=settings?new int[]{1,2,3}:new int[]{0,5,7,4};
        for (int index:pages) {
            if (!visibleTab(index)) continue;
            Runnable select=()->{tab=index;status("");refresh.run();};
            String title=TABS[index];
            ButtonWidget b=narrow?button(title,"",22,select):action(ICONS[index],title,"",select);
            b.setColors(0xFF182636,ACTIVE);
            b.setActive(index==tab);
            tabs.child(b.flex());
        }
        if (visibleTab(1)) {
            String caption=settings?"Back":"Settings";
            ButtonWidget toggle=button(caption,settings?"Return to tool actions":"Alignment, filters and presets",22,()->{
                tab=settings?previousAction:1;
                status("");
                refresh.run();
            });
            tabs.child(toggle.width(settings?34:54));
        }
        VStack body=new VStack().gap(4);
        switch(tab) {
            case 0: buildShapes(body); break;
            case 1: alignment(body); break;
            case 2: filters(body); break;
            case 3: presets(body); break;
            case 7: transform(body); break;
            case 4: library(body); break;
            case 5: materials(body); break;
            case 6:
                results=new VStack().gap(3);
                updateSearch(query.get());
                body.child(results);
                break;
            default: throw new IllegalStateException();
        }
        // Keep all eight match choices visible at GUI scale 4 in a 1920 x 1017 window.
        boolean dense=tab==2 && group==FilterGroup.MATCH && height<300;
        VStack root=Ui.column(header,tabs).gap(dense?2:compact?4:6);
        if (tab==6) root.child(input(query,48,"Search this tool"));
        if (tab==5) root.child(Ui.row(input(blockSearch,128,"Search blocks or mod ID").flex(),
                button("Clear","Clear block search",22,()->blockSearch.set("")).width(40)).gap(4));
        if (tab==2) {
            root.child(filterTabs());
            if (group==FilterGroup.MATCH) matchHeader(root);
        }
        viewport=new ScrollView(body);
        root.child(viewport.flex());
        if (tab==4) {
            root.child(equal(action("files","Open","Choose an external NBT file",()->{if(ready()) open.run();}),
                    action("save","Export","Save the current template",()->{if(ready()) save.run();}),
                    action("lock","Access","Check server upload permission",()->run("uploads"))));
        } else if (tab!=6) {
            UIComponent options=advanced?input(draft,WorkshopDraft.MAX_LENGTH,"Enter options"):button("Advanced","Edit exact values and block IDs",24,()->{advanced=true;refresh.run();});
            ButtonWidget apply=action("check","Apply","Send edited settings to the server",this::apply);
            apply.setColors(ACTIVE,0xFF168674);
            ButtonWidget more=button("Done", "Toggle exact values",24,()->{advanced=!advanced;refresh.run();});
            HStack editor=Ui.row(options.flex()).gap(4);
            if(advanced) editor.child(more.width(36));
            root.child(editor.child(button("X","Discard pending edits",24,()->{negate=false;join="&";draft.set("");updateRule();}).width(24)).child(apply.width(64)));
            if (!legacy) {
                ButtonWidget preview=action("eye","Preview","Apply edits and check cost in the world",()->review("preview"));
                preview.setColors(ACTIVE,0xFF168674);
                root.child(equal(action("undo","Undo","Review undo",()->review("undo")),
                        action("redo","Redo","Review redo",()->review("redo")),preview));
            }
        }
        return new Panel().radius(7).padding(compact?7:10).colors(INK,0xFF456474).child(root);
    }

    private void buildShapes(VStack body) {
        List<ButtonWidget> cells=new ArrayList<>();
        for (Geometry.Shape s:Geometry.Shape.values()) {
            String key=s.name().toLowerCase(Locale.ROOT);
            String title=key.substring(0,1).toUpperCase(Locale.ROOT)+key.substring(1);
            ButtonWidget b=tile(key,title,"Edit "+key+" dimensions",()->chooseShape(s));
            highlight(b,key.equals(WorkshopDraft.option(draft.get(),"shape",lastShape)));
            shapes.put(key,b);
            cells.add(b);
        }
        if (legacy) cells.add(tile("grid","Grid","Grid interval",()->patch("grid=2")));
        grid(body,widthForCards<360?4:6,cells);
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
        body.child(equal(tile("air","Air +5","Pin five blocks ahead",()->run("anchor 5")),
                tile("pin","Pin hit","Pin the targeted position",()->run("anchor")),
                tile("remove","Unpin","Release the anchor",()->run("clear")),
                tile("target","Relative","Snap relative to anchor",()->patch("relative=1"))));
        body.child(equal(button("Lock X","Keep anchor X",22,()->patch("lock=x")),
                button("Lock Y","Keep anchor Y",22,()->patch("lock=y")),
                button("Lock Z","Keep anchor Z",22,()->patch("lock=z")),
                button("Unlock","Release axis locks",22,()->patch("lock=-"))));
    }

    private void mask(String token) {
        String value=WorkshopDraft.option(draft.get(),"mask",savedMask);
        if (value.equals("-")) value="";
        if (value.split("[&|]").length>=16) {status("16 terms maximum");return;}
        patch("mask="+value+(value.isEmpty()?"":join)+(negate?"!":"")+token);
        negate=false;
        updateRule();
    }

    private HStack filterTabs() {
        HStack row=new HStack().gap(3);
        for (FilterGroup value:FilterGroup.values()) {
            if (value==FilterGroup.OUTPUT && profile==MultitoolMode.DESTRUCTION) continue;
            String title=value==FilterGroup.MATCH?"Match":value==FilterGroup.AREA?"Area":"Output";
            ButtonWidget tabButton=button(title,value==FilterGroup.MATCH?"Which existing blocks match?"
                    :value==FilterGroup.AREA?"Which connected blocks count?":"How should placed blocks change?",
                    compact?18:20,()->{group=value;refresh.run();});
            highlight(tabButton,group==value);
            row.child(tabButton.flex());
        }
        return row;
    }

    private void updateRule() {
        if (areaHint!=null) {
            boolean connected=WorkshopDraft.option(draft.get(),"connected",savedArea).equals("1");
            highlight(link,connected);
            highlight(all,!connected);
            areaHint.setText(connected?"Only the group touching the anchor":"Include separate groups");
        }
        if (rule==null) return;
        highlight(and,join.equals("&"));
        highlight(or,join.equals("|"));
        highlight(not,negate);
        String mask=WorkshopDraft.option(draft.get(),"mask",savedMask);
        rule.setText(mask.isEmpty() || mask.equals("-")?"Choose blocks to match":
                mask.replace("&"," AND ").replace("|"," OR ").replace("!","NOT ").replace("#logs","logs"));
    }

    private void matchHeader(VStack body) {
        rule=label("").color(MINT);
        int h=compact?18:20;
        and=button("AND","Require both conditions",h,()->{join="&";updateRule();});
        or=button("OR","Allow either condition",h,()->{join="|";updateRule();});
        not=button("NOT","Exclude the next condition",h,()->{negate=!negate;updateRule();});
        body.child(rule).child(equal(and,or,not,button("Clear","Remove matching rules",h,()->{
            negate=false;join="&";patch("mask=-");updateRule();
        })));
        updateRule();
    }

    private void filters(VStack body) {
        if (group==FilterGroup.AREA) {
            body.child(label("Which matches count?").color(MINT));
            link=action("chain","Connected","Keep face-connected matches from the anchor",()->patch("connected=1"));
            all=action("grid","All matches","Include separate islands",()->patch("connected=0"));
            areaHint=label("");
            body.child(equal(link,all)).child(areaHint);
            updateRule();
            return;
        }
        if (group==FilterGroup.OUTPUT) {
            body.child(label("Change placed blocks").color(MINT));
            body.child(equal(tile("swap","Remap","Edit a block substitution",()->patch("remap=oak_planks>spruce_planks")),
                    tile("family","Variant","Edit a block family and its state",()->patch("variant=stairs properties=facing:north,half:bottom"))));
            body.child(label("Edit the example before applying"));
            return;
        }
        String[] tokens={"air","solid","selected","exact","offhand","replaceable","any","#logs"};
        String[] names={"Air","Non-air","Selected","Exact state","Offhand","Replaceable","Any block","Logs"};
        String[] tips={"Empty space","Anything except air","Same block as the gadget selection",
                "Same block and properties as the gadget selection","Block held in your off hand",
                "Blocks Minecraft allows replacing","Accept any destination","Blocks in the logs tag"};
        String[] art={"air","cube","target","lock","tools","swap","grid","tag"};
        List<ButtonWidget> cells=new ArrayList<>();
        for(int i=0;i<tokens.length;i++) {
            final String token=tokens[i];
            cells.add(action(art[i],names[i],tips[i],compact?19:24,()->mask(token)));
        }
        if (compact) body.gap(2);
        grid(body,2,cells);
    }

    private void presets(VStack body) {
        body.child(equal(button("Slot "+slot+" >","Cycle through eight presets",24,()->{slot=slot%8+1;refresh.run();}),
                action("save","Save","Store current settings",()->{if(ready())exit("save "+slot);}),
                action("load","Load","Restore saved settings",()->run("load "+slot))));
        if (!legacy) {
            body.child(equal(action("tools","Finish","Preview offhand tool use",()->review("finish")),
                    action("limits","Limits","Show active server limits",()->run("")),
                    action("show","Current","Show current profile",()->run("show"))));
        }
        ButtonWidget reset=action("remove","Reset","Clear settings and anchor for this profile",()->run("reset"));
        reset.setColors(0xFF492F39,0xFF783F4A);
        if (legacy) body.child(equal(action("show","Current","Show settings",()->run("show")),reset));
        else body.child(reset);
    }

    private void transform(VStack body) {
        body.child(equal(tile("crop","Crop","Trim low and high faces",()->patch(transformOption(ProfileControls.Action.CROP))),
                    tile("pivot","Trim","Trim air and pivot at the minimum corner",()->patch("trim=1 origin=min")),
                    tile("stamp","Stamp","Repeat along a vector",()->patch(transformOption(ProfileControls.Action.STAMP))),
                    tile("rotate","Rotate","Quarter turn around Y",()->patch(transformOption(ProfileControls.Action.ROTATE)))));
        body.child(equal(button("Remapped","Export remapped block states",22,()->patch("export=1")),
                button("Original","Export original template",22,()->patch("export=0"))));
    }

    private void library(VStack body) {
        ButtonWidget next=button(">","Next page",22,()->{page++;refresh.run();}).enabled(false);
        Runnable find=()->{filter=search.get();page=0;refresh.run();};
        HStack lookup=Ui.row(input(search,128,"Name or * for favorites").flex(),
                button("Go","Search local templates",22,find).width(40)).gap(3).align(Alignment.CENTER);
        body.child(lookup);
        try {
            List<Path> files=TemplateLibrary.page(folder,filter,page,4);
            if (page>0 || files.size()>4) {
                next.enabled(files.size()>4 && page<4095);
                lookup.child(button("<","Previous page",22,()->{page--;refresh.run();}).enabled(page>0).width(24))
                        .child(label(""+(page+1)).width(26)).child(next.width(24));
            }
            if(files.isEmpty()) {
                body.child(Ui.column(icon("files",30),label("No matching structures"),
                        new TextWidget("Open an .nbt file or export a template").color(0xFFA2BDD0))
                        .align(Alignment.CENTER).gap(5));
            }
            for(int i=0;i<Math.min(files.size(),4);i++) {
                Path path=files.get(i);
                String name=path.getFileName().toString();
                ButtonWidget file=button(name,"Load "+name,compact?22:26,()->{if(ready()){load.accept(path);close.run();}});
                file.content(Ui.row(icon("cube",14),new TextWidget(name).marquee().flex()).gap(6).align(Alignment.CENTER));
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
