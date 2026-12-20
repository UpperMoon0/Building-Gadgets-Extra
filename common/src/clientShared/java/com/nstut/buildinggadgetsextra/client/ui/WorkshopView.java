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
import java.util.function.*;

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
    private String saved="";
    private final RuleEditor rules=new RuleEditor(this);
    private final SettingsEditor settingsEditor=new SettingsEditor(this);
    private final Signal<String> pickerQuery=Signals.of("");
    private BiConsumer<VStack,String> picker;
    private String pickerTitle;
    private boolean searchable;
    private VStack matches;
    private double scroll;
    private Runnable catalog;
    private final SortedMap<String,Supplier<IconWidget>> registry=new TreeMap<>();
    private final Set<String> tags=new TreeSet<>();

    public void catalog(Runnable loader) { catalog=loader; }
    private final Map<String,String> names=new HashMap<>();
    public void register(String id,String name,Supplier<IconWidget> icon) {
        registry.put(id,icon);
        names.put(id,name);
    }
    private static String canonical(String id) {
        if (id.contains(":")) return id;
        return id.startsWith("#")?"#minecraft:"+id.substring(1):"minecraft:"+id;
    }
    String displayName(String id) {
        if (catalog!=null) { catalog.run(); catalog=null; }
        return names.getOrDefault(canonical(id),id.replace("minecraft:","").replace('_',' '));
    }
    private boolean matches(String id,String term) {
        return id.contains(term.replace(' ','_')) || displayName(id).toLowerCase(Locale.ROOT).contains(term);
    }
    public void tag(String id,String name) {
        tags.add("#"+id);
        names.put("#"+id,name);
    }

    private void populate(String text) {
        if (picker==null || matches==null) return;
        matches.clearChildren();
        picker.accept(matches,text.trim().toLowerCase(Locale.ROOT));
        if (viewport!=null) viewport.scrollTo(0);
    }

    void registryChoices(VStack list,String term,boolean includeTags,Consumer<String> accept) {
        if (catalog!=null) { catalog.run(); catalog=null; }
        String searchText=term;
        if (includeTags) choices(list,tags,"Tags",searchText,accept);
        choices(list,registry.keySet(),"Blocks",searchText,accept);
        if (list.childCount()==0) list.child(label("No matching blocks"));
    }

    private void choices(VStack list,Set<String> ids,String title,String term,Consumer<String> accept) {
        List<String> hits=new ArrayList<>();
        for (String id:ids) {
            if (!matches(id,term)) continue;
            if (displayName(id).equalsIgnoreCase(term) || id.equals(canonical(term.replace(' ','_'))) || id.equals("#minecraft:"+term.replace("#","")))
                hits.add(0,id);
            else hits.add(id);
        }
        if (hits.isEmpty()) return;
        list.child(heading(title+" ("+hits.size()+")"));
        appendPage(list,hits,0,accept);
    }

    ButtonWidget blockButton(String id,Runnable select) {
        if (catalog!=null) { catalog.run(); catalog=null; }
        String name=displayName(id);
        String key=canonical(id);
        IconWidget art=id.startsWith("#")?icon("tag",14):key.equals("minecraft:air")?icon("air",14):
                registry.containsKey(key)?registry.get(key).get():icon("cube",14);
        return button(name,key,24,select).content(Ui.row(art,label(name).flex()).gap(4).align(Alignment.CENTER));
    }

    private void appendPage(VStack list,List<String> hits,int from,Consumer<String> accept) {
        VStack page=new VStack().gap(2);
        list.child(page);
        for (int i=from;i<Math.min(from+12,hits.size());i++) {
            String id=hits.get(i);
            ButtonWidget b=blockButton(id,()->accept.accept(id));
            page.child(b);
        }
        if (hits.size()>from+12) {
            VStack more=new VStack();
            page.child(more);
            more.child(button("Show more","Next 12 results",22,()->{
                more.clearChildren();
                appendPage(more,hits,from+12,accept);
            }));
        }
    }

    void pick(String title,boolean search,BiConsumer<VStack,String> builder) {
        if (picker==null) scroll=viewport.scrollOffset();
        status("");
        matches=null;
        pickerTitle=title;
        searchable=search;
        pickerQuery.set("");
        picker=builder;
        refresh.run();
    }

    void dismissPicker() { matches=null; picker=null; status(""); }
    void redraw() { refresh.run(); }
    void change(String patch) {
        if (edit(patch)) {
            if (picker==null) scroll=viewport.scrollOffset();
            dismissPicker();
            redraw();
        }
    }
    String option(String key,String fallback) {
        String value=WorkshopDraft.option(draft.get(),key,WorkshopDraft.option(saved,key,fallback));
        return value.equals("-")?fallback:value;
    }
    static TextWidget heading(String title) { return label(title).color(MINT); }
    static ButtonWidget choice(String text,String tip,boolean selected,Runnable click) {
        ButtonWidget b=button(text,tip,22,click);
        highlight(b,selected);
        return b;
    }
    private final Map<String,ButtonWidget> shapes=new HashMap<>();
    private String filter="", notice="", lastShape="";
    private Runnable modes;
    private int beforeSearch;
    private int tab,previousAction,page,widthForCards,heightForCards,slot=1;
    private boolean compact,narrow;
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
        String palette=option("palette","");
        String mix="stone*3,andesite*1";
        body.child(equal(choice("Selected","Use gadget block",palette.isEmpty(),()->change("palette=-")),
                choice("Mix 3:1","Stone and andesite",palette.equals(mix),()->change("palette="+mix))));
        if (!palette.isEmpty()) {
            int count=palette.split(",").length;
            StringJoiner summary=new StringJoiner(", ");
            for (String entry:palette.split(",")) {
                String[] pair=entry.split("[*]");
                summary.add(displayName(pair[0])+(pair.length>1?" x "+pair[1]:""));
            }
            body.child(label(count>2?count+" weighted blocks":summary.toString()));
        }
        section(body,10,"palette","Custom palette","Add blocks and change weights");
        body.child(heading("Use one block"));
        materialList=new VStack().gap(4);
        body.child(materialList);
        filterMaterials(blockSearch.get());
    }

    private void filterMaterials(String input) {
        materialList.clearChildren();
        String term=input.trim().toLowerCase(Locale.ROOT);
        List<ButtonWidget> choices=new ArrayList<>();
        for (Map.Entry<String,IconWidget> entry:blocks.entrySet()) {
            String id=entry.getKey();
            if (!matches(id,term)) continue;
            String name=displayName(id);
            ButtonWidget b=button(name,"Use only "+name+" • "+id,tileHeight(16),()->change("palette="+id));
            highlight(b,id.equals(canonical(option("palette",""))));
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

    public void modes(Runnable action) { modes=()->{ if(pending.isEmpty()) action.run(); }; }
    public void back() {
        if (picker!=null) dismissPicker();
        else if (reviewing()) request="";
        else if (tab==6) tab=beforeSearch;
        else if (tab==1 || tab==2 || tab==3 || tab==9 || tab==10) tab=8;
        else if (tab==8) tab=previousAction;
        else { modes.run(); return; }
        redraw();
    }

    public void start(ProfileControls.Action action) {
        dismissPicker();
        request="";
        if (action==ProfileControls.Action.PRIMARY) tab=previousAction;
        switch (action) {
            case SETTINGS: tab=8; break;
            case MATERIAL: tab=5; break;
            case TARGET: group=FilterGroup.MATCH; tab=2; break;
            case LIBRARY: libraryTab(); break;
            case CROP: case STAMP: case ROTATE:
                tab=7;
                settingsEditor.transform=action.name();
                break;
            default: break;
        }
    }

    public static int panelWidth(int screen) {
        return screen>=470 ? Math.min(374,screen/2-6) : Math.min(screen-8,312);
    }

    public String request() { return request; }
    public boolean reviewing() { return !request.isEmpty(); }
    public String draft() { return draft.get(); }
    public void libraryTab() { if (profile==MultitoolMode.COPY_PASTE) tab=4; }

    private void review(String action) {
        if (!pending.isEmpty()) return;
        String value=draft.get().trim();
        if (!action.equals("preview") && !ready()) return;
        if (value.length()>200) { status("Apply first"); return; }
        try { WorkshopDraft.checked(saved,value,legacy); }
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
        if (!pending.isEmpty() && marker!=null && marker.startsWith("bge.apply."+pending+".")) {
            pending="";
            if (marker.endsWith(".saved")) {
                restore(submitted);
                if (draft.get().trim().equals(submitted)) {
                    draft.set("");
                    savedUntil=System.nanoTime()+2000000000L;
                }
                status("");
            } else status(message);
            redraw();
            return true;
        }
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
        long now=System.nanoTime();
        if (savedUntil!=0 && now>=savedUntil) { savedUntil=0; status(notice); }
        if (!pending.isEmpty() && now>=saveDeadline) { pending=""; status("Save not confirmed"); }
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
        try {
            WorkshopDraft.checked(saved+" "+stored,"",legacy);
            saved=new WorkshopOptions(saved+" "+stored).encode();
        } catch (IllegalArgumentException invalid) {
            status("Check saved settings");
            return;
        }
        lastShape=WorkshopDraft.option(saved,"shape","");
        lastSize=WorkshopDraft.option(saved,"size","");
        lastAxis=WorkshopDraft.option(saved,"axis","y");
    }

    private void updateDimensions() {
        String[] values=option("size","1,1,1").split(",",-1);
        for (int i=0;i<3;i++) if (dimensions[i]!=null)
            dimensions[i].setText("XYZ".charAt(i)+" "+(values.length==3 ? values[i] : "?"));
    }

    private void adjust(int i,int delta) {
        try {
            String[] values=option("size","1,1,1").split(",",-1);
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
        pickerQuery.subscribe(this::populate);
        query.subscribe(value -> { if (results!=null) updateSearch(value); });
        draft.subscribe(value -> {
            String selected=WorkshopDraft.option(value,"shape",lastShape);
            updateDimensions();
            shapes.forEach((key,button)->highlight(button,key.equals(selected)));
            savedUntil=0; status("");
        });
    }

    public static IconWidget icon(String id,int size) {
        return WorkshopIcons.create(ExtraConstants.MOD_ID,"textures/gui/workshop/"+id+".png",192,size);
    }

    // EditBoxWrapper truncates its own hint. Layer an OpenUI marquee over the
    // empty field instead, leaving input, selection and caret scrolling native.
    static UIComponent input(Signal<String> value,int limit,String placeholder) {
        TextField field=new TextField(value).maxLength(limit);
        field.setValue(value.get());
        TextWidget hint=new TextWidget(placeholder) {
            // The hint is decoration, including when OpenUI tests children in reverse paint order.
            public UIComponent hitTest(int x,int y) { return null; }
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

    static TextWidget label(String value) {
        return new TextWidget(value).color(WHITE).centered().marquee();
    }

    static ButtonWidget button(String name, String tip, int height, Runnable click) {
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

    private static void highlight(ButtonWidget b,boolean selected) {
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

    private String pending="", submitted="";
    private long saveDeadline,savedUntil;
    private Panel badge;
    private ButtonWidget applyButton,discardButton;

    void status(String info) {
        notice=info;
        boolean dirty=!draft.get().trim().isEmpty(), saving=!pending.isEmpty();
        boolean enabled=dirty && !saving;
        if (applyButton!=null) {
            applyButton.enabled(enabled);
            applyButton.setColors(enabled?ACTIVE:0xFF192533,enabled?0xFF168674:0xFF192533);
        }
        if (discardButton!=null) discardButton.enabled(enabled);
        if (feedback==null) return;
        if (badge==null) { feedback.setText(info); return; }
        String label=!info.isEmpty()?info:saving?"Saving...":dirty?"Unsaved":savedUntil!=0?"Saved":"";
        feedback.setText(label);
        feedback.color(!info.isEmpty()?0xFFFF9999:saving?0xFF90CCFF:dirty?0xFFFFBA63:MINT);
        int bg=label.isEmpty()?0:!info.isEmpty()?0xFF52292D:saving?0xFF203950:dirty?0xFF493119:0xFF12493C;
        badge.colors(bg,bg);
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

    private void patch(String text) { edit(text); }
    boolean edit(String text) {
        try { draft.set(WorkshopDraft.merge(draft.get(),text)); return true; }
        catch (IllegalArgumentException error) { status(error.getMessage()); return false; }
    }

    private void apply() {
        String value=draft.get().trim();
        if (value.isEmpty()) { status("Choose a setting"); return; }
        try {
            WorkshopDraft.checked(saved,value,legacy);
            if (!pending.isEmpty()) return;
            submitted=value;
            pending=UUID.randomUUID().toString().replace("-","").substring(0,12);
            saveDeadline=System.nanoTime()+10000000000L;
            status("");
            send.accept("apply "+pending+" "+value);
        } catch (IllegalArgumentException error) {
            status("Check options");
        }
    }

    static HStack equal(UIComponent... children) {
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
        if (i==9) return visibleTab(0);
        if (i==10) return visibleTab(5);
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
        result(term,"show","Raw configuration","expert syntax paste copy options",8,this::raw);
        result(term,"axis","Geometry","size axis points thickness",9,null);
        result(term,"palette","Custom palette","weights seed blocks",10,null);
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
        try {
            if (!option("shape","").equalsIgnoreCase(shape.name()) || option("points","").isEmpty())
                draft.set(WorkshopDraft.shape(shape,draft.get(),lastSize));
            if (shape==Geometry.Shape.PATH || shape==Geometry.Shape.BEZIER) {tab=9;redraw();}
        }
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
        matches=null;
        Arrays.fill(dimensions,null);
        applyButton=discardButton=null; badge=null;
        feedback=label(notice).color(MINT);
        if (picker!=null) {
            VStack root=Ui.column(Ui.row(heading(pickerTitle).flex(),
                    button("Cancel","Return without changes",22,()->{dismissPicker();redraw();}).width(52)).align(Alignment.CENTER)).gap(4);
            if (searchable) root.child(input(pickerQuery,128,"Search by name or ID"));
            matches=new VStack().gap(3);
            viewport=new ScrollView(matches);
            populate(pickerQuery.get());
            root.child(viewport.flex()).child(feedback);
            return new Panel().radius(7).padding(compact?7:10).colors(INK,0xFF456474).child(root);
        }
        boolean settings=tab>=1 && tab<=3 || tab>=8;
        if (!settings && tab!=6) previousAction=tab;
        badge=new Panel().radius(5).padding(3).colors(0,0).child(feedback);
        HStack header=Ui.row(ProfileControls.iconFor(profile),new TextWidget(ProfileControls.name(profile)).color(WHITE),
                badge.height(18).flex(),action("search","Find","Search this tool",20,()->{if(tab!=6) beforeSearch=tab;tab=6;query.set("");refresh.run();}).width(54),
                button("Close","Close tool",18,close).content(icon("remove",10)).width(22)).gap(4).align(Alignment.CENTER);
        HStack tabs=new HStack().gap(3);
        tabs.child(button("Modes","Return to range, actions and modifiers",22,modes).width(40));
        int[] pages=new int[]{0,5,7,4};
        for (int index:pages) {
            if (!visibleTab(index)) continue;
            Runnable select=()->{tab=index;status("");refresh.run();};
            String title=TABS[index];
            ButtonWidget b=width<530?button(title,"",22,select):action(ICONS[index],title,"",select);
            b.setColors(0xFF182636,ACTIVE);
            b.setActive(index==tab);
            tabs.child(b.flex());
        }
        if (visibleTab(1)) tabs.child(choice("Settings","Show all settings",settings,()->{tab=8;redraw();}).width(54));
        VStack body=new VStack().gap(4);
        switch(tab) {
            case 0: buildShapes(body); break;
            case 1: settingsEditor.align(body,legacy,this::run); break;
            case 2: filters(body); break;
            case 3: presets(body); break;
            case 8: settings(body); break;
            case 9: settingsEditor.geometry(body); break;
            case 10: settingsEditor.palette(body); break;
            case 7: settingsEditor.transforms(body); break;
            case 4: library(body); break;
            case 5: materials(body); break;
            case 6:
                results=new VStack().gap(3);
                updateSearch(query.get());
                body.child(results);
                break;
            default: throw new IllegalStateException();
        }
        VStack root=Ui.column(header,tabs).gap(compact?3:6);
        if (tab==6) root.child(Ui.row(input(query,48,"Search this tool").flex(),button("Back","Close search",22,this::back).width(38)).gap(3));
        if (tab==5) root.child(Ui.row(input(blockSearch,128,"Search blocks or mod ID").flex(),
                button("Clear","Clear block search",22,()->blockSearch.set("")).width(40)).gap(4));
        if (tab==10) root.child(settingsEditor.addBlock());
        else if (settings && tab!=8 && tab!=2) root.child(heading(tab==9?"Geometry":TABS[tab]));
        if (tab==2) root.child(filterTabs());
        viewport=new ScrollView(body).scrollTo(scroll);
        scroll=0;
        root.child(viewport.flex());
        if (tab==4 && !draft.get().trim().isEmpty()) {
            root.child(equal(discardButton=button("Discard","Discard pending edits",24,()->{draft.set("");redraw();}),
                    applyButton=action("check","Apply","Apply before using the library",this::apply)));
        } else if (tab==4) {
            root.child(equal(action("files","Open","Choose an external NBT file",()->{if(ready()) open.run();}),
                    action("save","Export","Save the current template",()->{if(ready()) save.run();}),
                    action("lock","Access","Check server upload permission",()->run("uploads"))));
        } else if (tab!=6) {
            ButtonWidget apply=applyButton=action("check","Apply","Send edits to server",this::apply);
            apply.setColors(ACTIVE,0xFF168674);
            HStack bar=new HStack().gap(2);
            if (!legacy) for (String verb:new String[]{"Undo","Redo"})
                bar.child(button(verb,"Review "+verb,24,()->review(verb.toLowerCase(Locale.ROOT)))
                        .content(icon(verb.toLowerCase(Locale.ROOT),12)).width(20));
            discardButton=button("Discard","Discard pending edits",24,()->{draft.set("");redraw();});
            bar.child(discardButton.width(46));
            bar.child(legacy?apply.flex():apply.width(56));
            if (!legacy) bar.child(action("eye","Preview","Apply edits and check cost in the world",()->review("preview")).flex());
            root.child(bar);
        }
        status(notice);
        return new Panel().radius(7).padding(compact?7:10).colors(INK,0xFF456474).child(root);
    }

    private void section(VStack body,int index,String art,String title,String hint) {
        if (visibleTab(index)) body.child(action(art,title,hint,22,()->{tab=index;redraw();}));
    }

    private void settings(VStack body) {
        body.gap(2);
        section(body,9,"axis","Geometry","Dimensions, thickness and control points");
        section(body,10,"palette","Custom palette","Block weights and seed");
        section(body,1,"move","Align","Grid, offset and anchor");
        section(body,2,"filter","Filters","Conditions, area and output");
        section(body,3,"save","Presets","Save, load or reset this profile");
        body.child(heading("Expert"));
        body.child(action("show","Raw configuration","Edit pending options as text",this::raw));
    }

    private void raw() {
        Signal<String> entry=Signals.of(draft.get());
        pick("Raw configuration",false,(body,q)->{
            TextWidget message=label("");
            Runnable validate=()->{
                try {
                    WorkshopDraft.checked(saved,entry.get(),legacy);
                    message.setText("Syntax valid  /  server checks blocks");
                } catch (IllegalArgumentException error) { message.setText(error.getMessage()); }
            };
            entry.subscribe(value->validate.run());
            validate.run();
            body.child(heading("Pending edits only"));
            body.child(input(entry,WorkshopDraft.MAX_LENGTH,"Example: grid=2 offset=0,1,0"));
            body.child(message);
            body.child(equal(button("Copy","Copy pending text",22,()->
                    net.minecraft.client.Minecraft.getInstance().keyboardHandler.setClipboard(entry.get())),
                    button("Paste","Replace text from clipboard",22,()->{
                        String text=net.minecraft.client.Minecraft.getInstance().keyboardHandler.getClipboard().trim();
                        if (text.length()>WorkshopDraft.MAX_LENGTH) message.setText("Limit is 230 characters");
                        else entry.set(text);
                    }),button("Clear","Clear this text",22,()->entry.set(""))));
            body.child(action("check","Done","Keep edits without applying",()->{
                try {
                    draft.set(WorkshopDraft.checked(saved,entry.get(),legacy));
                    dismissPicker();redraw();
                } catch (IllegalArgumentException invalid) {validate.run();}
            }));
            body.child(heading("Separate options with spaces"));
            body.child(label("grid=2 offset=0,1,0"));
            body.child(label("Use grid=- to remove a setting"));
        });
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
        if (legacy) cells.add(tile("grid","Grid","Grid interval",()->{tab=1;redraw();}));
        if (compact) body.gap(2);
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
        String shell=option("shell","0");
        HStack options=equal(choice("Hollow","One-block shell",!shell.equals("0"),()->change("shell=1")),
                choice("Solid","Filled shape",shell.equals("0"),()->change("shell=0")),
                button("Axis "+option("axis","y").toUpperCase(Locale.ROOT),"Cycle orientation",22,()->{
                    String axis=WorkshopDraft.option(draft.get(),"axis",lastAxis);
                    change("axis="+(axis.equals("y")?"x":axis.equals("x")?"z":"y"));
                }));
        if (narrow) body.child(adjusters).child(options);
        else body.child(Ui.row(adjusters.flex(),options.width(156)).gap(6));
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

    private void filters(VStack body) {
        if (group==FilterGroup.AREA) {
            boolean linked=option("connected","0").equals("1");
            body.child(heading("Which matches count?"));
            body.child(equal(choice("Connected","Only from the anchor",linked,()->change("connected=1")),
                    choice("All matches","Include separate islands",!linked,()->change("connected=0"))));
            body.child(label(linked?"Only the group touching the anchor":"Include separate groups"));
        } else if (group==FilterGroup.OUTPUT) settingsEditor.output(body);
        else rules.build(body,profile==MultitoolMode.COPY_PASTE);
    }

    private void presets(VStack body) {
        body.child(heading("Preset slot"));
        HStack slots=new HStack().gap(2);
        for (int i=1;i<=8;i++) {
            int index=i;
            slots.child(choice(""+i,"Use slot "+i,slot==i,()->{slot=index;redraw();}).flex());
        }
        body.child(slots);
        body.child(equal(
                action("save","Save","Store current settings",()->{if(ready())exit("save "+slot);}),
                action("load","Load","Restore saved settings",()->run("load "+slot))));
        if (!legacy) {
            body.child(equal(action("tools","Finish","Preview offhand tool use",()->review("finish")),
                    action("limits","Limits","Show active server limits",()->run("")),
                    action("show","Current","Show current profile",()->run("show"))));
        }
        ButtonWidget reset=action("remove","Reset defaults","Clear settings and anchor for this profile",()->{
            if (ready()) pick("Reset profile?",false,(list,q)->{
                list.child(label("Clear settings and anchor?"));
                list.child(button("Reset profile","Restore defaults",22,()->run("reset")));
            });
        });
        reset.setColors(0xFF492F39,0xFF783F4A);
        if (legacy) body.child(equal(action("show","Current","Show settings",()->run("show")),reset));
        else body.child(reset);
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
