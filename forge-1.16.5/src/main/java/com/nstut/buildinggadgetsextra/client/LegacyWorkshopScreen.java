package com.nstut.buildinggadgetsextra.client;

import com.nstut.buildinggadgetsextra.common.TemplateLibrary;
import com.nstut.buildinggadgetsextra.common.planner.Geometry;
import com.mojang.blaze3d.matrix.MatrixStack;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.button.Button;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.util.text.StringTextComponent;

import java.nio.file.Path;
import java.util.List;
import java.util.Locale;

final class LegacyWorkshopScreen extends Screen {
    private int page;
    private final boolean library;
    private TextFieldWidget input;

    LegacyWorkshopScreen() { this(false,0); }
    private LegacyWorkshopScreen(boolean library,int page) {
        super(new StringTextComponent("Multitool workshop"));
        this.library=library;
        this.page=page;
    }

    private void button(int col,int row,int span,String label,Runnable action) {
        addButton(new Button(width/2-144+72*col,height/2-88+22*row,72*span-2,20,
                new StringTextComponent(label),b->action.run()));
    }

    private void run(String command) {
        if (minecraft.player!=null) minecraft.player.chat("/bge "+command);
        onClose();
    }

    @Override protected void init() {
        button(0,0,2,"Build / Exchange",()->minecraft.setScreen(new LegacyWorkshopScreen()));
        button(2,0,2,"Template library",()->minecraft.setScreen(new LegacyWorkshopScreen(true,0)));
        if(library) {
            try {
                List<Path> files=TemplateLibrary.page(ClientStructureFiles.root(),"",page,5);
                for(int i=0;i<Math.min(5,files.size());i++) {
                    Path path=files.get(i);
                    button(0,1+i,4,font.plainSubstrByWidth(path.getFileName().toString(),270),()->{
                        ClientStructureFiles.loadLibrary(path);
                        onClose();
                    });
                }
                if(page>0) button(0,6,1,"Previous",()->minecraft.setScreen(new LegacyWorkshopScreen(true,page-1)));
                if(files.size()>5 && page<4095) button(3,6,1,"Next",()->minecraft.setScreen(new LegacyWorkshopScreen(true,page+1)));
            } catch(java.io.IOException | java.io.UncheckedIOException error) {
                button(0,1,4,"Cannot read library",this::onClose);
            }
            button(1,6,1,"Open...",ClientStructureFiles::chooseLoad);
            button(2,6,1,"Save...",ClientStructureFiles::chooseSave);
            button(0,7,4,"Check server upload permission",()->run("uploads"));
            return;
        }
        input=addButton(new TextFieldWidget(font,width/2-143,height/2-65,212,18,new StringTextComponent("Options")));
        input.setMaxLength(200);
        input.setValue("size=5,3,5");
        button(3,1,1,"Apply",()->run("set "+input.getValue()));
        int i=0;
        for(Geometry.Shape shape:Geometry.Shape.values()) {
            String name=shape.name().toLowerCase(Locale.ROOT);
            button(i%4,2+i/4,1,name,()->run("set "+input.getValue()+" shape="+name));
            i++;
        }
        button(3,4,1,"Reset",()->run("reset"));
        for(int j=1;j<=4;j++) {
            final int slot=j;
            button(j-1,5,1,"Save "+j,()->run("save "+slot));
            button(j-1,6,1,"Load "+j,()->run("load "+slot));
        }
        button(0,7,4,"Show current profile settings",()->run("show"));
    }

    @Override public void render(MatrixStack matrices,int x,int y,float partialTick) {
        renderBackground(matrices);
        super.render(matrices,x,y,partialTick);
    }
}
