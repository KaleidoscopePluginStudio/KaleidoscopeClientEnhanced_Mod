package ict.minesunshineone.kaleido.enhanced;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;

/** Zero-allocation GUI draw adapter for MC 26.1-26.3 (GuiGraphicsExtractor). */
final class GuiDraw {
    private static final Identifier EFFECT_BG_SPRITE = Identifier.withDefaultNamespace("hud/effect_background");

    private GuiDraw() { }

    static int width(Object g) {
        return ((GuiGraphicsExtractor) g).guiWidth();
    }

    static int height(Object g) {
        return ((GuiGraphicsExtractor) g).guiHeight();
    }

    static void nextStratum(Object g) {
        ((GuiGraphicsExtractor) g).nextStratum();
    }

    static void fill(Object g, int x0, int y0, int x1, int y1, int color) {
        ((GuiGraphicsExtractor) g).fill(x0, y0, x1, y1, color);
    }

    static void outline(Object g, int x, int y, int w, int h, int color) {
        ((GuiGraphicsExtractor) g).outline(x, y, w, h, color);
    }

    static void text(Object g, Font font, Component text, int x, int y, int color) {
        ((GuiGraphicsExtractor) g).text(font, text, x, y, color);
    }

    static void text(Object g, Font font, String text, int x, int y, int color) {
        ((GuiGraphicsExtractor) g).text(font, text, x, y, color);
    }

    static void fakeItem(Object g, ItemStack stack, int x, int y) {
        ((GuiGraphicsExtractor) g).fakeItem(stack, x, y);
    }

    static void itemDecorations(Object g, Font font, ItemStack stack, int x, int y, String text) {
        ((GuiGraphicsExtractor) g).itemDecorations(font, stack, x, y, text);
    }

    static void blitEffectBackground(Object g, int x, int y) {
        ((GuiGraphicsExtractor) g).blitSprite(RenderPipelines.GUI_TEXTURED, EFFECT_BG_SPRITE, x, y, 24, 24);
    }

    static void blitTinted(Object g, Object texture, int x, int y,
                           float u, float v, int w, int h, int texW, int texH, int argb) {
        if (texture instanceof Identifier id) {
            ((GuiGraphicsExtractor) g).blit(RenderPipelines.GUI_TEXTURED, id, x, y, u, v, w, h, texW, texH, argb);
        }
    }

    static void blitHotBadge(Object g, Object texture, int x, int y) {
        if (texture instanceof Identifier id) {
            ((GuiGraphicsExtractor) g).blit(RenderPipelines.GUI_TEXTURED, id, x, y, 0.0f, 0.0f, 16, 16, 64, 64, 64, 64);
        }
    }
}
