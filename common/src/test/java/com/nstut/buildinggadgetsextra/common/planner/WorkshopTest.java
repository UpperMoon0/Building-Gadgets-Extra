package com.nstut.buildinggadgetsextra.common.planner;

import com.nstut.buildinggadgetsextra.common.TemplateLibrary;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import java.nio.file.*;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;

class WorkshopTest {
    @Test void compactPaletteAndRuleEditsPreserveMeaningAndReportOversize() {
        String palette="palette="+String.join(",",Collections.nCopies(16,"minecraft:oak_planks*1"));
        String compact=WorkshopDraft.compactEdit(palette);
        assertEquals("palette="+String.join(",",Collections.nCopies(16,"oak_planks")),WorkshopDraft.checked("",compact,false));
        assertEquals("palette=stone*10,mod:ore",WorkshopDraft.compactEdit("palette=minecraft:stone*10,mod:ore*1"));
        assertEquals("remap=stone>mod:rock",WorkshopDraft.compactEdit("remap=minecraft:stone>mod:rock"));
        assertEquals("mask=!#logs|minecraft:air&stone",WorkshopDraft.compactEdit("mask=!#minecraft:logs|minecraft:air&minecraft:stone"));
        assertTrue(assertThrows(IllegalArgumentException.class,()->WorkshopDraft.merge("",palette)).getMessage().contains("Shorten palette"));
        assertTrue(assertThrows(IllegalArgumentException.class,()->WorkshopDraft.merge(compact,"remap="+compact.substring(8))).getMessage().contains("autosave"));
    }

    @Test void editConditionsPreservesAlternativeGroupsAndExclusions() {
        ConditionRules rules=new ConditionRules("air|!#logs&solid|state:half=top");
        assertTrue(rules.mixed());
        rules.replace(1,"stone");
        assertEquals("air|!stone&solid|state:half=top",rules.encode());
        rules.remove(1);
        assertEquals("air|solid|state:half=top",rules.encode());
        assertTrue(rules.any());
        assertEquals("",rules.warning());
        rules.join(false);
        assertFalse(rules.warning().isEmpty());
        rules.invert(1);
        assertEquals("",rules.warning());
        rules.remove(0);
        rules.remove(0);
        rules.remove(0);
        assertEquals("-",rules.encode());
        assertFalse(rules.mixed());
        assertFalse(new ConditionRules("state:half=top&state:half=bottom").warning().isEmpty());
        assertThrows(IllegalArgumentException.class,()->new ConditionRules(String.join("|",Collections.nCopies(17,"air"))));
    }

    @Test void rawEditsCheckEffectiveOptionsAndKeepExplicitResets() {
        assertEquals("mask=- grid=2",WorkshopDraft.checked("v1 mask=air","mask=- grid=2",false));
        assertEquals("shell=64",WorkshopDraft.checked("size=1,1,1","shell=64",true));
        assertThrows(IllegalArgumentException.class,()->WorkshopDraft.checked("","mask=air",true));
        for (String invalid:Arrays.asList("mask=air|","mask=state:half=","shell=65","size=0,1,1","axis=q",
                "variant=missing","properties=type:double","remap=stone>","palette=stone*0","shape=bezier","seed=2147483648"))
            assertThrows(IllegalArgumentException.class,()->WorkshopDraft.checked("",invalid,false),invalid);
    }

    private List<PlanPos> generate(String options) {
        return new WorkshopOptions(options).geometry(65536);
    }

    @Test void workshopTilesComposeValidEditsWithoutLosingRemovalsOrStateFilters() {
        String draft="grid=3 mask=state:half=top palette=-";
        for (Geometry.Shape shape:Geometry.Shape.values()) {
            String clicked=WorkshopDraft.shape(shape,draft);
            assertEquals("3",WorkshopDraft.option(clicked,"grid",""));
            assertEquals("state:half=top",WorkshopDraft.option(clicked,"mask",""));
            assertTrue(clicked.contains("palette=-"));
            assertFalse(generate(clicked).isEmpty());
        }
        assertFalse(WorkshopDraft.shape(Geometry.Shape.CONE,"","7,5,7").contains("size="));
        String edited=WorkshopDraft.merge("size=1,1,1 shell=0","size=7,3,7 shell=1");
        assertEquals("size=7,3,7 shell=1",edited);
        assertThrows(IllegalArgumentException.class,()->WorkshopDraft.merge("size=", "axis=y"));
        assertThrows(IllegalArgumentException.class,()->WorkshopDraft.merge(
                "mask="+String.join("",Collections.nCopies(226,"x")), "axis=y"));
        assertEquals("-",WorkshopDraft.option(WorkshopDraft.shape(Geometry.Shape.LINE,
                "points=0,0,0;3,0,0;6,1,0"),"points",""));
    }

    @Test void filledAndShellsRespectSymmetryAndAxes() {
        for(String shape:Arrays.asList("ellipse","ellipsoid","cone","pyramid","cylinder")) {
            for(int size=1;size<=10;size++) {
                String spec="shape="+shape+" size="+size+","+size+","+size;
                List<PlanPos> filled=generate(spec);
                Set<PlanPos> unique=new HashSet<>(filled);
                assertFalse(unique.isEmpty());
                assertEquals(filled.size(),unique.size());
                assertTrue(unique.containsAll(generate(spec+" shell=1")));
                for(PlanPos p:unique) assertTrue(unique.contains(new PlanPos(size-1-p.x(),p.y(),size-1-p.z())));
            }
        }
        assertEquals(9,generate("shape=ramp size=3,3,3 shell=1").size());
        assertEquals(18,generate("shape=ramp size=3,3,3").size());
        assertEquals(15,generate("shape=wall size=3,3,3").size());
        assertTrue(generate("shape=cylinder size=1,7,1 axis=x").contains(new PlanPos(6,0,0)));
        assertFalse(generate("shape=ellipsoid size=7,7,7 shell=1").contains(new PlanPos(3,3,3)));
    }

    @Test void curvesAreConnectedEvenAtSharpTurnsAndLoops() {
        for(String spec:Arrays.asList("shape=line size=7,3,4","shape=arc size=9,1,4",
                "shape=path points=0,0,0;0,8,0;-4,8,0;0,0,0",
                "shape=bezier points=0,0,0;5,5,0;0,0,0",
                "shape=bezier points=0,0,0;-4,2,3;2,7,4;1,-3,-5",
                "shape=path points=0,0,0;0,0,0","shape=path size=2,4,1 points=0,0,0;3,0,0")) {
            List<PlanPos> path=generate(spec);
            assertEquals(path,generate(spec));
            Set<PlanPos> unseen=new HashSet<>(path);
            assertEquals(path.size(),unseen.size());
            Queue<PlanPos> q=new ArrayDeque<>();
            q.add(path.get(0));
            unseen.remove(path.get(0));
            while(!q.isEmpty()) {
                PlanPos p=q.remove();
                for(MirrorAxis axis:MirrorAxis.values()) for(int d:new int[]{-1,1}) {
                    PlanPos next=p.withCoordinate(axis,p.coordinate(axis)+d);
                    if(unseen.remove(next)) q.add(next);
                }
            }
            assertTrue(unseen.isEmpty(),spec);
        }
    }

    @Test void settingsRoundTripAndBudgets() {
        assertEquals(Collections.singletonList(PlanPos.ZERO),generate(""));
        WorkshopOptions opts=new WorkshopOptions("size=2,3,4 shape=ellipse shell=1 shell=-");
        assertEquals("v1 shape=ellipse size=2,3,4",opts.encode());
        assertEquals(opts.geometry(100),generate(opts.encode()));
        for(String spec:Arrays.asList("v2","owner=1","shape=path","shape=bezier points=0,0,0;1,1,1",
                "size=0,1,1","size=1,2,2147483647","shell=-2","shape=ellipsoid size=128,128,128",
                "shape=line points=-2147483648,0,0;1,2,3","shape=path points="+String.join(";",Collections.nCopies(17,"0,0,0"))))
            assertThrows(IllegalArgumentException.class,()->generate(spec),spec);
        assertThrows(IllegalArgumentException.class,()->new WorkshopOptions("size=5,1,1").geometry(4));
        assertEquals(5,new WorkshopOptions("size=5,1,1").geometry(5).size());
        assertEquals(-8,Geometry.snap(-7,0,4));
        assertEquals(-3,Geometry.snap(-4,1,4));
        assertEquals(0,Geometry.snap(-2,0,4));
        assertThrows(ArithmeticException.class,()->Geometry.snap(Integer.MAX_VALUE,0,4));
        assertThrows(IllegalArgumentException.class,()->Geometry.snap(1,0,0));
    }

    @Test void rejectInvalidDefaultsBeforePreview() {
        for(String text:Arrays.asList("crop=1,2,3","crop=1,2,3;-1,0,0","origin=0,0,1025",
                "grid=0","step=0,0,129","offset=500,0,0","turn=-1","repeat=33","connected=2",
                "trim=4","relative=-1","lock=w","export=no"))
            assertThrows(IllegalArgumentException.class,()->new WorkshopOptions(text),text);
        new WorkshopOptions("shape=wall offset=-128,0,128 grid=128").requireLegacyOptions();
        assertThrows(IllegalArgumentException.class,()->new WorkshopOptions("palette=stone").requireLegacyOptions());
        new WorkshopOptions("crop=0,0,0;0,0,1024 origin=min turn=3 repeat=32 connected=1 trim=0").encode();
    }

    @Test void airAndMaterialChoicesAreStableAcrossDedupAndReordering() {
        WorkshopOptions.Palette<String> p=new WorkshopOptions.Palette<>();
        assertEquals("default",p.at(0,0,0,0,"default"));
        p.add("air",1);
        p.add("stone",3);
        int gaps=0;
        for(int x=-500;x<500;x++) {
            String state=p.at(17,x,0,-5,null);
            if ("air".equals(state)) gaps++;
            p.at(42,-x,9,1,null);
            assertEquals(state,p.at(17,x,0,-5,null));
        }
        assertTrue(gaps>200 && gaps<300);
        assertThrows(IllegalArgumentException.class,()->p.add("water",0));
        assertThrows(IllegalArgumentException.class,()->p.add("water",Integer.MAX_VALUE));
        for(int i=2;i<16;i++) p.add("oak",10000);
        assertThrows(IllegalArgumentException.class,()->p.add("stone",1));
    }

    @Test void libraryBoundsAndTraversal(@TempDir Path dir) throws Exception {
        Path root=Files.createDirectory(dir.resolve("templates"));
        for(int i=0;i<7;i++) Files.createFile(root.resolve("Tower"+i+".nbt"));
        Files.createFile(root.resolve("ignore.txt"));
        Files.createDirectory(root.resolve("fake.nbt"));
        Path outside=Files.createFile(dir.resolve("escape.nbt"));
        assertEquals(5,TemplateLibrary.page(root,"tower",0,4).size());
        assertEquals(Arrays.asList(root.resolve("Tower4.nbt"),root.resolve("Tower5.nbt"),root.resolve("Tower6.nbt")),
                TemplateLibrary.page(root,"",1,4));
        Path star=root.resolve("Tower5.nbt");
        TemplateLibrary.toggleFavorite(root,star);
        assertEquals(Collections.singletonList(star),TemplateLibrary.page(root,"*tower",0,4));
        TemplateLibrary.toggleFavorite(root,star);
        assertTrue(TemplateLibrary.page(root,"*",0,4).isEmpty());
        assertThrows(java.io.IOException.class,()->TemplateLibrary.toggleFavorite(root,outside));
        Path marker=Files.write(root.resolve("Tower5.nbt.bge-favorite"),new byte[]{42});
        assertThrows(java.io.IOException.class,()->TemplateLibrary.toggleFavorite(root,star));
        assertEquals(1,Files.size(marker));
        assertEquals(1,TemplateLibrary.page(root,"Tower1",0,4).size());
        assertEquals(root.resolve("Tower0.nbt"),TemplateLibrary.checked(root,root.resolve("Tower0.nbt")));
        assertThrows(java.io.IOException.class,()->TemplateLibrary.checked(root,outside));
        assertThrows(java.io.IOException.class,()->TemplateLibrary.checked(root,root.resolve("../escape.nbt")));
        assertThrows(IllegalArgumentException.class,()->TemplateLibrary.page(root,"",-1,4));
    }
}
