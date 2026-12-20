package com.nstut.buildinggadgetsextra.client;

import com.direwolf20.buildinggadgets.client.screen.components.GuiIconActionable;
import com.direwolf20.buildinggadgets.client.screen.MaterialListGUI;
import com.direwolf20.buildinggadgets.common.items.*;
import com.direwolf20.buildinggadgets.common.items.modes.BuildingModes;
import com.direwolf20.buildinggadgets.common.items.modes.ExchangingModes;
import com.direwolf20.buildinggadgets.common.util.GadgetUtils;
import com.nstut.buildinggadgetsextra.common.ExtraConstants;
import com.nstut.buildinggadgetsextra.client.ui.ProfileControls.Status;
import com.nstut.buildinggadgetsextra.common.MultitoolMenuState;
import com.nstut.buildinggadgetsextra.common.MultitoolMode;
import com.nstut.buildinggadgetsextra.common.RadialButtonPolicy;
import com.nstut.buildinggadgetsextra.item.MultitoolState;
import com.nstut.buildinggadgetsextra.item.BuildersMultitool;
import com.nstut.buildinggadgetsextra.network.CutSelectionPacket;
import com.nstut.buildinggadgetsextra.network.ExtraNetwork;
import com.nstut.buildinggadgetsextra.network.LegacyMultitoolPacket;
import com.nstut.buildinggadgetsextra.network.MirrorPacket;
import net.minecraft.client.Minecraft;
import net.minecraft.item.ItemStack;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.util.text.TranslationTextComponent;


import java.util.ArrayList;
import java.util.List;
import java.util.function.BooleanSupplier;

public final class LegacyMultitoolScreen extends com.nstut.openui.minecraft.UiScreen {
    private static MultitoolMenuState.Page rememberedPage = MultitoolMenuState.Page.GENERAL;
    private ItemStack stack;
    private String cutSnapshot="";
    private boolean refreshingCut;
    private String cutSnapshot() {
        ItemStack held=authoritativeStack();
        return held.getOrCreateTag().getBoolean("cutBufferActive")+":"+GadgetCopyPaste.getSelectedRegion(held).map(r->r.getMin()+":"+r.getMax()).orElse("");
    }
    private com.nstut.buildinggadgetsextra.common.ProfileSettingsLayout settingsLayout;
    private InlineModifiers inlineModifiers;
    private com.nstut.buildinggadgetsextra.client.ui.ToolSettingsPanel toolSettings;
    private MultitoolMode settingsProfile;
    public com.nstut.buildinggadgetsextra.client.ui.ToolSettingsPanel toolSettings() { return toolSettings; }
    private final com.nstut.buildinggadgetsextra.client.ui.ProfileControls profileControls=new com.nstut.buildinggadgetsextra.client.ui.ProfileControls();
    private com.nstut.openui.api.UIComponent profileRange;

    public int menuCenterX() { return settingsLayout == null || backButton==null ? width / 2 : backButton.getX()+backButton.getWidth()/2; }
    public int menuCenterY() { return settingsLayout == null || backButton==null ? height / 2 : backButton.getY()+backButton.getHeight()/2; }
    public InlineModifiers inlineModifiers() { return inlineModifiers; }
    public LegacyMultitoolScreen settingsPage() {
        profileControls.revealSettings();
        navigation.openTool(MultitoolState.getActiveMode(stack));
        return this;
    }

    public void openActiveProfile() {
        navigation.openTool(MultitoolState.getActiveMode(stack));
        rebuildSettings();
    }
    private ItemStack authoritativeStack() {
        return minecraft.player == null ? stack : AbstractGadget.getGadget(minecraft.player);
    }
    private void addContext(net.minecraft.client.gui.widget.Widget widget) {
        if(widget!=null) addButton(widget);
    }
    private void closeNow() { super.onClose(); }
    @Override public void onClose() {
        if(toolSettings!=null && !toolSettings.flush()) return;
        if(inlineModifiers != null) inlineModifiers.navigate(this::closeNow, true); else closeNow();
    }
    private final MultitoolMenuState navigation;
    private int selectedAction;

    public LegacyMultitoolScreen(ItemStack stack) {
        super(new TranslationTextComponent("buildinggadgetsextra.multitool.menu"));
        this.stack = stack;
        this.navigation = new MultitoolMenuState(MultitoolState.getActiveMode(stack));
        if (rememberedPage == MultitoolMenuState.Page.SUBMENU) navigation.openTool(MultitoolState.getActiveMode(stack));
        selectedAction = MultitoolState.getProfile(stack, selectedTool());
    }

    @Override protected void init() { populateContextButtons(); super.init(); }

    @Override public void tick() {
        if (minecraft.player == null) return;
        ItemStack held = AbstractGadget.getGadget(minecraft.player);
        if (!held.isEmpty()) this.stack = held;
        if(inlineModifiers != null) inlineModifiers.tick(); profileControls.tick();
        if(settingsLayout!=null && selectedTool()==MultitoolMode.CUT_PASTE
                && MultitoolState.getActiveMode(held)==selectedTool() && !cutSnapshot.equals(cutSnapshot())) {
            refreshingCut=true;
            try { rebuildSettings(); } finally { refreshingCut=false; }
        }
    }

    private void rebuildSettings() { populateContextButtons(); rebuildUI(); }
    private void populateContextButtons() {
        com.nstut.buildinggadgetsextra.client.ui.ToolSettingsPanel previousSettings=toolSettings;
        MultitoolMode previousProfile=settingsProfile;
        boolean sameCutState=cutSnapshot.equals(cutSnapshot());
        toolSettings=null;settingsProfile=selectedTool();
        profileControls.clear(); profileRange=null;

        InlineModifiers previous = inlineModifiers;
        buttons.clear(); children.clear();
        inlineModifiers = null; settingsLayout = null;
        if (navigation.page() == MultitoolMenuState.Page.SUBMENU) {
            settingsLayout = new com.nstut.buildinggadgetsextra.common.ProfileSettingsLayout(width,height);
        }
        if (navigation.page() != MultitoolMenuState.Page.SUBMENU) return;
        int[] left = {height / 2 - 104}, right = {height / 2 - 104};
        MultitoolMode tool = selectedTool();
        if (tool == MultitoolMode.DESTRUCTION) {
            toolSettings=createToolSettings("destruction");
            if(previousProfile==settingsProfile && !refreshingCut && (settingsProfile!=MultitoolMode.CUT_PASTE || sameCutState)) toolSettings.restoreFrom(previousSettings);
            setting(false,right,"anchor","buildinggadgets.radialmenu.anchor",false,()->false,LegacyMultitoolPacket.ANCHOR);
            setting(false,right,"raytrace_fluid","buildinggadgets.radialmenu.raytrace_fluid",true,()->AbstractGadget.shouldRayTraceFluid(stack),LegacyMultitoolPacket.RAYTRACE);
            setting(false,right,"undo","buildinggadgets.radialmenu.undo",false,()->false,LegacyMultitoolPacket.UNDO);
            setting(false,right,"fuzzy","buildinggadgets.screen.overlay",true,()->GadgetDestruction.getOverlay(stack),LegacyMultitoolPacket.DESTROY_OVERLAY);
            setting(false,right,"raytrace_fluid","buildinggadgets.screen.fluidonly",true,()->GadgetDestruction.getIsFluidOnly(stack),LegacyMultitoolPacket.FLUID_ONLY);
            return;
        }
        setting(false, right, "raytrace_fluid", "buildinggadgets.radialmenu.raytrace_fluid", true,
                () -> AbstractGadget.shouldRayTraceFluid(stack), LegacyMultitoolPacket.RAYTRACE);
        setting(true, left, "anchor", "buildinggadgets.radialmenu.anchor", false, () -> false, LegacyMultitoolPacket.ANCHOR);
        if (tool != MultitoolMode.EXCHANGING) {
            setting(true, left, "undo", "buildinggadgets.radialmenu.undo", false, () -> false, LegacyMultitoolPacket.UNDO);
        }

        if (tool == MultitoolMode.BUILD) {
            setting(true, left, "rotate", "buildinggadgets.radialmenu.rotate", false,
                    () -> false, LegacyMultitoolPacket.ROTATE);
            setting(true, left, "mirror", "buildinggadgets.radialmenu.mirror", false,
                    () -> false, LegacyMultitoolPacket.MIRROR);
            setting(false, right, "fuzzy", "buildinggadgets.radialmenu.fuzzy", true,
                    () -> AbstractGadget.getFuzzy(stack), LegacyMultitoolPacket.FUZZY);
            setting(false, right, "connected_area", "buildinggadgets.radialmenu.connected_surface", true,
                    () -> AbstractGadget.getConnectedArea(stack), LegacyMultitoolPacket.CONNECTED);
            setting(false, right, "building_place_atop", "buildinggadgets.radialmenu.place_on_top", true,
                    () -> GadgetBuilding.shouldPlaceAtop(stack), LegacyMultitoolPacket.PLACE_ATOP);
            addRange(right);
        }

        if (tool == MultitoolMode.EXCHANGING) {
            setting(false, right, "fuzzy", "buildinggadgets.radialmenu.fuzzy", true,
                    () -> AbstractGadget.getFuzzy(stack), LegacyMultitoolPacket.FUZZY);
            setting(false, right, "connected_area", "buildinggadgets.radialmenu.connected_surface", true,
                    () -> AbstractGadget.getConnectedArea(stack), LegacyMultitoolPacket.CONNECTED);
            addRange(right);
        }

        if (tool == MultitoolMode.COPY_PASTE) {
            String mode = selectedAction == 1 ? "paste" : "copy";
            toolSettings=createToolSettings(mode);
            if(previousProfile==settingsProfile && !refreshingCut && (settingsProfile!=MultitoolMode.CUT_PASTE || sameCutState)) toolSettings.restoreFrom(previousSettings);
            if ("paste".equals(mode)) {
                clientSetting(false, right, "copypaste_materiallist", "buildinggadgets.radialmenu.materiallist",
                        () -> minecraft.setScreen(new MaterialListGUI(stack)));
            }
            if (RadialButtonPolicy.showRotateButton(mode)) {
                setting(true, left, "rotate", "buildinggadgets.radialmenu.rotate", false, () -> false, LegacyMultitoolPacket.ROTATE);
            }
            if (RadialButtonPolicy.showMirrorButtons(mode)) {
                addAddonIcon( "mirror_horizontal",
                        new TranslationTextComponent(ExtraConstants.MIRROR_HORIZONTAL),
                        () -> ExtraNetwork.sendToServer(new MirrorPacket(false)));
                addAddonIcon( "mirror_vertical",
                        new TranslationTextComponent(ExtraConstants.MIRROR_VERTICAL),
                        () -> ExtraNetwork.sendToServer(new MirrorPacket(true)));
            }
            RadialButtonPolicy.FileAction file = RadialButtonPolicy.fileAction(false, mode);
            if (file == RadialButtonPolicy.FileAction.SAVE) {
                addAddonIcon( "save",
                        new TranslationTextComponent(ExtraConstants.SAVE_STRUCTURE),
                        ClientStructureFiles::chooseSave);
            } else if (file == RadialButtonPolicy.FileAction.LOAD) {
                addAddonIcon( "load",
                        new TranslationTextComponent(ExtraConstants.LOAD_STRUCTURE),
                        ClientStructureFiles::chooseLoad);
            }
        }

        if (tool == MultitoolMode.CUT_PASTE) {
            boolean hasCutBuffer = authoritativeStack().getOrCreateTag().getBoolean("cutBufferActive")
                    && GadgetCopyPaste.getSelectedRegion(authoritativeStack()).isPresent();
            cutSnapshot=cutSnapshot();
            boolean selected=GadgetCopyPaste.getSelectedRegion(authoritativeStack()).isPresent();
            profileControls.workflow(com.nstut.buildinggadgetsextra.client.ui.CutPasteControls.create(
                    com.nstut.buildinggadgetsextra.common.CutPasteStep.of(hasCutBuffer,selected,selected),
                    ()->navigate(()->ExtraNetwork.sendToServer(new CutSelectionPacket()))));
            toolSettings=createToolSettings(hasCutBuffer?"paste":"copy");
            if(previousProfile==settingsProfile && !refreshingCut && (settingsProfile!=MultitoolMode.CUT_PASTE || sameCutState)) toolSettings.restoreFrom(previousSettings);
            if (!hasCutBuffer) {
                addAddonIcon( "save",
                        new TranslationTextComponent(ExtraConstants.SAVE_STRUCTURE),
                        ClientStructureFiles::chooseSave);
            } else {
                    setting(true, left, "rotate", "buildinggadgets.radialmenu.rotate", false, () -> false, LegacyMultitoolPacket.ROTATE);
                addAddonIcon( "mirror_horizontal",
                        new TranslationTextComponent(ExtraConstants.MIRROR_HORIZONTAL),
                        () -> ExtraNetwork.sendToServer(new MirrorPacket(false)));
                addAddonIcon( "mirror_vertical",
                        new TranslationTextComponent(ExtraConstants.MIRROR_VERTICAL),
                        () -> ExtraNetwork.sendToServer(new MirrorPacket(true)));
            }
        }
        if(selectedTool() == MultitoolMode.BUILD || selectedTool() == MultitoolMode.EXCHANGING) {
            inlineModifiers = new InlineModifiers(this::authoritativeStack);
            inlineModifiers.restoreFrom(previous);
        }
    }

    private boolean currentProfile(Object connection,MultitoolMode profile) {
        return connection!=null && minecraft.player!=null && minecraft.getConnection()==connection
                && authoritativeStack().getItem() instanceof BuildersMultitool
                && MultitoolState.getActiveMode(authoritativeStack())==profile;
    }

    private int[] readSettings(String kind) {
        ItemStack held=authoritativeStack();
        if(kind.equals("destruction")) {
            int[] initial=new int[5];String[] names={"left","right","up","down","depth"};
            for(int i=0;i<5;i++) initial[i]=GadgetDestruction.getToolValue(held,names[i]);
            return initial;
        }
        com.direwolf20.buildinggadgets.common.tainted.building.Region region=GadgetCopyPaste.getSelectedRegion(held).orElse(com.direwolf20.buildinggadgets.common.tainted.building.Region.singleZero());
        net.minecraft.util.math.BlockPos start=kind.equals("paste")?GadgetCopyPaste.getRelativeVector(held):region.getMin();
        net.minecraft.util.math.BlockPos end=region.getMax();
        return kind.equals("paste")?new int[]{start.getX(),start.getY(),start.getZ()}:new int[]{start.getX(),start.getY(),start.getZ(),end.getX(),end.getY(),end.getZ()};
    }
    private com.nstut.buildinggadgetsextra.client.ui.ToolSettingsPanel createToolSettings(String kind) {
        ItemStack held=authoritativeStack();final Object connection=minecraft.getConnection(); final MultitoolMode profile=selectedTool();
        int[] initial=readSettings(kind);
        if(kind.equals("destruction")) {
            return new com.nstut.buildinggadgetsextra.client.ui.ToolSettingsPanel(kind,initial,0,com.nstut.buildinggadgetsextra.setup.ExtraConfig.multitoolDestructionSide(),
                v->com.nstut.buildinggadgetsextra.common.MultitoolRangePolicy.validDestruction(v[0],v[1],v[2],v[3],v[4],com.nstut.buildinggadgetsextra.setup.ExtraConfig.multitoolDestructionSide(),com.nstut.buildinggadgetsextra.setup.ExtraConfig.multitoolDestructionSpan()),
                v->{if(currentProfile(connection,profile)) com.direwolf20.buildinggadgets.common.network.PacketHandler.sendToServer(new com.direwolf20.buildinggadgets.common.network.packets.PacketDestructionGUI(v[0],v[1],v[2],v[3],v[4]));}).watch(()->readSettings(kind));
        }
        com.nstut.buildinggadgetsextra.client.ui.ToolSettingsPanel result=new com.nstut.buildinggadgetsextra.client.ui.ToolSettingsPanel(kind,initial,kind.equals("paste")?-16:-30000000,kind.equals("paste")?16:30000000,v->true,v->{
            if(!currentProfile(connection,profile)) return;
            if(kind.equals("paste")) com.direwolf20.buildinggadgets.common.network.PacketHandler.sendToServer(new com.direwolf20.buildinggadgets.common.network.packets.PacketPasteGUI(v[0],v[1],v[2]));
            else com.direwolf20.buildinggadgets.common.network.PacketHandler.sendToServer(new com.direwolf20.buildinggadgets.common.network.packets.PacketCopyCoords(new net.minecraft.util.math.BlockPos(v[0],v[1],v[2]),new net.minecraft.util.math.BlockPos(v[3],v[4],v[5])));
        });
        if(kind.equals("copy") && !com.direwolf20.buildinggadgets.common.config.Config.GENERAL.allowAbsoluteCoords.get()) result.relativeOnly();
        if(kind.equals("copy") && !GadgetCopyPaste.getSelectedRegion(held).isPresent()) result.emptySelection();
        return result.watch(()->readSettings(kind));
    }

    private void navigate(Runnable action) { if(toolSettings!=null && !toolSettings.flush()) return; if(inlineModifiers!=null) inlineModifiers.navigate(action,false); else action.run(); }
    private void addAddonIcon(String name,ITextComponent label,Runnable action) { addAddonIcon(name,44,label,action); }
    private void addAddonIcon(String name,int source,ITextComponent label,Runnable action) {
        profileControls.icon(ExtraConstants.MOD_ID,"textures/gui/setting/"+name+".png",source,label.getString(),()->false,()->navigate(action));
    }

    private void setting(boolean leftSide, int[] y, String icon, String translation, boolean selectable,
                         BooleanSupplier selected, int operation) {
        int x = leftSide ? menuCenterX() - 136 : menuCenterX() + 112;
        addContext(contextIcon(x, next(y), icon, new TranslationTextComponent(translation), selectable, send -> {
            if (send) ExtraNetwork.sendToServer(new LegacyMultitoolPacket(operation, 0));
            return selected.getAsBoolean();
        }));
    }

    private void clientSetting(boolean leftSide, int[] y, String icon, String translation, Runnable action) {
        int x = leftSide ? menuCenterX() - 136 : menuCenterX() + 112;
        addContext(contextIcon(x, next(y), icon, new TranslationTextComponent(translation), false, send -> {
            if (send) action.run();
            return false;
        }));
    }

    private void addRange(int[] right) {
        final int[] range={GadgetUtils.getToolRange(authoritativeStack())};
        profileRange=profileControls.range(()->GadgetUtils.getToolRange(authoritativeStack()),
                com.nstut.buildinggadgetsextra.setup.ExtraConfig.multitoolMaxRange(), next->{
                    int current=range[0]; range[0]=next;
                    ExtraNetwork.sendToServer(new LegacyMultitoolPacket(LegacyMultitoolPacket.RANGE,next-current));
                });
    }

    private GuiIconActionable contextIcon(int x,int y,String icon,net.minecraft.util.text.ITextComponent tooltip,boolean selectable,java.util.function.Predicate<Boolean> action) {
        if(settingsLayout!=null) {
            profileControls.icon("buildinggadgets","textures/gui/setting/"+icon+".png",16,tooltip.getString(),
                    ()->selectable && action.test(false),()->navigate(()->action.test(true)));
            return null;
        }
        return new GuiIconActionable(x,y,icon,tooltip,selectable,action);
    }
    private static int next(int[] value) { int result = value[0]; value[0] += 30; return result; }

    @Override public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if(inlineModifiers!=null && inlineModifiers.needsCommitBeforeClick(mouseX,mouseY)) {
            inlineModifiers.navigate(() -> mouseClicked(mouseX,mouseY,button),false); return true;
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    private long opened;
    private double pointerX,pointerY;

    public LegacyMultitoolScreen quickWheel() {
        navigation.back();
        opened=System.nanoTime();
        return this;
    }

    @Override public void mouseMoved(double x,double y) {
        super.mouseMoved(x,y);
        pointerX=x-width/2.0;
        pointerY=y-height/2.0;
    }

    @Override public boolean keyReleased(int key,int scan,int modifiers) {
        if (opened!=0 && com.direwolf20.buildinggadgets.client.KeyBindings.menuSettings.matches(key,scan)) {
            long held=(System.nanoTime()-opened)/1000000L;
            opened=0;
            MultitoolMode target=MultitoolMenuState.gesture(pointerX,pointerY,held);
            if (settingsLayout==null && target!=null) {
                chooseProfile(target);
                closeNow();
            }
            return true;
        }
        return super.keyReleased(key,scan,modifiers);
    }

    private final java.util.Map<MultitoolMode,LegacyWorkshopScreen> editors=new java.util.EnumMap<>(MultitoolMode.class);
    private LegacyWorkshopScreen editor() {
        // F6 can jump straight from the top wheel. Modes must always return to this tool.
        navigation.openTool(selectedTool());
        rememberedPage=MultitoolMenuState.Page.SUBMENU;
        return editors.computeIfAbsent(selectedTool(),ignored->new LegacyWorkshopScreen(this));
    }

    private void openPanel(com.nstut.buildinggadgetsextra.client.ui.ProfileControls.Action action) {
        if (selectedTool()==MultitoolMode.CUT_PASTE || selectedTool()==MultitoolMode.DESTRUCTION) {
            openActiveProfile();
            return;
        }
        if (MultitoolState.getActiveMode(authoritativeStack())==selectedTool())
            Minecraft.getInstance().setScreen(editor().start(action));
    }

    private Status wheelDetail() {
        ItemStack held=authoritativeStack();
        if (selectedTool()==MultitoolMode.DESTRUCTION)
            return new Status(GadgetDestruction.getIsFluidOnly(held)?"Fluids only":"Destruction",
                    "Depth "+GadgetDestruction.getToolValue(held,"depth"),GadgetDestruction.getOverlay(held)?"Overlay on":"Overlay off",null);
        boolean move=selectedTool()==MultitoolMode.CUT_PASTE;
        if (move || selectedTool()==MultitoolMode.COPY_PASTE) {
            if (move ? held.hasTag() && held.getTag().getBoolean("cutBufferActive") : selectedAction==1) {
                net.minecraft.util.math.BlockPos pos=GadgetCopyPaste.getRelativeVector(held);
                return Status.paste(move,pos.getX(),pos.getY(),pos.getZ());
            }
            return GadgetCopyPaste.getSelectedRegion(held).map(r->Status.selection(move?"Review cut":"Copy",
                    r.getMax().getX()-r.getMin().getX()+1,r.getMax().getY()-r.getMin().getY()+1,
                    r.getMax().getZ()-r.getMin().getZ()+1)).orElse(new Status(move?"Cut":"Copy","Pick corners","In world",null));
        }
        List<LegacyAction> modes=actions(selectedTool());
        String action=modes.isEmpty()?"":new TranslationTextComponent(modes.get(Math.min(selectedAction,modes.size()-1)).translation).getString();
        String option=selectedTool()==MultitoolMode.BUILD?"Place on top "+(GadgetBuilding.shouldPlaceAtop(held)?"on":"off"):
                "Fuzzy match "+(AbstractGadget.getFuzzy(held)?"on":"off");
        return new Status(action,"Range "+GadgetUtils.getToolRange(held),option,null);
    }

    private void chooseProfile(MultitoolMode mode) {
        navigation.openTool(mode); rememberedPage=MultitoolMenuState.Page.SUBMENU;
        if (mode == MultitoolMode.CUT_PASTE) {
            boolean hasCutBuffer = stack.getOrCreateTag().getBoolean("cutBufferActive")
                    && GadgetCopyPaste.getSelectedRegion(stack).isPresent();
            selectedAction = hasCutBuffer ? 1 : 0;
            MultitoolState.selectTool(stack, mode);
            ExtraNetwork.sendToServer(new LegacyMultitoolPacket(LegacyMultitoolPacket.SELECT_TOOL, mode.ordinal()));
        } else {
            selectedAction = MultitoolState.getProfile(stack, mode);
            MultitoolState.selectTool(stack, mode);
            ExtraNetwork.sendToServer(new LegacyMultitoolPacket(LegacyMultitoolPacket.SELECT_TOOL, mode.ordinal()));
        }
        rebuildSettings();
    }

    void showTools() {
        navigation.back();
        rememberedPage=MultitoolMenuState.Page.GENERAL;
        if (Minecraft.getInstance().screen!=this) Minecraft.getInstance().setScreen(this);
        else rebuildSettings();
    }

    private com.nstut.openui.api.ButtonWidget backButton;

    private void selectBasic(Runnable select) {
        editor().view.selectBasic(()->{
            if (Minecraft.getInstance().screen!=this) Minecraft.getInstance().setScreen(this);
            select.run();
        });
    }

    java.util.List<com.nstut.openui.api.ButtonWidget> nativeModes() {
        java.util.List<com.nstut.openui.api.ButtonWidget> buttons=new java.util.ArrayList<>();
        List<LegacyAction> actions=actions(selectedTool());
        for(int i=0;i<actions.size();i++) {
            final int index=i; LegacyAction action=actions.get(i);
            String name=new TranslationTextComponent(action.translation).getString();
            buttons.add(com.nstut.buildinggadgetsextra.client.ui.WorkshopView.basicCard(name,
                    com.nstut.buildinggadgetsextra.client.ui.ProfileControls.modeHelp(action.translation,name),
                    com.nstut.buildinggadgetsextra.client.ui.WorkshopView.patternIcon(action.translation,
                            com.nstut.openui.controls.IconWidget.texture(action.namespace,action.icon,16,16).size(14)),
                    !editor().view.shaped() && i==selectedAction,()->selectBasic(()->navigate(()->{
                        selectedAction=index; MultitoolState.applyProfile(stack,selectedTool(),index);
                        ExtraNetwork.sendToServer(new LegacyMultitoolPacket(LegacyMultitoolPacket.SELECT_ACTION,index)); rebuildSettings();
                    }))));
        }
        return buttons;
    }

    @Override protected com.nstut.openui.api.UIComponent buildUI() {
        if(settingsLayout==null) return profileControls.general(selectedTool(),this::chooseProfile,wheelDetail(),height);
        backButton=com.nstut.buildinggadgetsextra.client.ui.WorkshopView.toolsButton(()->navigate(this::showTools));
        int panelWidth=com.nstut.buildinggadgetsextra.client.ui.WorkshopView.panelWidth(width);
        profileControls.actions(selectedTool(),true,action -> navigate(()->openPanel(action)));
        return profileControls.root(editor().view.activeMode(wheelDetail().action),
                editor().view,backButton,this::onClose,body->editor().view.modeGrid(body,panelWidth),
                panelWidth,editor().view.shaped()?null:profileRange,inlineModifiers==null?null:inlineModifiers.panel,toolSettings);
    }

    private MultitoolMode selectedTool(){return navigation.selectedTool();}

    private static List<LegacyAction> actions(MultitoolMode tool) {
        List<LegacyAction> result=new ArrayList<>();
        if(tool==MultitoolMode.BUILD)for(BuildingModes m:BuildingModes.values())result.add(new LegacyAction(m.getTranslationKey(),m.getIcon()));
        else if(tool==MultitoolMode.EXCHANGING)for(ExchangingModes m:ExchangingModes.values())result.add(new LegacyAction(m.getTranslationKey(),m.getIcon()));
        else if(tool==MultitoolMode.COPY_PASTE){result.add(new LegacyAction("buildinggadgets.modes.copy","textures/gui/mode/copy.png"));result.add(new LegacyAction("buildinggadgets.modes.paste","textures/gui/mode/paste.png"));}
        return result;
    }
    private static final class LegacyAction { final String translation, icon, namespace; LegacyAction(String translation, String icon, String namespace){this.translation=translation;this.icon=icon;this.namespace=namespace;} LegacyAction(String translation, String icon){this(translation, icon, "buildinggadgets");} }
    @Override public boolean keyPressed(int key,int scan,int modifiers) {
        if (key==256) { onClose(); return true; }
        if (minecraft!=null && minecraft.options.keyInventory.matches(key,scan) && com.nstut.buildinggadgetsextra.client.ui.WorkshopView.inventoryBack(uiRuntime())) {
            if (navigation.page()!=MultitoolMenuState.Page.SUBMENU) { onClose(); return true; }
            navigate(()->{
                navigation.back();
                rememberedPage=MultitoolMenuState.Page.GENERAL;
                rebuildSettings();
            });
            return true;
        }
        if (key == org.lwjgl.glfw.GLFW.GLFW_KEY_F6) {
            navigate(() -> openPanel(com.nstut.buildinggadgetsextra.client.ui.ProfileControls.Action.PRIMARY));
            return true;
        }
        if(key==257 && inlineModifiers!=null && inlineModifiers.enter()) return true;
        return super.keyPressed(key,scan,modifiers);
    }
    @Override public boolean mouseScrolled(double x,double y,double delta) {
        return super.mouseScrolled(x,y,delta);
    }
}
