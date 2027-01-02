package ict.minesunshineone.kaleido.enhanced;

import net.minecraft.client.Minecraft;

/** Cookery Trash Can seat overlay renderer across MC 1.21-26.3. */
public final class TrashCanClientEffect {
    private TrashCanClientEffect() { }

    public static void renderOverlay(Object graphics) {
        Object texture = TrashCanState.activeTexture(Minecraft.getInstance());
        if (texture == null) {
            return;
        }
        int w = GuiDraw.width(graphics);
        int h = GuiDraw.height(graphics);
        GuiDraw.blitTinted(graphics, texture, 0, 0, 0.0f, 0.0f, w, h, w, h, -1);
    }
}
