package ict.minesunshineone.kaleido.enhanced;

import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;

/** Tavern Shaker Active Progress Bar renderer across MC 1.21-26.3. */
public final class ShakerUseOverlay {
    private static final Object SHAKER_TEXTURE = HudTextures.of(ShakerUseState.NS, ShakerUseState.PATH);

    private ShakerUseOverlay() { }

    public static void render(Object graphics, DeltaTracker delta) {
        int offsetX = ShakerUseState.cursorOffset(Minecraft.getInstance(), delta.getGameTimeDeltaPartialTick(false));
        if (offsetX < 0) {
            return;
        }
        int trackX = GuiDraw.width(graphics) / 2 - 91;
        int trackY = GuiDraw.height(graphics) / 2 + 32;
        GuiDraw.blitTinted(graphics, SHAKER_TEXTURE, trackX, trackY, 0.0f, 0.0f, 181, 17, 256, 256, -1);
        GuiDraw.blitTinted(graphics, SHAKER_TEXTURE, trackX + offsetX, trackY - 6, 181.0f, 0.0f, 11, 13, 256, 256, -1);
    }
}
