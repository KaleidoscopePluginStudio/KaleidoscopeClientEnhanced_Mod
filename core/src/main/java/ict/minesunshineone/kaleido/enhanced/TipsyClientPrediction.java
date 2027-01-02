package ict.minesunshineone.kaleido.enhanced;

import ict.minesunshineone.kaleido.enhanced.wire.EnhancedMath;
import net.minecraft.util.Mth;

/** Tavern slightly_tipsy warm-amber vignette renderer across MC 1.21-26.3. */
public final class TipsyClientPrediction {
    private TipsyClientPrediction() { }

    public static void renderVignette(Object graphics, float partialTick) {
        float alpha = TipsyState.currentVignetteAlpha(partialTick);
        if (alpha <= 0.0f) {
            return;
        }
        int w = GuiDraw.width(graphics);
        int h = GuiDraw.height(graphics);
        int bands = 10;
        int maxEdgeX = Math.max(18, w / 6);
        int maxEdgeY = Math.max(14, h / 6);
        for (int i = 0; i < bands; i++) {
            float frac = 1.0f - (i / (float) bands);
            int a = Mth.clamp(Math.round(alpha * frac * frac * 0.28f * 255.0f), 0, 255);
            if (a <= 0) {
                continue;
            }
            int color = EnhancedMath.argb(a, 255, 184, 92);
            int dx0 = (i * maxEdgeX) / bands;
            int dx1 = ((i + 1) * maxEdgeX) / bands;
            int dy0 = (i * maxEdgeY) / bands;
            int dy1 = ((i + 1) * maxEdgeY) / bands;
            GuiDraw.fill(graphics, dx0, dy0, w - dx0, dy1, color);
            GuiDraw.fill(graphics, dx0, h - dy1, w - dx0, h - dy0, color);
            GuiDraw.fill(graphics, dx0, dy1, dx1, h - dy1, color);
            GuiDraw.fill(graphics, w - dx1, dy1, w - dx0, h - dy1, color);
        }
    }
}
