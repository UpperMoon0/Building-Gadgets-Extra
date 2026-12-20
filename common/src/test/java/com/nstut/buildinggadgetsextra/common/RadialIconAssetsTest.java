package com.nstut.buildinggadgetsextra.common;

import org.junit.jupiter.api.Test;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.InputStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

class RadialIconAssetsTest {
    @Test
    void everyRadialIconMatchesItsDeclaredSourceSize() throws Exception {
        assertIcon("array",16);
        assertIcon("radial",16);
        assertIcon("mirror_horizontal");
        assertIcon("mirror_vertical");
        assertIcon("save");
        assertIcon("load");
        assertIcon("build");
        assertIcon("delete");
        assertIcon("exchange");
        assertIcon("cut", RadialIconLayout.MODERN_SETTING_ICON_SIZE);
    }

    @Test
    void compactModifierIconsHaveOnlyOpaqueWhiteAndTransparentPixels() throws Exception {
        for(String name:new String[]{"array","radial"}) {
            try(InputStream input=getClass().getResourceAsStream("/assets/buildinggadgetsextra/textures/gui/setting/"+name+".png")) {
                BufferedImage image=ImageIO.read(input);int opaque=0;
                for(int y=0;y<16;y++) for(int x=0;x<16;x++) {
                    int pixel=image.getRGB(x,y),alpha=pixel>>>24;
                    org.junit.jupiter.api.Assertions.assertTrue(alpha==0 || pixel==0xFFFFFFFF,"antialiased/detail pixel in "+name);
                    if(alpha==255) opaque++;
                }
                org.junit.jupiter.api.Assertions.assertTrue(opaque>=24 && opaque<=128,"icon must remain a readable sparse silhouette");
            }
        }
    }

    @Test
    void workshopArtHasFilteredEdgesAndNoDarkFringe() throws Exception {
        String[] icons = {
            "air", "arc", "axis", "bezier", "chain", "check", "cone",
            "crop", "cube", "cylinder", "ellipse", "ellipsoid", "energy", "eye", "family",
            "files", "filter", "grid", "limits", "line", "load", "lock",
            "move", "palette", "path", "pin", "pivot", "pyramid", "ramp",
            "redo", "remove", "rotate", "save", "search", "show", "stamp", "star",
            "swap", "tag", "target", "tools", "undo", "wall"
        };
        for (String name : icons) {
            String path = "/assets/buildinggadgetsextra/textures/gui/workshop/" + name + ".png";
            BufferedImage image = readIcon(path, 192);
            try (InputStream meta = getClass().getResourceAsStream(path + ".mcmeta")) {
                assertNotNull(meta, path);
                java.util.Scanner scanner = new java.util.Scanner(meta, "UTF-8").useDelimiter("\\A");
                org.junit.jupiter.api.Assertions.assertTrue(scanner.next().replaceAll("\\s+", "")
                        .contains("\"blur\":true"), path);
            }
            boolean translucent = false;
            for (int y=0; y<image.getHeight(); y++) for (int x=0; x<image.getWidth(); x++) {
                int pixel=image.getRGB(x,y), alpha=pixel>>>24;
                if (alpha==0 || alpha==255) continue;
                translucent=true;
                int brightest=Math.max((pixel>>16)&255,Math.max((pixel>>8)&255,pixel&255));
                org.junit.jupiter.api.Assertions.assertTrue(brightest>75, path);
            }
            org.junit.jupiter.api.Assertions.assertTrue(translucent, path);
        }
    }

    private static void assertIcon(String name) throws Exception {
        assertIcon(name, RadialIconLayout.SOURCE_TEXTURE_SIZE);
    }

    private static void assertIcon(String name, int sourceSize) throws Exception {
        String path = "/assets/buildinggadgetsextra/textures/gui/setting/" + name + ".png";
        readIcon(path, sourceSize);
    }

    private static BufferedImage readIcon(String path, int sourceSize) throws Exception {
        try (InputStream input = RadialIconAssetsTest.class.getResourceAsStream(path)) {
            assertNotNull(input, path);
            BufferedImage image = ImageIO.read(input);
            assertNotNull(image, path);
            assertEquals(sourceSize, image.getWidth(), path + " width");
            assertEquals(sourceSize, image.getHeight(), path + " height");
            return image;
        }
    }
}
