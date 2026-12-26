package ict.minesunshineone.kaleido.enhanced;

import ict.minesunshineone.kaleido.enhanced.wire.EnhancedMath;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

import static ict.minesunshineone.kaleido.enhanced.SkewerHudState.*;

/** Grilling skewer eating HUD renderer for MC 26.1-26.3. */
public final class SkewerHudOverlay {
    private static final Identifier BASE = Identifier.fromNamespaceAndPath(NS, BASE_PATH);
    private static final Identifier YELLOW = Identifier.fromNamespaceAndPath(NS, YELLOW_PATH);
    private static final Identifier GREEN = Identifier.fromNamespaceAndPath(NS, GREEN_PATH);
    private static final Identifier ATLAS = Identifier.fromNamespaceAndPath(NS, ATLAS_PATH);

    private SkewerHudOverlay() { }

    public static void clear() {
        SkewerHudState.clear();
    }

    public static boolean receive(ClientPacketListener connection, Component text) {
        return SkewerHudState.receive(connection, text);
    }

    public static void extract(GuiGraphicsExtractor graphics, DeltaTracker delta) {
        var recipe = BinderHud.current();
        if (recipe != null) {
            var font = net.minecraft.client.Minecraft.getInstance().font;
            int center = graphics.guiWidth() / 2;
            int y = graphics.guiHeight() - 79;
            var label = font.substrByWidth(recipe, Math.max(1, graphics.guiWidth() - 38));
            int left = center - font.width(label) / 2;
            graphics.fill(left - 9, y - 6, graphics.guiWidth() - left + 9, y + 15, 0xee30231b);
            graphics.fill(left - 9, y - 6, graphics.guiWidth() - left + 9, y - 5, 0xffe5b76c);
            graphics.text(font, label.getString(), left, y, 0xffffefd0);
            return;
        }
        Frame frame = SkewerHudState.prepareFrame(graphics.guiWidth(), graphics.guiHeight(), delta);
        if (frame == null) {
            return;
        }
        graphics.blit(RenderPipelines.GUI_TEXTURED, BASE, frame.x(), frame.y(), 0, 0, WIDTH, HEIGHT, WIDTH, HEIGHT);
        if (frame.fill() > 0) {
            graphics.blit(RenderPipelines.GUI_TEXTURED, frame.ready() ? GREEN : YELLOW,
                    frame.x(), frame.y(), 0, 0, frame.fill(), HEIGHT, WIDTH, HEIGHT);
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
            graphics.blit(RenderPipelines.GUI_TEXTURED, ATLAS, frame.iconX(), frame.iconY(),
                    (cell % 16) * ICON, v, ICON, ICON, atlasWidth, atlasHeight, tint);
        }
    }
}
