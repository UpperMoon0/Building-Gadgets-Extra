package com.nstut.buildinggadgetsextra.client.ui;

import com.nstut.openui.controls.IconWidget;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.resources.ResourceLocation;

final class WorkshopIcons {
    private WorkshopIcons() {}

    static IconWidget create(String namespace, String path, int source, int size) {
        ResourceLocation texture = ResourceLocation.fromNamespaceAndPath(namespace, path);
        // The plain GuiGraphics texture blit does not enable alpha blending.
        return IconWidget.custom(size, graphics -> {
            graphics.flush();
            RenderSystem.enableBlend();
            RenderSystem.defaultBlendFunc();
            try {
                graphics.blit(texture, 0, 0, size, size, 0, 0, source, source, source, source);
            } finally {
                RenderSystem.disableBlend();
            }
        });
    }
}
