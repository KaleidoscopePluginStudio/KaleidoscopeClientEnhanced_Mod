package ict.minesunshineone.kaleido.enhanced;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

/** Zero-allocation GUI draw adapter for MC 1.21.1-1.21.11 (GuiGraphics). */
final class GuiDraw {
    private GuiDraw() { }

    static int width(Object g) {
        return ((GuiGraphics) g).guiWidth();
    }

    static int height(Object g) {
        return ((GuiGraphics) g).guiHeight();
    }

    static void nextStratum(Object g) {
        GuiCompat.nextStratum((GuiGraphics) g);
    }

    static void fill(Object g, int x0, int y0, int x1, int y1, int color) {
        ((GuiGraphics) g).fill(x0, y0, x1, y1, color);
    }

    static void outline(Object g, int x, int y, int w, int h, int color) {
        GuiGraphics graphics = (GuiGraphics) g;
        graphics.fill(x, y, x + w, y + 1, color);
        graphics.fill(x, y + h - 1, x + w, y + h, color);
        graphics.fill(x, y + 1, x + 1, y + h - 1, color);
        graphics.fill(x + w - 1, y + 1, x + w, y + h - 1, color);
    }

    static void text(Object g, Font font, Component text, int x, int y, int color) {
        ((GuiGraphics) g).drawString(font, text, x, y, color);
    }

    static void text(Object g, Font font, String text, int x, int y, int color) {
        ((GuiGraphics) g).drawString(font, text, x, y, color);
    }

    static void fakeItem(Object g, ItemStack stack, int x, int y) {
        ((GuiGraphics) g).renderFakeItem(stack, x, y);
    }

    static void itemDecorations(Object g, Font font, ItemStack stack, int x, int y, String text) {
        ((GuiGraphics) g).renderItemDecorations(font, stack, x, y, text);
    }

    static void blitEffectBackground(Object g, int x, int y) {
        GuiCompat.blitEffectBackground((GuiGraphics) g, x, y);
    }

    static void blitTinted(Object g, Object texture, int x, int y,
                           float u, float v, int w, int h, int texW, int texH, int argb) {
        GuiCompat.blitTinted((GuiGraphics) g, texture, x, y, u, v, w, h, texW, texH, argb);
    }

    static void blitHotBadge(Object g, Object texture, int x, int y) {
        GuiCompat.blitHotBadge((GuiGraphics) g, texture, x, y);
    }
}
