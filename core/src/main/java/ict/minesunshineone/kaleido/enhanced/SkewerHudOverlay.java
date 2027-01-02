package ict.minesunshineone.kaleido.enhanced;

import ict.minesunshineone.kaleido.enhanced.wire.EnhancedMath;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;

import static ict.minesunshineone.kaleido.enhanced.SkewerHudState.*;

/** Grilling skewer eating HUD & recipe binder renderer across MC 1.21-26.3. */
public final class SkewerHudOverlay {
    private static final Object BASE = HudTextures.of(NS, BASE_PATH);
    private static final Object YELLOW = HudTextures.of(NS, YELLOW_PATH);
    private static final Object GREEN = HudTextures.of(NS, GREEN_PATH);
    private static final Object ATLAS = HudTextures.of(NS, ATLAS_PATH);

    private SkewerHudOverlay() { }

    public static void render(Object graphics, DeltaTracker delta) {
        var recipe = BinderHud.current();
        if (recipe != null) {
            var font = Minecraft.getInstance().font;
            int screenW = GuiDraw.width(graphics);
            int center = screenW / 2;
            int y = GuiDraw.height(graphics) - 91;
            var layout = BinderHud.layout(recipe, screenW);
            int half = layout.halfWidth();
            GuiDraw.fill(graphics, center - half, y - 6, center + half, y + 27, 0xee30231b);
            GuiDraw.fill(graphics, center - half, y - 6, center + half, y - 5, 0xffe5b76c);
            GuiDraw.fill(graphics, center - half + 6, y + 11, center + half - 6, y + 12, 0x665f4834);
            GuiDraw.text(graphics, font, layout.title(), center - layout.titleWidth() / 2, y, 0xffffefd0);
            GuiDraw.text(graphics, font, layout.controls(), center - layout.controlsWidth() / 2, y + 15, 0xffe5bb83);
            return;
        }
        Frame frame = SkewerHudState.prepareFrame(GuiDraw.width(graphics), GuiDraw.height(graphics), delta);
        if (frame == null) {
            return;
        }
        GuiDraw.blitTinted(graphics, BASE, frame.x(), frame.y(), 0.0f, 0.0f, WIDTH, HEIGHT, WIDTH, HEIGHT, -1);
        if (frame.fill() > 0) {
            Object bar = frame.ready() ? GREEN : YELLOW;
            GuiDraw.blitTinted(graphics, bar, frame.x(), frame.y(), 0.0f, 0.0f, frame.fill(), HEIGHT, WIDTH, HEIGHT, -1);
        }
        int atlasWidth = frame.atlasWidth();
        int atlasHeight = frame.atlasHeight();
        if (atlasWidth != 16 * ICON || atlasHeight <= 0 || atlasHeight % ICON != 0) {
            return;
        }
        for (Layer layer : frame.layers()) {
            int cell = layer.index() + (frame.ready() ? 0 : 1);
            int v = (cell / 16) * ICON;
            if (v >= atlasHeight) {
                continue;
            }
            int tint = frame.ready() ? layer.argb() : EnhancedMath.skewerDim(layer.argb());
            GuiDraw.blitTinted(graphics, ATLAS, frame.iconX(), frame.iconY(),
                    (cell % 16) * ICON, v, ICON, ICON, atlasWidth, atlasHeight, tint);
        }
    }
}
