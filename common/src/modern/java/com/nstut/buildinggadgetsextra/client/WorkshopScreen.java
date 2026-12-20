package com.nstut.buildinggadgetsextra.client;

import com.nstut.buildinggadgetsextra.client.ui.WorkshopView;
import com.nstut.openui.api.UIComponent;
import com.nstut.openui.minecraft.UiScreen;

public final class WorkshopScreen extends UiScreen {
    private final WorkshopView view = new WorkshopView(false, this::rebuildUI, this::onClose, this::send,
            ClientStructureFiles.root(), ClientStructureFiles::loadLibrary,
            ClientStructureFiles::chooseLoad, ClientStructureFiles::chooseSave);

    WorkshopScreen() {
        super(net.minecraft.network.chat.Component.literal("Multitool workshop"));
        var player = net.minecraft.client.Minecraft.getInstance().player;
        if (player != null) view.restore(com.nstut.buildinggadgetsextra.workshop.Workshop.storedSettings(player.getMainHandItem()));
    }

    private void send(String action) {
        var connection = net.minecraft.client.Minecraft.getInstance().getConnection();
        if (connection != null) connection.sendCommand(action.isEmpty() ? "bge" : "bge " + action);
    }

    @Override protected int uiWidth() { return Math.min(width - 8, 472); }
    @Override protected int uiHeight() { return Math.min(height - 8, 300); }
    @Override protected int uiLeft() { return (width - uiWidth()) / 2; }
    @Override protected int uiTop() { return (height - uiHeight()) / 2; }
    @Override protected UIComponent buildUI() { return view.build(uiWidth(), uiHeight()); }
    @Override public boolean isPauseScreen() { return false; }
}
