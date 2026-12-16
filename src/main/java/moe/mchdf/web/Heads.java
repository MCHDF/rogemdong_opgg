package moe.mchdf.web;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;

/**
 * Cuts a player's face out of their skin: the 8x8 front of the head with the hat layer over it, drawn as hard
 * 8-pixel blocks so it stays crisp at any size that is a multiple of 8.
 */
public final class Heads {

    /** Side of the served image; each skin pixel becomes an 8x8 block. */
    public static final int SIZE = 64;

    /** Returns the face as a PNG, or null when the bytes are not a usable skin. */
    public static byte[] face(byte[] skinPng) {
        try {
            BufferedImage skin = ImageIO.read(new ByteArrayInputStream(skinPng));
            if (skin == null || skin.getWidth() < 64 || skin.getHeight() < 32 || skin.getWidth() % 64 != 0) {
                return null;
            }
            int unit = skin.getWidth() / 64; // 1 for normal skins, 2+ for HD ones
            boolean hat = hasHat(skin, unit);
            int block = SIZE / 8;
            BufferedImage out = new BufferedImage(SIZE, SIZE, BufferedImage.TYPE_INT_RGB);
            for (int y = 0; y < 8; y++) {
                for (int x = 0; x < 8; x++) {
                    int color = skin.getRGB((8 + x) * unit, (8 + y) * unit) & 0xFFFFFF;
                    if (hat) {
                        color = over(skin.getRGB((40 + x) * unit, (8 + y) * unit), color);
                    }
                    for (int dy = 0; dy < block; dy++) {
                        for (int dx = 0; dx < block; dx++) {
                            out.setRGB(x * block + dx, y * block + dy, color);
                        }
                    }
                }
            }
            ByteArrayOutputStream bytes = new ByteArrayOutputStream();
            ImageIO.write(out, "png", bytes);
            return bytes.toByteArray();
        } catch (IOException | RuntimeException e) {
            return null;
        }
    }

    /**
     * Old skins without an alpha channel fill the unused hat area with one solid color; drawing that would hide
     * the face, so a hat that is fully opaque and a single color counts as no hat.
     */
    private static boolean hasHat(BufferedImage skin, int unit) {
        int first = skin.getRGB(40 * unit, 8 * unit);
        boolean uniform = true;
        boolean anyVisible = false;
        for (int y = 0; y < 8; y++) {
            for (int x = 0; x < 8; x++) {
                int argb = skin.getRGB((40 + x) * unit, (8 + y) * unit);
                if (argb != first) uniform = false;
                if ((argb >>> 24) != 0) anyVisible = true;
            }
        }
        return anyVisible && !(uniform && (first >>> 24) == 0xFF);
    }

    /** Alpha-blends a hat pixel over a face pixel. */
    private static int over(int top, int bottom) {
        int a = top >>> 24;
        if (a == 0) return bottom;
        if (a == 255) return top & 0xFFFFFF;
        int r = ((top >> 16 & 0xFF) * a + (bottom >> 16 & 0xFF) * (255 - a)) / 255;
        int g = ((top >> 8 & 0xFF) * a + (bottom >> 8 & 0xFF) * (255 - a)) / 255;
        int b = ((top & 0xFF) * a + (bottom & 0xFF) * (255 - a)) / 255;
        return r << 16 | g << 8 | b;
    }

    private Heads() {
    }
}
