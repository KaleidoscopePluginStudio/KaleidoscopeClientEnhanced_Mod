package ict.minesunshineone.kaleido.enhanced;

import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.multiplayer.ClientPacketListener;

/** Tavern Shaker Active Progress Bar renderer for MC 1.21.1-1.21.11. */
public final class ShakerUseOverlay {
    private static final Object SHAKER_TEXTURE = HudTextures.of(ShakerUseState.NS, ShakerUseState.PATH);

    private ShakerUseOverlay() { }

    public static void receive(ClientPacketListener listener, byte[] data) {
        ShakerUseState.receive(listener, data);
    }

    public static void tick() {
        ShakerUseState.tick();
    }

    public static void clear(ClientPacketListener listener) {
        ShakerUseState.clear(listener);
    }

    public static void render(GuiGraphics graphics, DeltaTracker delta) {
        int offsetX = ShakerUseState.cursorOffset(Minecraft.getInstance(), delta.getGameTimeDeltaPartialTick(false));
        if (offsetX < 0) {
            return;
        }
        int trackX = graphics.guiWidth() / 2 - 91;
        int trackY = graphics.guiHeight() / 2 + 32;
        GuiCompat.blitTinted(graphics, SHAKER_TEXTURE, trackX, trackY, 0.0f, 0.0f, 181, 17, 256, 256, -1);
        GuiCompat.blitTinted(graphics, SHAKER_TEXTURE, trackX + offsetX, trackY - 6, 181.0f, 0.0f, 11, 13, 256, 256, -1);
    }
}
