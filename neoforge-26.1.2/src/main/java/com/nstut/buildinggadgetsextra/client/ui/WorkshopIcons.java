package com.nstut.buildinggadgetsextra.client.ui;

import com.nstut.openui.controls.IconWidget;

final class WorkshopIcons {
    private WorkshopIcons() {}

    static IconWidget create(String namespace, String path, int source, int size) {
        return IconWidget.texture(namespace, path, source, source).size(size);
    }
}
