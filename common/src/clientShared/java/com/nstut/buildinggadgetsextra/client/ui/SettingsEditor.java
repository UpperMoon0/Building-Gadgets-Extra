package com.nstut.buildinggadgetsextra.client.ui;

import com.nstut.buildinggadgetsextra.common.planner.*;
import com.nstut.openui.api.*;
import com.nstut.openui.state.*;
import java.util.*;
import java.util.function.Consumer;
import static com.nstut.buildinggadgetsextra.client.ui.WorkshopView.*;

/** Controls stage only the option being changed. Opening a group never stages a sample. */
final class SettingsEditor {
    private final WorkshopView view;
    String transform="CROP";
    private boolean variant;

    SettingsEditor(WorkshopView view) { this.view=view; }
    private String get(String key,String fallback) { return view.option(key,fallback); }
    private void set(String key,String value) { view.change(key+"="+(value.isEmpty()?"-":value)); }

    private HStack number(String title,String value,int min,int max,Consumer<String> save) {
        int n=Integer.parseInt(value);
        return Ui.row(button("-","Decrease "+title,22,()->save.accept(""+(n-1))).enabled(n>min).width(24),
                button(title+" "+value,title.equals("Seed")?"Change the pattern without changing the weights":
                        title.equals("Weight")?"Enter a weight. A weight of 3 is three times as likely as 1.":"Enter "+title+" from "+min+" to "+max,22,()->{
                    Signal<String> entry=Signals.of(value);
                    view.pick(title,false,(list,query)->{
                        list.child(label(min+" to "+max)).child(input(entry,12,"Whole number"));
                        list.child(action("check","Done","Keep this number",()->{
                            try { save.accept(""+WorkshopOptions.bounded(entry.get().trim(),min,max)); }
                            catch (IllegalArgumentException e) {view.status("Enter "+min+" to "+max);}
                        }));
                    });
                }).flex(),
                button("+","Increase "+title,22,()->save.accept(""+(n+1))).enabled(n<max).width(24)).gap(3);
    }

    private void vector(VStack body,String title,String csv,int min,int max,Consumer<String> save) {
        body.child(heading(title));
        String[] values=csv.split(",");
        for (int i=0;i<3;i++) {
            int axis=i;
            body.child(number("XYZ".substring(i,i+1),values[i],min,max,v->{
                String[] copy=values.clone();
                copy[axis]=v;
                save.accept(String.join(",",copy));
            }));
        }
    }

    void geometry(VStack body) {
        String shape=get("shape","line");
        if (shape.equals("path") || shape.equals("bezier")) {
            boolean curve=shape.equals("bezier");
            String[] points=get("points","0,0,0;3,6,0;6,0,0").split(";");
            for (int i=0;i<points.length;i++) {
                int index=i;
                vector(body,"Point "+(i+1),points[i],-128,128,v->items("points",points,index,v,";"));
                if (points.length>(curve?3:2)) body.child(button("Remove point "+(i+1),"Delete this point",20,
                        ()->items("points",points,index,null,";")));
            }
            if (points.length<(curve?4:16)) body.child(button("Add point","Append a point",22,
                    ()->items("points",points,-1,"0,0,0",";")));
            return;
        }
        vector(body,"Size",get("size","1,1,1"),1,128,v->set("size",v));
        body.child(heading("Shell thickness (0 fills shape)"));
        body.child(number("Thickness",get("shell","0"),0,64,v->set("shell",v)));
        body.child(heading("Orientation"));
        HStack axes=new HStack().gap(4);
        for (String axis:new String[]{"x","y","z"})
            axes.child(choice("Axis "+axis.toUpperCase(Locale.ROOT),"Shape axis",get("axis","y").equals(axis),
                    ()->set("axis",axis)).flex());
        body.child(axes);
    }

    void align(VStack body,boolean legacy,Consumer<String> run) {
        body.child(number("Grid",get("grid","1"),1,128,v->set("grid",v)));
        vector(body,"Offset",get("offset","0,0,0"),-128,128,v->set("offset",v));
        body.child(action("axis","Reset XYZ","Reset grid, offset and locks",()->view.change(legacy?
                "grid=1 offset=-":"grid=1 offset=- relative=- lock=-")));
        if (legacy) return;
        body.child(heading("Anchor"));
        body.child(equal(button("Air +5","Pin five blocks ahead",22,()->run.accept("anchor 5")),
                button("Pin hit","Pin targeted position",22,()->run.accept("anchor")),
                button("Unpin","Release anchor",22,()->run.accept("clear"))));
        boolean relative=get("relative","0").equals("1");
        body.child(equal(choice("World grid","Snap to world",!relative,()->set("relative","0")),
                choice("Relative","Snap to anchor",relative,()->set("relative","1"))));
        HStack locks=new HStack().gap(3);
        String locked=get("lock","");
        for (String axis:new String[]{"x","y","z"}) {
            boolean active=locked.contains(axis);
            locks.child(choice("Lock "+axis.toUpperCase(Locale.ROOT),"Keep anchor coordinate",active,
                    ()->set("lock",active?locked.replace(axis,""):locked+axis)).flex());
        }
        body.child(locks);
    }

    void transforms(VStack body) {
        HStack tabs=new HStack().gap(3);
        for (String title:new String[]{"Crop","Trim","Stamp","Rotate"}) {
            String key=title.toUpperCase(Locale.ROOT);
            tabs.child(choice(title,"Edit "+title,transform.equals(key),()->{transform=key;view.redraw();}).flex());
        }
        body.child(tabs);
        switch(transform) {
            case "CROP":
                String[] faces=get("crop","0,0,0;0,0,0").split(";");
                vector(body,"Remove from low faces",faces[0],0,1024,v->set("crop",v+";"+faces[1]));
                vector(body,"Remove from high faces",faces[1],0,1024,v->set("crop",faces[0]+";"+v));
                body.child(button("Reset crop","Keep every face",22,()->set("crop","")));
                break;
            case "STAMP":
                body.child(number("Copies",get("repeat","1"),1,32,v->set("repeat",v)));
                vector(body,"Step between copies",get("step","1,0,0"),-128,128,v->set("step",v));
                break;
            case "ROTATE":
                body.child(heading("Turn around Y"));
                HStack turns=new HStack().gap(3);
                for (int i=0;i<4;i++) {
                    String turn=""+i;
                    turns.child(choice((90*i)+" deg","Quarter turns",get("turn","0").equals(turn),
                            ()->set("turn",turn)).flex());
                }
                body.child(turns);
                break;
            default:
                boolean trim=get("trim","0").equals("1");
                body.child(equal(choice("Keep air","Keep outer bounds",!trim,()->set("trim","0")),
                        choice("Trim air","Remove empty edges",trim,()->set("trim","1"))));
                String origin=get("origin",trim?"min":"0,0,0");
                boolean min=origin.equals("min");
                body.child(heading("Pivot"));
                body.child(equal(choice("Min corner","Use minimum corner",min,()->set("origin","min")),
                        choice("Custom","Use coordinates",!min,()->{if(min)set("origin","0,0,0");})));
                if (!min) vector(body,"Pivot coordinates",origin,-1024,1024,v->set("origin",v));
        }
        boolean export=get("export","0").equals("1");
        body.child(heading("Export block states"));
        body.child(equal(choice("Remapped","Export changed blocks",export,()->set("export","1")),
                choice("Original","Save original blocks",!export,()->set("export","0"))));
    }

    private void items(String key,String[] entries,int index,String replacement,String delimiter) {
        List<String> next=new ArrayList<>(Arrays.asList(entries));
        if (index<0) next.add(replacement);
        else if (replacement==null) next.remove(index);
        else next.set(index,replacement);
        set(key,String.join(delimiter,next));
    }
    private String[] entries(String key) {
        String value=get(key,"");
        return value.isEmpty()?new String[0]:value.split(",");
    }
    private void block(String title,Consumer<String> accept) {
        view.pick(title,true,(list,term)->view.registryChoices(list,term,false,accept));
    }
    private String name(String id) { return view.displayName(id); }

    UIComponent addBlock() {
        String[] entries=entries("palette");
        ButtonWidget add=action("palette","Add block",entries.length==16?"Remove an entry first. Limit 16.":"Search by name or ID. Adds one entry with weight 1.",()->block("Add material",
                id->items("palette",entries,-1,id+"*1",","))).enabled(entries.length<16);
        add.setColors(0xFF126257,0xFF168674);
        return Ui.row(heading("Palette "+entries.length+"/16").flex(),add.width(94)).align(com.nstut.openui.layout.Alignment.CENTER);
    }

    void palette(VStack body) {
        String[] entries=entries("palette");
        body.child(heading(entries.length==0?"Using selected block":"Higher weight means more blocks"));
        if(entries.length==0) {
            body.child(label("Add a block to override it"));
            return;
        }
        for (int i=0;i<entries.length;i++) {
            int index=i;
            String[] pair=entries[i].split("[*]");
            String weight=pair.length==2?pair[1]:"1";
            body.child(Ui.row(view.blockButton(pair[0],()->block("Replace material",
                    id->items("palette",entries,index,id+"*"+weight,","))).flex(),
                    button("Remove",entries.length==1?"Remove the last entry and use the gadget selection":"Remove "+name(pair[0])+" from this mix",22,()->items("palette",entries,index,null,",")).width(52)).gap(3));
            body.child(number("Weight",weight,1,10000,v->items("palette",entries,index,pair[0]+"*"+v,",")));
        }
        if(entries.length>1) body.child(number("Seed",get("seed","0"),Integer.MIN_VALUE,Integer.MAX_VALUE,v->set("seed",v)));
    }
    void output(VStack body) {
        body.child(equal(choice("Remap","Replace one block with another",!variant,()->{variant=false;view.redraw();}),
                choice("Variant","Choose a block family and state",variant,()->{variant=true;view.redraw();})));
        if (!variant) {
            String[] pairs=entries("remap");
            body.child(heading("Original   >   Replacement"));
            for (int i=0;i<pairs.length;i++) {
                int index=i;
                String[] pair=pairs[i].split(">");
                body.child(Ui.row(view.blockButton(pair[0],()->block("Original block",
                        id->items("remap",pairs,index,id+">"+pair[1],","))).flex(),
                        view.blockButton(pair[1],()->block("Replacement",
                                id->items("remap",pairs,index,pair[0]+">"+id,","))).flex(),
                        button("X","Remove pair",22,()->items("remap",pairs,index,null,",")).width(22)).gap(3));
            }
            body.child(action("swap","Add pair","Choose original and replacement",()->block("Original block",
                    from->block("Replace "+name(from)+" with",to->items("remap",pairs,-1,from+">"+to,","))))
                    .enabled(pairs.length<16));
            return;
        }
        body.child(heading("Block family"));
        String current=get("variant","");
        body.child(button(current.isEmpty()?"Choose variant":current.replace('_',' '),"Change variant",22,()->view.pick("Variant",false,(list,q)->{
            list.child(button("Original","Use base block",22,()->set("variant","")));
            for (String v:WorkshopDraft.VARIANTS)
                list.child(choice(v.replace('_',' '),"Use the "+v.replace('_',' ')+" variant when available",current.equals(v),()->set("variant",v)));
        })));
        body.child(heading("State overrides"));
        Map<String,String> props=new LinkedHashMap<>();
        for (String item:entries("properties")) {
            String[] kv=item.split(":");
            if (kv.length==2) props.put(kv[0],kv[1]);
        }
        for (String[] values:new String[][]{{"facing","north","east","south","west","up","down"},
                {"half","top","bottom","upper","lower"},{"type","top","bottom","single","left","right"},{"axis","x","y","z"}}) {
            String key=values[0];
            body.child(button(key+"   "+props.getOrDefault(key,"Default"),"Choose "+key,22,()->view.pick(key,false,(list,q)->{
                for (int i=0;i<values.length;i++) {
                    String value=i==0?"Default":values[i];
                    list.child(choice(value,"Set "+key+" to "+value,props.getOrDefault(key,"Default").equals(value),()->{
                        Map<String,String> copy=new LinkedHashMap<>(props);
                        if (value.equals("Default")) copy.remove(key); else copy.put(key,value);
                        List<String> next=new ArrayList<>();
                        copy.forEach((k,v)->next.add(k+":"+v));
                        set("properties",String.join(",",next));
                    }));
                }
            })));
        }
        body.child(button("Clear overrides","Restore block defaults",22,()->view.change("variant=- properties=-")));
    }
}
