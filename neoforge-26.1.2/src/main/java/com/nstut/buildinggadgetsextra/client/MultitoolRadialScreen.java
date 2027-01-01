package com.nstut.buildinggadgetsextra.client;

import com.direwolf20.buildinggadgets2.api.gadgets.GadgetModes;
import com.direwolf20.buildinggadgets2.client.screen.MaterialListGUI;
import com.direwolf20.buildinggadgets2.client.screen.widgets.GuiIconActionable;
import com.direwolf20.buildinggadgets2.common.items.BaseGadget;
import com.direwolf20.buildinggadgets2.common.network.data.*;
import com.direwolf20.buildinggadgets2.util.GadgetNBT;
import com.direwolf20.buildinggadgets2.util.modes.BaseMode;
import com.nstut.buildinggadgetsextra.common.ExtraConstants;
import com.nstut.buildinggadgetsextra.setup.ExtraConfig;
import com.nstut.buildinggadgetsextra.common.MultitoolMode;
import com.nstut.buildinggadgetsextra.common.MultitoolMenuState;
import com.nstut.buildinggadgetsextra.common.RadialButtonPolicy;
import com.nstut.buildinggadgetsextra.item.BuildersMultitool;
import com.nstut.buildinggadgetsextra.item.MultitoolState;
import com.nstut.buildinggadgetsextra.network.MirrorPayload;
import com.nstut.buildinggadgetsextra.network.MultitoolCutPayload;
import com.nstut.buildinggadgetsextra.network.MultitoolSelectionPayload;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;

import java.util.ArrayList;
import java.util.List;

public final class MultitoolRadialScreen extends com.nstut.openui.minecraft.UiScreen {
    private static MultitoolMenuState.Page rememberedPage = MultitoolMenuState.Page.GENERAL;

    private ItemStack stack;
    private String cutSnapshot="";
    private boolean refreshingCut;
    private String cutSnapshot() {
        ItemStack held=authoritativeStack();
        return GadgetNBT.hasCopyUUID(held)+":"+GadgetNBT.getCopyStartPos(held)+":"+GadgetNBT.getCopyEndPos(held);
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
    public MultitoolRadialScreen settingsPage() {
        profileControls.revealSettings();
        navigation.openTool(MultitoolState.getActiveMode(stack));
        return this;
    }

    public void openActiveProfile() {
        navigation.openTool(MultitoolState.getActiveMode(stack));
        rebuildContextButtons();
    }
    private ItemStack authoritativeStack() {
        return minecraft.player == null ? stack : com.direwolf20.buildinggadgets2.common.items.BaseGadget.getGadget(minecraft.player);
    }
    private void addContext(net.minecraft.client.gui.components.AbstractWidget widget) {
        if(widget!=null) addRenderableWidget(widget);
    }
    private void closeNow() { super.onClose(); }
    @Override public void onClose() {
        if(toolSettings!=null && !toolSettings.flush()) return;
        if(inlineModifiers != null) inlineModifiers.navigate(this::closeNow, true); else closeNow();
    }
    private final MultitoolMenuState navigation;
    private BaseMode selectedAction;

    public MultitoolRadialScreen(ItemStack stack) {
        super(Component.translatable("buildinggadgetsextra.multitool.menu"));
        this.stack = stack;
        this.navigation = new MultitoolMenuState(MultitoolState.getActiveMode(stack));
        if (rememberedPage == MultitoolMenuState.Page.SUBMENU) {
            this.navigation.openTool(MultitoolState.getActiveMode(stack));
        }
        this.selectedAction = rememberedAction(selectedTool());
    }

    @Override
    protected void init() {
        // UiScreen replaces the runtime; do not mount fresh controls into the retiring one.
        populateContextButtons();
        super.init();
    }

    @Override
    public void tick() {
        super.tick();
        if(settingsLayout!=null && (selectedTool()==MultitoolMode.CUT_PASTE ||
                (selectedTool()==MultitoolMode.COPY_PASTE && toolSettings!=null && toolSettings.kind().equals("copy")))
                && MultitoolState.getActiveMode(authoritativeStack())==selectedTool()
                && !cutSnapshot.equals(cutSnapshot())) {
            refreshingCut=selectedTool()==MultitoolMode.CUT_PASTE;
            try { rebuildContextButtons(); } finally { refreshingCut=false; }
        }
        if(inlineModifiers != null) inlineModifiers.tick(); profileControls.tick();
        if (navigation.page()==MultitoolMenuState.Page.SUBMENU && minecraft.player!=null && minecraft.level!=null) {
            var current=editors.get(selectedTool());
            if (current!=null) current.describeControls(authoritativeStack(),selectedTool());
        }
        if (minecraft.player != null) {
            ItemStack held = BaseGadget.getGadget(minecraft.player);
            if (!held.isEmpty()) this.stack = held;
        }
    }

    private void rebuildContextButtons() { populateContextButtons(); rebuildUI(); }
    private void populateContextButtons() {
        com.nstut.buildinggadgetsextra.client.ui.ToolSettingsPanel previousSettings=toolSettings;
        MultitoolMode previousProfile=settingsProfile;
        boolean sameCutState=cutSnapshot.equals(cutSnapshot());
        toolSettings=null; settingsProfile=selectedTool();
        profileControls.clear(); profileRange=null;

        InlineModifiers previous = inlineModifiers;
        clearWidgets();
        inlineModifiers = null; settingsLayout = null;
        if (navigation.page() == MultitoolMenuState.Page.SUBMENU) {
            settingsLayout = new com.nstut.buildinggadgetsextra.common.ProfileSettingsLayout(width,height);
        }
        if (navigation.page() != MultitoolMenuState.Page.SUBMENU) return;
        // Resize initializes directly while the profile-sync mixin may be awaiting an echo.
        if (MultitoolState.getActiveMode(authoritativeStack()) != selectedTool()) return;

        int[] leftY = {height / 2 - 104};
        int[] rightY = {height / 2 - 104};

        if (selectedTool() == MultitoolMode.DESTRUCTION) {
            toolSettings=createToolSettings("destruction");
            if(previousProfile==settingsProfile && !refreshingCut && (settingsProfile!=MultitoolMode.CUT_PASTE || sameCutState)) toolSettings.restoreFrom(previousSettings);
            addUpstream(false,rightY,"anchor",Component.translatable("buildinggadgets2.radialmenu.anchor"),true,null,()->ClientPacketDistributor.sendToServer(new AnchorPayload()));
            addUpstream(false,rightY,"affecttiles",Component.translatable("buildinggadgets2.screen.affecttiles"),true,GadgetNBT.ToggleableSettings.AFFECT_TILES,null);
            addUpstream(false,rightY,"raytrace_fluid",Component.translatable("buildinggadgets2.radialmenu.raytracefluids"),true,GadgetNBT.ToggleableSettings.RAYTRACE_FLUID,null);
            addRenderTypeButton(leftY);
            addUpstream(false,rightY,"undo",Component.translatable("buildinggadgets2.radialmenu.undo"),false,null,()->ClientPacketDistributor.sendToServer(new UndoPayload()));
            return;
        }

        String mode = selectedAction == null ? "" : selectedAction.getId().getPath();
        boolean cutTool = selectedTool() == MultitoolMode.CUT_PASTE;
        boolean hasCutBuffer = cutTool && GadgetNBT.hasCopyUUID(authoritativeStack());
        if(cutTool) {
            cutSnapshot=cutSnapshot();
            ItemStack held=authoritativeStack();
            com.nstut.buildinggadgetsextra.common.CutPasteStep step=com.nstut.buildinggadgetsextra.common.CutPasteStep.of(hasCutBuffer,
                    !GadgetNBT.getCopyStartPos(held).equals(GadgetNBT.nullPos),!GadgetNBT.getCopyEndPos(held).equals(GadgetNBT.nullPos));
            profileControls.workflow(com.nstut.buildinggadgetsextra.client.ui.CutPasteControls.create(step,
                    ()->navigate(()->ClientPacketDistributor.sendToServer(new MultitoolCutPayload()))));
        }
        String effectiveMode = cutTool ? (hasCutBuffer ? "paste" : "cut") : mode;

        addUpstream(false, rightY, "raytrace_fluid",
                Component.translatable("buildinggadgets2.radialmenu.raytracefluids"), true,
                GadgetNBT.ToggleableSettings.RAYTRACE_FLUID, null);
        addUpstream(true, leftY, "anchor", Component.translatable("buildinggadgets2.radialmenu.anchor"), true,
                null, () -> ClientPacketDistributor.sendToServer(new AnchorPayload()));
        addRenderTypeButton(leftY);

        if (!cutTool) {
            addUpstream(true, leftY, "undo", Component.translatable("buildinggadgets2.radialmenu.undo"), false,
                    null, () -> ClientPacketDistributor.sendToServer(new UndoPayload()));
            addUpstream(true, leftY, "building_place_atop", Component.translatable("buildinggadgets2.radialmenu.bind"), true,
                    GadgetNBT.ToggleableSettings.BIND, null);
        }

        if (selectedTool() == MultitoolMode.BUILD) {
            addUpstream(false, rightY, "building_place_atop", Component.translatable("buildinggadgets2.screen.placeatop"), true,
                    GadgetNBT.ToggleableSettings.PLACE_ON_TOP, null);
            if ("surface".equals(effectiveMode)) {
                addUpstream(false, rightY, "fuzzy", Component.translatable("buildinggadgets2.radialmenu.fuzzy"), true,
                        GadgetNBT.ToggleableSettings.FUZZY, null);
                addUpstream(false, rightY, "connected_area", Component.translatable("buildinggadgets2.radialmenu.connected_area"), true,
                        GadgetNBT.ToggleableSettings.CONNECTED_AREA, null);
            }
        }

        if (selectedTool() == MultitoolMode.EXCHANGING) {
            addUpstream(false, rightY, "affecttiles", Component.translatable("buildinggadgets2.screen.affecttiles"), true,
                    GadgetNBT.ToggleableSettings.AFFECT_TILES, null);
            addUpstream(false, rightY, "fuzzy", Component.translatable("buildinggadgets2.radialmenu.fuzzy"), true,
                    GadgetNBT.ToggleableSettings.FUZZY, null);
            addUpstream(false, rightY, "connected_area", Component.translatable("buildinggadgets2.radialmenu.connected_area"), true,
                    GadgetNBT.ToggleableSettings.CONNECTED_AREA, null);
        }

        if (selectedTool() == MultitoolMode.BUILD || selectedTool() == MultitoolMode.EXCHANGING) {
            profileRange=profileControls.range(()->GadgetNBT.getToolRange(authoritativeStack()),
                    ExtraConfig.multitoolMaxRange(),next->ClientPacketDistributor.sendToServer(new RangeChangePayload(next)));
        }

        if (selectedTool() == MultitoolMode.COPY_PASTE || cutTool) {
            addUpstream(false, rightY, "paste_replace", Component.translatable("buildinggadgets2.screen.paste_replace"), true,
                    GadgetNBT.ToggleableSettings.PASTE_REPLACE, null);
            if (!cutTool && "copy".equals(effectiveMode)) {
                cutSnapshot=cutSnapshot();
                Object sourceConnection=minecraft.getConnection();
                ItemStack current=authoritativeStack();
                var first=GadgetNBT.getCopyStartPos(current);
                var last=GadgetNBT.getCopyEndPos(current);
                boolean complete=!first.equals(GadgetNBT.nullPos) && !last.equals(GadgetNBT.nullPos);
                profileControls.workflow(com.nstut.buildinggadgetsextra.client.ui.ProfileControls.selection(complete,
                        ()->navigate(()->{
                            selectedAction=actionsFor(selectedTool()).stream().filter(a->a.getId().getPath().equals("paste"))
                                    .findFirst().orElseThrow();
                            sendSelection();
                            onClose();
                        }),
                        ()->navigate(()->{
                            if (!currentProfile(sourceConnection,MultitoolMode.COPY_PASTE)
                                    || !first.equals(GadgetNBT.getCopyStartPos(authoritativeStack()))
                                    || !last.equals(GadgetNBT.getCopyEndPos(authoritativeStack()))) {
                                rebuildContextButtons();
                                return;
                            }
                            chooseProfile(MultitoolMode.CUT_PASTE);
                            ClientPacketDistributor.sendToServer(new com.nstut.buildinggadgetsextra.network.MultitoolCutSelectionPayload(first,last));
                        }),
                        ()->navigate(()->Minecraft.getInstance().setScreen(editor().start(com.nstut.buildinggadgetsextra.client.ui.ProfileControls.Action.LIBRARY)))));
            } else if (!cutTool) {
                profileControls.workflow(com.nstut.buildinggadgetsextra.client.ui.WorkshopView.action("files","Library",
                        "Browse templates",()->navigate(()->Minecraft.getInstance().setScreen(editor().start(com.nstut.buildinggadgetsextra.client.ui.ProfileControls.Action.LIBRARY)))));
            }
            toolSettings=createToolSettings("paste".equals(effectiveMode)?"paste":"copy");
            if(previousProfile==settingsProfile && !refreshingCut && (settingsProfile!=MultitoolMode.CUT_PASTE || sameCutState)) toolSettings.restoreFrom(previousSettings);
            if (RadialButtonPolicy.showRotateButton(effectiveMode)) {
                addUpstream(true, leftY, "rotate", Component.translatable("buildinggadgets2.radialmenu.rotate"), false,
                        null, () -> ClientPacketDistributor.sendToServer(new RotatePayload()));
            }
            if (!cutTool && "paste".equals(effectiveMode)) {
                addUpstream(false, rightY, "copypaste_materiallist", Component.translatable("buildinggadgets2.radialmenu.materiallist"), false,
                        null, () -> {
                            if (GadgetNBT.hasCopyUUID(stack)) Minecraft.getInstance().setScreen(new MaterialListGUI(stack));
                        });
            }
        }

        boolean liveMirrorTool = selectedTool() == MultitoolMode.BUILD || selectedTool() == MultitoolMode.EXCHANGING;
        boolean templateMirrorTool = RadialButtonPolicy.showMirrorButtons(effectiveMode)
                && (selectedTool() == MultitoolMode.COPY_PASTE || selectedTool() == MultitoolMode.CUT_PASTE);
        if (templateMirrorTool) {
            addAddonIcon( "mirror_horizontal",
                    Component.translatable(liveMirrorTool
                            ? ExtraConstants.LIVE_MIRROR_HORIZONTAL : ExtraConstants.MIRROR_HORIZONTAL),
                    () -> ClientPacketDistributor.sendToServer(new MirrorPayload(false)));
            addAddonIcon( "mirror_vertical",
                    Component.translatable(liveMirrorTool
                            ? ExtraConstants.LIVE_MIRROR_VERTICAL : ExtraConstants.MIRROR_VERTICAL),
                    () -> ClientPacketDistributor.sendToServer(new MirrorPayload(true)));
        }

        RadialButtonPolicy.FileAction fileAction = RadialButtonPolicy.fileAction(cutTool, effectiveMode);
        if (fileAction != RadialButtonPolicy.FileAction.NONE) {
            boolean load = fileAction == RadialButtonPolicy.FileAction.LOAD;
            addAddonIcon( load ? "load" : "save",
                    Component.translatable(load ? ExtraConstants.LOAD_STRUCTURE : ExtraConstants.SAVE_STRUCTURE),
                    load ? ClientStructureFiles::chooseLoad : ClientStructureFiles::chooseSave);
        }

        if(selectedTool() == MultitoolMode.BUILD || selectedTool() == MultitoolMode.EXCHANGING) {
            inlineModifiers = new InlineModifiers(this::authoritativeStack);
            inlineModifiers.restoreFrom(previous);
        }
    }

    private void addAddonIcon(String name,Component label,Runnable action) { addAddonIcon(MirrorIconButton.addonSettingIcon(name),44,label,action); }
    private void addAddonIcon(String name,int source,Component label,Runnable action) { addAddonIcon(MirrorIconButton.upstreamSettingIcon(name),source,label,action); }

    private void addAddonIcon(Identifier icon,int source,Component label,Runnable action) {
        profileControls.icon(icon.getNamespace(),icon.getPath(),source,label.getString(),()->false,()->navigate(action));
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
            for(int i=0;i<5;i++) initial[i]=GadgetNBT.getToolValue(held,names[i]);
            return initial;
        }
        net.minecraft.core.BlockPos start=kind.equals("paste")?GadgetNBT.getRelativePaste(held):GadgetNBT.getCopyStartPos(held);
        net.minecraft.core.BlockPos end=GadgetNBT.getCopyEndPos(held);
        return kind.equals("paste")?new int[]{start.getX(),start.getY(),start.getZ()}:new int[]{start.getX(),start.getY(),start.getZ(),end.getX(),end.getY(),end.getZ()};
    }
    private com.nstut.buildinggadgetsextra.client.ui.ToolSettingsPanel createToolSettings(String kind) {
        ItemStack held=authoritativeStack(); final Object connection=minecraft.getConnection(); final MultitoolMode profile=selectedTool();
        int[] initial=readSettings(kind);
        if(kind.equals("destruction")) {
            return new com.nstut.buildinggadgetsextra.client.ui.ToolSettingsPanel(kind,initial,0,ExtraConfig.multitoolDestructionSide(),
                v->com.nstut.buildinggadgetsextra.common.MultitoolRangePolicy.validDestruction(v[0],v[1],v[2],v[3],v[4],ExtraConfig.multitoolDestructionSide(),ExtraConfig.multitoolDestructionSpan()),
                v->{if(currentProfile(connection,profile)) ClientPacketDistributor.sendToServer(new DestructionRangesPayload(v[0],v[1],v[2],v[3],v[4]));}).watch(()->readSettings(kind));
        }
        com.nstut.buildinggadgetsextra.client.ui.ToolSettingsPanel result=new com.nstut.buildinggadgetsextra.client.ui.ToolSettingsPanel(kind,initial,kind.equals("paste")?-16:-30000000,kind.equals("paste")?16:30000000,v->true,v->{
            if(!currentProfile(connection,profile)) return;
            if(kind.equals("paste")) ClientPacketDistributor.sendToServer(new RelativePastePayload(new net.minecraft.core.BlockPos(v[0],v[1],v[2])));
            else if(profile==MultitoolMode.CUT_PASTE) ClientPacketDistributor.sendToServer(new com.nstut.buildinggadgetsextra.network.MultitoolCutSelectionPayload(new net.minecraft.core.BlockPos(v[0],v[1],v[2]),new net.minecraft.core.BlockPos(v[3],v[4],v[5])));
            else ClientPacketDistributor.sendToServer(new CopyCoordsPayload(new net.minecraft.core.BlockPos(v[0],v[1],v[2]),new net.minecraft.core.BlockPos(v[3],v[4],v[5])));
        });
        if(kind.equals("copy")) result.clearTo(new int[]{GadgetNBT.nullPos.getX(),GadgetNBT.nullPos.getY(),GadgetNBT.nullPos.getZ(),GadgetNBT.nullPos.getX(),GadgetNBT.nullPos.getY(),GadgetNBT.nullPos.getZ()});
        if(kind.equals("copy") && (GadgetNBT.getCopyStartPos(held).equals(GadgetNBT.nullPos) || GadgetNBT.getCopyEndPos(held).equals(GadgetNBT.nullPos))) result.emptySelection();
        return result.watch(()->readSettings(kind));
    }

    private void addUpstream(boolean left, int[] y, String icon, Component tooltip, boolean selectable,
                             GadgetNBT.ToggleableSettings setting, Runnable action) {
        int x = left ? menuCenterX() - 136 : menuCenterX() + 112;
        addContext(contextIcon(x, next(y), icon, tooltip, selectable, send -> {
            if (send) {
                if (setting != null) ClientPacketDistributor.sendToServer(new ToggleSettingPayload(setting.getName()));
                if (action != null) action.run();
            }
            if (setting == GadgetNBT.ToggleableSettings.PASTE_REPLACE) return GadgetNBT.getPasteReplace(authoritativeStack());
            if (setting != null) return GadgetNBT.getSetting(authoritativeStack(), setting.getName());
            if ("anchor".equals(icon)) return !GadgetNBT.getAnchorPos(authoritativeStack()).equals(GadgetNBT.nullPos);
            return false;
        }));
    }

    private void addRenderTypeButton(int[] y) {
        GadgetNBT.RenderTypes[] current = {GadgetNBT.getRenderType(stack)};
        GuiIconActionable[] holder = new GuiIconActionable[1];
        holder[0] = contextIcon(menuCenterX() - 136, next(y), "raytrace_fluid",
                Component.translatable(current[0].getLang()), false, send -> {
            if (send) {
                current[0] = current[0].next();
                if(holder[0]!=null) holder[0].setMessage(Component.translatable(current[0].getLang()));
                ClientPacketDistributor.sendToServer(new RenderChangePayload(current[0].getPosition()));
            }
            return false;
        });
        addContext(holder[0]);
    }

    private GuiIconActionable contextIcon(int x,int y,String icon,net.minecraft.network.chat.Component tooltip,boolean selectable,java.util.function.Predicate<Boolean> action) {
        if(settingsLayout!=null) {
            profileControls.icon("buildinggadgets2","textures/gui/setting/"+icon+".png",15,tooltip.getString(),
                    ()->selectable && action.test(false),()->navigate(()->action.test(true)));
            return null;
        }
        return new GuiIconActionable(x,y,icon,tooltip,selectable,action);
    }
    private static int next(int[] y) {
        int result = y[0];
        y[0] += 30;
        return result;
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        // Radial menus are sharp overlays, matching BG2's ModeRadialMenu.
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if(inlineModifiers!=null && inlineModifiers.needsCommitBeforeClick(event.x(),event.y())) {
            inlineModifiers.navigate(() -> mouseClicked(event,doubleClick),false); return true;
        }
        return super.mouseClicked(event, doubleClick);
    }

    private long opened;
    private double pointerX,pointerY;

    public MultitoolRadialScreen quickWheel() {
        navigation.back();
        opened=System.nanoTime();
        return this;
    }

    @Override public void mouseMoved(double x,double y) {
        super.mouseMoved(x,y);
        pointerX=x-width/2.0;
        pointerY=y-height/2.0;
    }

    @Override public boolean keyReleased(net.minecraft.client.input.KeyEvent event) {
        if (opened!=0 && com.direwolf20.buildinggadgets2.client.KeyBindings.menuSettings.matches(event)) {
            long held=(System.nanoTime()-opened)/1000000L;
            opened=0;
            MultitoolMode target=MultitoolMenuState.gesture(pointerX,pointerY,held);
            if (settingsLayout==null && target!=null) {
                chooseProfile(target);
                closeNow();
            }
            return true;
        }
        return super.keyReleased(event);
    }

    private final java.util.Map<MultitoolMode,WorkshopScreen> editors=new java.util.EnumMap<>(MultitoolMode.class);
    private WorkshopScreen editor() {
        // F6 can jump straight from the top wheel. Modes must always return to this tool.
        navigation.openTool(selectedTool());
        rememberedPage=MultitoolMenuState.Page.SUBMENU;
        return editors.computeIfAbsent(selectedTool(),ignored->new WorkshopScreen(this));
    }

    private void openPanel(com.nstut.buildinggadgetsextra.client.ui.ProfileControls.Action action) {
        if (selectedTool()==MultitoolMode.CUT_PASTE) {
            openActiveProfile();
            return;
        }
        if (MultitoolState.getActiveMode(authoritativeStack())==selectedTool())
            Minecraft.getInstance().setScreen(editor().start(action));
    }

    private void chooseProfile(MultitoolMode tool) {
        navigation.openTool(tool);
        rememberedPage = MultitoolMenuState.Page.SUBMENU;
        selectedAction = rememberedAction(tool);
        sendSelection();
        rebuildContextButtons();
    }

    private void sendSelection() {
        String modeStr;
        if (selectedTool() == MultitoolMode.CUT_PASTE) {
            modeStr = GadgetNBT.hasCopyUUID(authoritativeStack()) ? "buildinggadgets2:paste" : "buildinggadgets2:cut";
        } else {
            modeStr = selectedAction == null ? "" : selectedAction.getId().toString();
        }
        ClientPacketDistributor.sendToServer(new MultitoolSelectionPayload(selectedTool().ordinal(), modeStr));
    }

    private BaseMode rememberedAction(MultitoolMode tool) {
        List<BaseMode> actions = actionsFor(tool);
        if (actions.isEmpty()) return null;
        Identifier saved = MultitoolState.getProfileMode(stack, tool);
        if (tool == MultitoolState.getActiveMode(stack) && tool != MultitoolMode.DESTRUCTION) {
            saved = GadgetNBT.getMode(stack).getId();
        }
        Identifier wanted = saved;
        return actions.stream().filter(action -> wanted != null && action.getId().equals(wanted))
                .findFirst().orElse(actions.get(0));
    }

    private static List<BaseMode> actionsFor(MultitoolMode tool) {
        if (tool == MultitoolMode.DESTRUCTION || tool == MultitoolMode.CUT_PASTE) return List.of();
        return new ArrayList<>(GadgetModes.INSTANCE.getModesForGadget(BuildersMultitool.target(tool)));
    }


    void showTools() {
        navigation.back();
        rememberedPage=MultitoolMenuState.Page.GENERAL;
        if (Minecraft.getInstance().screen!=this) Minecraft.getInstance().setScreen(this);
        else rebuildContextButtons();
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
        for(BaseMode action:actionsFor(selectedTool())) {
            String name=Component.translatable(action.i18n()).getString();
            buttons.add(com.nstut.buildinggadgetsextra.client.ui.WorkshopView.basicCard(name,
                    com.nstut.buildinggadgetsextra.client.ui.ProfileControls.modeHelp(action.i18n(),name),
                    com.nstut.buildinggadgetsextra.client.ui.WorkshopView.patternIcon(action.i18n(),
                            com.nstut.openui.controls.IconWidget.texture("buildinggadgets2","textures/gui/mode/"+action.getId().getPath()+".png",15,15).size(14)),
                    !editor().view.shaped() && action.equals(selectedAction),()->selectBasic(()->navigate(()->{ selectedAction=action; sendSelection(); rebuildContextButtons(); }))));
        }
        if (buttons.isEmpty() && selectedTool()==MultitoolMode.DESTRUCTION)
            buttons.add(com.nstut.buildinggadgetsextra.client.ui.WorkshopView.basicCard("Area","Use the gadget's removal bounds",
                    com.nstut.buildinggadgetsextra.client.ui.WorkshopView.icon("remove",14),!editor().view.shaped(),
                    ()->selectBasic(this::rebuildContextButtons)));
        return buttons;
    }

    @Override protected com.nstut.openui.api.UIComponent buildUI() {
        if(settingsLayout==null) return profileControls.general(selectedTool(),this::chooseProfile,
                ToolHud.wheelDetail(authoritativeStack(),GadgetNBT.ToggleableSettings.PLACE_ON_TOP.getName(),
                GadgetNBT.ToggleableSettings.FUZZY.getName(),GadgetNBT.ToggleableSettings.AFFECT_TILES.getName()),height);
        if(MultitoolState.getActiveMode(authoritativeStack()) != selectedTool()) return com.nstut.openui.api.Ui.column(
                new com.nstut.openui.api.TextWidget("Waiting for profile sync..."));
        backButton=com.nstut.buildinggadgetsextra.client.ui.WorkshopView.toolsButton(()->navigate(this::showTools));
        int panelWidth=com.nstut.buildinggadgetsextra.client.ui.WorkshopView.panelWidth(width);
        profileControls.actions(selectedTool(),false,action -> navigate(()->openPanel(action)));
        return profileControls.root(editor().view.activeMode(selectedAction==null?"Area":Component.translatable(selectedAction.i18n()).getString()),
                editor().view,backButton,this::onClose,body->editor().view.modeGrid(body,panelWidth),
                panelWidth,editor().view.shaped()?null:profileRange,inlineModifiers==null?null:inlineModifiers.panel,toolSettings);
    }

    private void navigate(Runnable action) { if(toolSettings!=null && !toolSettings.flush()) return; if(inlineModifiers!=null) inlineModifiers.navigate(action,false); else action.run(); }

    private MultitoolMode selectedTool() {
        return navigation.selectedTool();
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
    @Override public boolean keyPressed(net.minecraft.client.input.KeyEvent event) {
        if (event.key()==256) { onClose(); return true; }
        if (minecraft!=null && minecraft.options.keyInventory.matches(event) && com.nstut.buildinggadgetsextra.client.ui.WorkshopView.inventoryBack(uiRuntime())) {
            if (navigation.page()!=MultitoolMenuState.Page.SUBMENU) { onClose(); return true; }
            navigate(()->{
                navigation.back();
                rememberedPage=MultitoolMenuState.Page.GENERAL;
                rebuildContextButtons();
            });
            return true;
        }
        if (event.key() == org.lwjgl.glfw.GLFW.GLFW_KEY_F6) {
            if (toolSettings != null && !toolSettings.flush()) return true;
            Runnable open = () -> openPanel(com.nstut.buildinggadgetsextra.client.ui.ProfileControls.Action.PRIMARY);
            if (inlineModifiers != null) inlineModifiers.navigate(open, true); else open.run();
            return true;
        }
        if(event.key()==257 && inlineModifiers!=null && inlineModifiers.enter()) return true;
        return super.keyPressed(event);
    }
    @Override public boolean mouseScrolled(double x,double y,double horizontal,double delta) {
        return super.mouseScrolled(x,y,horizontal,delta);
    }
}
