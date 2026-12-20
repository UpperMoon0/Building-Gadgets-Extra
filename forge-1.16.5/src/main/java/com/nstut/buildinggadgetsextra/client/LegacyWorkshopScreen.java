package com.nstut.buildinggadgetsextra.client;

import com.nstut.buildinggadgetsextra.client.ui.WorkshopView;
import com.nstut.openui.api.UIComponent;
import com.nstut.openui.minecraft.UiScreen;

public final class LegacyWorkshopScreen extends UiScreen {
    final WorkshopView view = new WorkshopView(true, this::refresh, this::closeEditor, this::send,
            ClientStructureFiles.root(), ClientStructureFiles::loadLibrary,
            ClientStructureFiles::chooseLoad, ClientStructureFiles::chooseSave);

    private void refresh() {
        if (uiRuntime()!=null) uiRuntime().setViewport(uiLeft(),uiTop(),uiWidth(),uiHeight());
        rebuildUI();
    }
    private void closeEditor() { super.onClose(); }
    @Override public boolean keyPressed(int key,int scan,int modifiers) {
        if (key==256) { view.exitEditor(); return true; }
        if (minecraft!=null && minecraft.options.keyInventory.matches(key,scan) && com.nstut.buildinggadgetsextra.client.ui.WorkshopView.inventoryBack(uiRuntime())) { onClose(); return true; }
        return super.keyPressed(key,scan,modifiers);
    }
    @Override public void onClose() { view.back(); }

    LegacyWorkshopScreen(LegacyMultitoolScreen parent) {
        super(new net.minecraft.util.text.StringTextComponent("Multitool"));
        view.nativeModes(parent::nativeModes);
        view.tools(parent::showTools);
        view.modes(()->net.minecraft.client.Minecraft.getInstance().setScreen(parent));
        net.minecraft.client.entity.player.ClientPlayerEntity player = net.minecraft.client.Minecraft.getInstance().player;
        if (player == null) return;
        net.minecraft.item.ItemStack stack = player.getMainHandItem();
        view.profile(com.nstut.buildinggadgetsextra.item.MultitoolState.getActiveMode(stack));
        if (stack.hasTag()) view.restore(stack.getTag().getString(com.nstut.buildinggadgetsextra.LegacyWorkshop.key(stack)));
    }

    LegacyWorkshopScreen start(com.nstut.buildinggadgetsextra.client.ui.ProfileControls.Action action) {
        view.start(action);
        return this;
    }

    private void send(String action) {
        if (minecraft.player != null) minecraft.player.chat("/bge " + action);
    }

    @Override protected int uiWidth() { return Math.min(width - 8, WorkshopView.panelWidth(width)); }
    @Override protected int uiHeight() { return Math.min(height - 8, 300); }
    @Override protected int uiLeft() { return WorkshopView.centered()?(width-uiWidth())/2:width-uiWidth()-4; }
    @Override protected int uiTop() { return (height - uiHeight()) / 2; }
    @Override public void tick() { super.tick(); view.tick(); }
    boolean response(net.minecraft.util.text.ITextComponent msg) {
        return view.response(msg.getStyle().getInsertion(),msg.getString());
    }
    @Override protected UIComponent buildUI() { return view.build(uiWidth(), uiHeight()); }
    @Override public boolean isPauseScreen() { return false; }
}
