package com.nstut.buildinggadgetsextra.client;

import com.nstut.openui.minecraft.UiScreen;
import net.minecraft.network.chat.Component;

abstract class EditorScreen extends UiScreen {
    EditorScreen(Component title) { super(title); }
    abstract void exitToWorld();

    @Override public boolean keyPressed(int key,int scan,int modifiers) {
        if (key==256) { exitToWorld(); return true; }
        if (minecraft!=null && minecraft.options.keyInventory.matches(key,scan) && com.nstut.buildinggadgetsextra.client.ui.WorkshopView.inventoryBack(uiRuntime())) { onClose(); return true; }
        return super.keyPressed(key,scan,modifiers);
    }
}
