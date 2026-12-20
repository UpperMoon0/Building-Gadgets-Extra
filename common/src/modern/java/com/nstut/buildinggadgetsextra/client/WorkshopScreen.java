package com.nstut.buildinggadgetsextra.client;

import com.nstut.buildinggadgetsextra.common.TemplateLibrary;
import com.nstut.buildinggadgetsextra.common.planner.Geometry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.io.IOException;
import java.nio.file.Path;
import java.util.*;

public final class WorkshopScreen extends Screen {
    private int page,slot=1;
    private String tab="Build",filter="";
    private EditBox field;
    private int left,top;
    private final List<String> terms=new ArrayList<>();
    private String join="&";
    private boolean negate;

    WorkshopScreen() { super(Component.literal("Multitool workshop")); }

    private Button button(int col,int row,int span,String label,Runnable action) {
        return addRenderableWidget(Button.builder(Component.literal(label), b->action.run())
                .bounds(left+col*74,top+row*22,span*74-2,20).build());
    }

    private void send(String action) {
        var connection=Minecraft.getInstance().getConnection();
        if(connection!=null) connection.sendCommand("bge "+action);
    }

    private void run(String action) { send(action); onClose(); }

    @Override protected void init() {
        left=(width-296)/2;
        top=Math.max(2,(height-196)/2);
        int col=0;
        for(String name:List.of("Build","Filters","Library","Tools")) {
            button(col++,0,1,name,()->{tab=name; rebuildWidgets();}).active=!tab.equals(name);
        }
        field=addRenderableWidget(new EditBox(font,left,top+23,220,18,Component.literal("Options")));
        field.setMaxLength(230);
        boolean library=tab.equals("Library");
        field.setHint(Component.literal(library?"Name or * for favorites":"size=7,5,7 shell=1"));
        if(library) field.setValue(filter);
        button(3,1,1,library?"Find":"Apply",()->{
            if(library) {filter=field.getValue();page=0;rebuildWidgets();}
            else if(!field.getValue().isBlank()) send("set "+field.getValue());
        });
        switch(tab) {
            case "Build" -> {
                int i=0;
                for(Geometry.Shape shape:Geometry.Shape.values()) {
                    String name=shape.name().toLowerCase(Locale.ROOT);
                    button(i%4,2+i/4,1,name,()->{
                        if (shape==Geometry.Shape.PATH || shape==Geometry.Shape.BEZIER)
                            field.setValue("shape="+name+" points=0,0,0;3,6,0;6,0,0 size=1,1,1");
                        else send("set shape="+name+" points=-");
                    });
                    i++;
                }
                button(3,4,1,"Material",()->field.setValue("palette=stone*3,andesite*1"));
                button(0,5,2,"Air anchor · 5",()->run("anchor 5"));
                button(2,5,1,"Pin hit",()->run("anchor"));
                button(3,5,1,"Unpin",()->send("clear"));
                button(0,6,2,"Grid & offset",()->field.setValue("grid=2 offset=0,1,0"));
                button(2,6,2,"Path points",()->field.setValue("shape=bezier points=0,0,0;3,6,0;6,0,0 size=1,1,1"));
            }
            case "Filters" -> {
                int i=0;
                for(String token:List.of("air","solid","selected","exact","offhand","replaceable","any","#logs")) {
                    button(i%4,2+i/4,1,token,()->{
                        if(terms.size()<12) terms.add((terms.isEmpty()?"":join)+(negate?"!":"")+token);
                        negate=false;
                        rebuildWidgets();
                    });
                    i++;
                }
                button(0,4,1,"AND",()->join="&");
                button(1,4,1,"OR",()->join="|");
                button(2,4,1,negate?"NOT ✓":"NOT",()->{negate=!negate;rebuildWidgets();});
                button(3,4,1,"Clear",()->{terms.clear();negate=false;send("set mask=-");rebuildWidgets();});
                field.setValue("mask="+(terms.isEmpty()?"any":String.join("",terms)));
                button(0,5,2,"Connected",()->send("set connected=1"));
                button(2,5,2,"All islands",()->send("set connected=0"));
                button(0,6,2,"Remap",()->field.setValue("remap=oak_stairs>spruce_stairs"));
                button(2,6,2,"Variant",()->field.setValue("variant=stairs properties=facing:north,half:bottom"));
            }
            case "Tools" -> {
                button(0,2,2,"Preset "+slot+" ›",()->{slot=slot%8+1;rebuildWidgets();});
                button(2,2,1,"Save",()->send("save "+slot));
                button(3,2,1,"Load",()->send("load "+slot));
                button(0,3,2,"Preview finishing",()->run("finish"));
                button(2,3,2,"Reset settings",()->send("reset"));
                button(0,4,2,"Crop faces",()->field.setValue("crop=0,0,0;0,0,0"));
                button(2,4,2,"Trim & pivot",()->send("set trim=1 origin=min"));
                button(0,5,2,"Stamp array",()->field.setValue("repeat=3 step=5,0,0"));
                button(2,5,2,"Rotate 90°",()->send("set turn=1"));
                button(0,6,2,"Server limits",()->run(""));
                button(2,6,2,"Show settings",()->run("show"));
            }
            case "Library" -> {
                library();
                button(0,7,4,"Check server upload permission",()->run("uploads"));
                return;
            }
        }
        button(0,7,2,"Preview undo",()->run("undo"));
        button(2,7,2,"Preview redo",()->run("redo"));
        button(0,8,2,"Preview plan",()->run("preview"));
        button(2,8,2,"Confirm preview",()->run("confirm"));
    }

    private void library() {
        try {
            List<Path> files=TemplateLibrary.page(ClientStructureFiles.root(),filter,page,4);
            for(int i=0;i<Math.min(4,files.size());i++) {
                Path path=files.get(i);
                String name=path.getFileName().toString();
                button(0,2+i,3,font.plainSubstrByWidth(name,207),()->{ClientStructureFiles.loadLibrary(path);onClose();});
                button(3,2+i,1,TemplateLibrary.favorite(path)?"Unstar":"Star",()->{
                    try {
                        TemplateLibrary.toggleFavorite(ClientStructureFiles.root(),path);
                        page=0;
                        rebuildWidgets();
                    } catch (IOException failure) {
                        field.setValue("Cannot change favorite");
                    }
                });
            }
            if(files.isEmpty()) button(0,2,4,"No matching .nbt files",()->{}).active=false;
            button(0,6,1,"‹ "+(page+1),()->{page--;rebuildWidgets();}).active=page>0;
            button(1,6,1,"Next ›",()->{page++;rebuildWidgets();}).active=files.size()>4 && page<4095;
        } catch (IOException | java.io.UncheckedIOException failure) {
            button(0,2,4,"Cannot read template folder",()->{}).active=false;
        }
        button(2,6,1,"Open…",ClientStructureFiles::chooseLoad);
        button(3,6,1,"Export…",ClientStructureFiles::chooseSave);
    }

    @Override public boolean isPauseScreen() { return false; }
}
