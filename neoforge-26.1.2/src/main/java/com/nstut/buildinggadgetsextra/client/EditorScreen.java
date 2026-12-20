package com.nstut.buildinggadgetsextra.client;

import com.nstut.openui.minecraft.UiScreen;
import net.minecraft.network.chat.Component;

abstract class EditorScreen extends UiScreen {
    EditorScreen(Component title) { super(title); }
    abstract void exitToWorld();

    @Override public boolean keyPressed(net.minecraft.client.input.KeyEvent event) {
        if (event.key()==256) { exitToWorld(); return true; }
        if (minecraft!=null && minecraft.options.keyInventory.matches(event) && com.nstut.buildinggadgetsextra.client.ui.WorkshopView.inventoryBack(uiRuntime())) { onClose(); return true; }
        return super.keyPressed(event);
    }
}
