package com.nstut.buildinggadgetsextra.clienttest;
import com.nstut.buildinggadgetsextra.client.InlineModifiers;
import com.nstut.buildinggadgetsextra.client.MultitoolRadialScreen;
import com.nstut.buildinggadgetsextra.common.planner.LiveModifiers;
import com.nstut.buildinggadgetsextra.common.MultitoolMode;
import com.nstut.buildinggadgetsextra.item.MultitoolState;
import net.minecraft.client.Minecraft;
import com.nstut.openui.controls.TextField;
import com.nstut.openui.api.ButtonWidget;
import com.nstut.openui.api.UIComponent;
import net.minecraft.world.item.ItemStack;

/** Real inline controls, field commits, stage resets and authoritative inventory echo. */
public final class ModifierScreenRoundTrip {
    private int phase;
    private final CutPasteRoundTrip cutRoundTrip=new CutPasteRoundTrip();
    private int reportedPhase=-1, diagnosticTicks;
    private boolean preparedCapture;
    private int captureTicks;
    private MultitoolRadialScreen screen;
    private InlineModifiers panel;
    public boolean tick(ItemStack stack) {
        try {
            LiveModifiers current=MultitoolState.getLiveModifiers(stack);
            if(reportedPhase!=phase || ++diagnosticTicks>=100) {
                reportedPhase=phase; diagnosticTicks=0;
                InlineModifiers visible=screen==null?null:screen.inlineModifiers();
                System.out.println("[BGE modifier fixture] phase="+phase+" mode="+MultitoolState.getActiveMode(stack)
                        +" spacingX="+current.value(1)+" visibleProfile="+(visible==null?-1:visible.panel.profile())
                        +" screenCurrent="+(screen!=null && Minecraft.getInstance().screen==screen));
            }
            if(phase==0) {
                Minecraft.getInstance().options.pauseOnLostFocus=false;
                if(MultitoolState.getActiveMode(stack)!=com.nstut.buildinggadgetsextra.common.MultitoolMode.BUILD) return false;
                if (!com.nstut.buildinggadgetsextra.client.PreviewChecks.ready(stack,captureTicks++)) return false;

                screen=new MultitoolRadialScreen(stack);
                Minecraft.getInstance().setScreen(screen);
                if (!screen.keyPressed(new net.minecraft.client.input.KeyEvent(295,0,0)) || !(Minecraft.getInstance().screen instanceof com.nstut.buildinggadgetsextra.client.WorkshopScreen))
                    throw new IllegalStateException("F6 did not open the Multitool workshop");
                com.nstut.buildinggadgetsextra.client.WorkshopScreen workshop =
                        (com.nstut.buildinggadgetsextra.client.WorkshopScreen) Minecraft.getInstance().screen;
                new WorkshopScreenChecks(workshop).run();
                // The native Cut fixture can leave the player facing straight down
                // on the flat world's floor. Keep the air-only review above ground.
                int distance=Minecraft.getInstance().player.getXRot()>60 ? 1 : 5;
                Minecraft.getInstance().getConnection().sendCommand("bge anchor "+distance);
                workshop.resize(Minecraft.getInstance().getWindow().getGuiScaledWidth(),
                        Minecraft.getInstance().getWindow().getGuiScaledHeight());
                new WorkshopScreenChecks(workshop).preview();
                captureTicks=0;phase=40;return false;
            }
            if(phase==40) {
                var mc=Minecraft.getInstance();
                if(++captureTicks>240) throw new IllegalStateException("No live BG2 model after autosave");
                if (mc.screen instanceof com.nstut.buildinggadgetsextra.client.WorkshopScreen workshop) {
                    if (!workshop.pendingOptions().isEmpty() || captureTicks<12) return false;
                    new WorkshopScreenChecks(workshop)
                            .summaryAndBack(()->workshop.keyPressed(new net.minecraft.client.input.KeyEvent(69,18,0)));
                    if (!workshop.keyPressed(new net.minecraft.client.input.KeyEvent(256,1,0)) || mc.screen!=null)
                        throw new IllegalStateException("Esc did not exit the editor");
                    return false;
                }
                if (!com.nstut.buildinggadgetsextra.client.PreviewChecks.rendered()) return false;
                com.nstut.buildinggadgetsextra.client.PreviewChecks.useLiveModel();
                captureTicks=0; phase=45; return false;
            }
            if(phase==45) {
                if (++captureTicks>160) throw new IllegalStateException("Right-click did not place the BG2 preview");
                if (!com.nstut.buildinggadgetsextra.client.PreviewChecks.placed()) return false;
                Minecraft.getInstance().getConnection().sendCommand("bge reset");
                captureTicks=0; phase=46; return false;
            }
            if(phase==46) {
                // Wait for the native profile before checking range controls. Shapes use dimensions.
                if (com.nstut.buildinggadgetsextra.workshop.Workshop.planned(stack,"")) {
                    if (++captureTicks>160) throw new IllegalStateException("Reset did not restore native BG2 mode");
                    return false;
                }
                screen=new MultitoolRadialScreen(stack); Minecraft.getInstance().setScreen(screen); screen.openActiveProfile(); ToolSettingsPanelChecks.run(screen.uiRuntime()); screen.openActiveProfile(); panel=screen.inlineModifiers();
                if(screen.uiRuntime()==null) throw new IllegalStateException("OpenUI screen runtime was not initialized");
                if(panel==null) throw new IllegalStateException("inline Build settings missing");
                captureTicks=0; phase=8; return false;
            }
            if(phase==8) {
                if(++captureTicks<20) return false;
                capture("inline-collapsed-scale4.png");
                press(panel.panel.toggles[0]); panel.expand(0);
                edit(0,"2"); edit(1,"3"); edit(3,"-2"); phase=1; return false;
            }
            if(phase==1) {
                if(current.value(0)!=2 || current.value(1)!=3 || current.value(3)!=-2) return false;
                if(!preparedCapture) {
                    verifyDraftResize(); panel.expand(0); panel.expand(0); preparedCapture=true; captureTicks=0; return false;
                }
                if(++captureTicks<20) return false;
                capture("inline-array.png"); preparedCapture=false;
                press(panel.panel.toggles[1]); panel.expand(1);
                edit(4,"4"); edit(5,"1"); edit(6,"-1"); phase=2; return false;
            }
            if(phase==2) {
                if(current.value(4)!=4 || current.value(5)!=1 || current.value(6)!=-1) return false;
                if(!preparedCapture) { panel.expand(1); panel.expand(1); preparedCapture=true; captureTicks=0; return false; }
                if(++captureTicks<20) return false;
                capture("inline-radial.png"); preparedCapture=false;
                press(panel.panel.toggles[0]); phase=6; return false;
            }
            if(phase==6) {
                if(current.value(0)!=1) return false;
                if(current.value(8)!=2 || current.value(1)!=3 || current.value(3)!=-2) throw new IllegalStateException("Off lost Array configuration");
                press(panel.panel.toggles[0]); phase=7; return false;
            }
            if(phase==7) {
                if(current.value(0)!=2) return false;
                panel.expand(0); press(findButton(panel.panel.content(),panel.panel.expanded()==0?"Reset Array":"Reset Radial")); phase=3; return false;
            }
            if(phase==3) {
                if(current.value(0)!=1 || current.value(4)!=4) return false;
                if(current.value(5)!=1 || current.value(6)!=-1) throw new IllegalStateException("reset Array changed Radial");
                panel.expand(1); press(findButton(panel.panel.content(),panel.panel.expanded()==0?"Reset Array":"Reset Radial")); phase=4; return false;
            }
            if(phase==4) {
                if(current.enabled() || current.value(8)!=2 || current.value(9)!=2) return false;
                selectProfile(MultitoolMode.EXCHANGING); phase=20; return false;
            }
            if(phase==20) {
                if(!profileReady(stack,MultitoolMode.EXCHANGING)) return false;
                if(!panel.panel.field(1).getValue().equals(Integer.toString(current.value(1))))
                    throw new IllegalStateException("profile navigation retained the previous profile draft");
                edit(1,"7"); phase=21; return false;
            }
            if(phase==21) {
                if(current.value(1)!=7) return false;
                selectProfile(MultitoolMode.BUILD); phase=22; return false;
            }
            if(phase==22) {
                if(!profileReady(stack,MultitoolMode.BUILD)) return false;
                if(current.value(1)!=LiveModifiers.NONE.value(1) || !panel.panel.field(1).getValue().equals(Integer.toString(current.value(1))))
                    throw new IllegalStateException("exchange edit contaminated the Build profile");
                selectProfile(MultitoolMode.EXCHANGING); phase=23; return false;
            }
            if(phase==23) {
                if(!profileReady(stack,MultitoolMode.EXCHANGING)) return false;
                if(current.value(1)!=7 || !panel.panel.field(1).getValue().equals("7"))
                    throw new IllegalStateException("return navigation lost the Exchange draft");
                panel.expand(0); press(findButton(panel.panel.content(),"Reset Array")); phase=24; return false;
            }
            if(phase==24) {
                if(current.value(1)!=LiveModifiers.NONE.value(1)) return false;
                selectProfile(MultitoolMode.BUILD); phase=25; return false;
            }
            if(phase==25) {
                if(!profileReady(stack,MultitoolMode.BUILD)) return false;
                selectProfile(MultitoolMode.CUT_PASTE);phase=26;return false;
            }
            if(phase==26) {
                if(!toolProfileReady(stack,MultitoolMode.CUT_PASTE,"copy")) return false;
                capture("cut-settings.png");phase=32;return false;
            }
            if(phase==32) {
                if(Minecraft.getInstance().screen instanceof MultitoolRadialScreen) screen=(MultitoolRadialScreen)Minecraft.getInstance().screen;
                if(!cutRoundTrip.tick(button->{screen=(MultitoolRadialScreen)Minecraft.getInstance().screen;press(button);},ModifierScreenRoundTrip::captureCurrent)) return false;
                screen=(MultitoolRadialScreen)Minecraft.getInstance().screen;
                selectProfile(MultitoolMode.COPY_PASTE);phase=27;return false;
            }
            if(phase==27) {
                if(!toolProfileReady(stack,MultitoolMode.COPY_PASTE,"copy")) return false;
                press(findButton(screen.uiRuntime().root(),"Paste"));phase=28;return false;
            }
            if(phase==28) {
                if(!com.direwolf20.buildinggadgets2.util.GadgetNBT.getMode(stack).getId().getPath().equals("paste")) return false;
                press(findButton(screen.uiRuntime().root(),"Replace blocks: Off"));
                screen.onClose();
                phase=51;return false;
            }
            if(phase==51) {
                if(!com.direwolf20.buildinggadgets2.util.GadgetNBT.getPasteReplace(stack)) return false;
                screen=new MultitoolRadialScreen(stack);
                Minecraft.getInstance().setScreen(screen);
                screen.openActiveProfile();
                if(findButton(screen.uiRuntime().root(),"Replace blocks: On")==null)
                    throw new IllegalStateException("Menu lost Paste Replace after closing");
                var increase=findButton(screen.toolSettings().content(),"+");
                increase.requestFocus();
                renderFrame();
                capture("paste-replace.png");
                screen.toolSettings().field(0).setValue("2");
                press(increase);
                phase=29;return false;
            }
            if(phase==29) {
                if(com.direwolf20.buildinggadgets2.util.GadgetNBT.getRelativePaste(stack).getX()!=3) return false;
                press(findButton(screen.uiRuntime().root(),"Crop"));
                com.nstut.buildinggadgetsextra.client.WorkshopScreen workshop =
                        (com.nstut.buildinggadgetsextra.client.WorkshopScreen) Minecraft.getInstance().screen;
                new WorkshopScreenChecks(workshop).templates();
                screen=new MultitoolRadialScreen(stack);
                Minecraft.getInstance().setScreen(screen);
                screen.openActiveProfile();
                var reset=findButton(screen.toolSettings().content(),"Reset offset");
                reset.requestFocus();
                renderFrame();
                capture("paste-settings.png");
                press(reset);
                press(findButton(screen.uiRuntime().root(),"Copy"));phase=30;return false;
            }
            if(phase==30) {
                if(com.direwolf20.buildinggadgets2.util.GadgetNBT.getRelativePaste(stack).getX()!=0 || !com.direwolf20.buildinggadgets2.util.GadgetNBT.getMode(stack).getId().getPath().equals("copy")) return false;
                selectProfile(MultitoolMode.BUILD);phase=31;return false;
            }
            if(phase==31) {
                if(!profileReady(stack,MultitoolMode.BUILD)) return false;
                Minecraft.getInstance().setScreen(null); phase=5;
            }
            return true;
        } catch(RuntimeException failure) { throw new IllegalStateException("inline editor fixture phase="+phase,failure); }
    }
    private boolean toolProfileReady(ItemStack stack,MultitoolMode mode,String kind) {
        if(MultitoolState.getActiveMode(stack)!=mode || !(Minecraft.getInstance().screen instanceof MultitoolRadialScreen)) return false;
        screen=(MultitoolRadialScreen)Minecraft.getInstance().screen;panel=screen.inlineModifiers();
        return screen.toolSettings()!=null && screen.toolSettings().kind().equals(kind);
    }
    private boolean profileReady(ItemStack stack,MultitoolMode mode) {
        if(MultitoolState.getActiveMode(stack)!=mode) return false;
        // ProfileSyncMixin deliberately replaces the screen after the server echo.
        // Continue driving the visible screen rather than the retired fixture reference.
        if(!(Minecraft.getInstance().screen instanceof MultitoolRadialScreen)) return false;
        screen=(MultitoolRadialScreen)Minecraft.getInstance().screen;
        panel=screen.inlineModifiers();
        return panel!=null && panel.panel.profile()==mode.ordinal();
    }
    private void selectProfile(MultitoolMode mode) {
        if(panel!=null) panel.tick(); // Consume the authoritative acknowledgement before Back navigation.
        press(findButton(screen.uiRuntime().root(),"Tools"));
        double angle=-Math.PI/2+mode.ordinal()*(Math.PI*2/MultitoolMode.values().length);
        double x=screen.menuCenterX()+Math.cos(angle)*68, y=screen.menuCenterY()+Math.sin(angle)*68;
        if(!screen.mouseClicked(new net.minecraft.client.input.MouseButtonEvent(x,y,new net.minecraft.client.input.MouseButtonInfo(0,0)),false)) throw new IllegalStateException("general profile wheel unreachable");
        screen.mouseReleased(new net.minecraft.client.input.MouseButtonEvent(x,y,new net.minecraft.client.input.MouseButtonInfo(0,0)));
        if(screen.inlineModifiers()!=null) throw new IllegalStateException("profile controls exposed before server sync");
        screen.resize(screen.width,screen.height);
        if(screen.inlineModifiers()!=null) throw new IllegalStateException("resize exposed controls before profile sync");
    }
    private void verifyDraftResize() {
        TextField input=panel.panel.field(1);
        input.setValue("abc");
        if(panel.flush()) throw new IllegalStateException("nonnumeric draft silently accepted");
        input.setValue("-");
        if(panel.flush()) throw new IllegalStateException("invalid draft accepted");
        int w=screen.width,h=screen.height;
        screen.resize(320,240); panel=screen.inlineModifiers();
        verifyVisibleControlsAfterResize();
        if(!panel.panel.field(1).getValue().equals("-")) throw new IllegalStateException("resize lost numeric draft");
        screen.resize(w,h); panel=screen.inlineModifiers();
        verifyVisibleControlsAfterResize();
        panel.panel.field(1).setValue("3");
        if(!panel.flush()) throw new IllegalStateException("valid draft rejected after resize");
    }
    private void verifyVisibleControlsAfterResize() {
        if(findButton(screen.uiRuntime().root(),"Reset Array")==null)
            throw new IllegalStateException("resize disposed the visible modifier tree");
        if(!containsRangeSlider(screen.uiRuntime().root()))
            throw new IllegalStateException("resize disposed the visible range controls");
        if(!containsComponent(screen.uiRuntime().root(),panel.panel.field(1)))
            throw new IllegalStateException("resize detached the retained text field");
    }
    private boolean containsRangeSlider(UIComponent root) {
        if(root instanceof com.nstut.openui.controls.Slider) return true;
        for(UIComponent child:root.children()) if(containsRangeSlider(child)) return true;
        return false;
    }
    private boolean containsComponent(UIComponent root,UIComponent target) {
        if(root==target) return true;
        for(UIComponent child:root.children()) if(containsComponent(child,target)) return true;
        return false;
    }
    private void edit(int index,String value) {
        TextField input=panel.panel.field(index); panel.revealField(index); input.requestFocus(); panel.tick(); input.setValue(value);
        screen.keyPressed(new net.minecraft.client.input.KeyEvent(257,0,0));
        input.clearFocus();
        if(!panel.flush()) throw new IllegalStateException("valid numeric input rejected");
    }
    private ButtonWidget findButton(UIComponent root,String label) {
        if(root instanceof ButtonWidget button && button.getLabel().getString().equals(label)) return button;
        for(UIComponent child:root.children()) { ButtonWidget found=findButton(child,label); if(found!=null) return found; }
        return null;
    }
    private void press(ButtonWidget button) {
        if(button==null) throw new IllegalStateException("missing OpenUI control");
        button.requestFocus(); renderFrame();
        double x=button.getX()+button.getWidth()/2.0, y=button.getY()+button.getHeight()/2.0;
        if(!screen.mouseClicked(new net.minecraft.client.input.MouseButtonEvent(x,y,new net.minecraft.client.input.MouseButtonInfo(0,0)),false)) throw new IllegalStateException("OpenUI button unreachable: "+button.getLabel().getString());
        screen.mouseReleased(new net.minecraft.client.input.MouseButtonEvent(x,y,new net.minecraft.client.input.MouseButtonInfo(0,0)));
    }
    private void renderFrame() {
        screen.uiRuntime().root().layoutTree(Minecraft.getInstance().font,0,0,screen.width,screen.height);
    }
    public static void captureCurrent(String name) {
        ModifierScreenRoundTrip fixture=new ModifierScreenRoundTrip();
        fixture.screen=(MultitoolRadialScreen)Minecraft.getInstance().screen;
        fixture.capture(name);
    }
    private void capture(String name) { renderFrame(); }
}
