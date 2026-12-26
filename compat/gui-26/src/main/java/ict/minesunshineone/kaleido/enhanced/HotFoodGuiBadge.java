package ict.minesunshineone.kaleido.enhanced;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;

/** Grilling HotFoodGuiBadge renderer for MC 26.1-26.3 (zero-copy cached NBT check). */
public final class HotFoodGuiBadge {
    private static final Identifier BADGE_TEXTURE = Identifier.fromNamespaceAndPath(
            HotFoodGuiBadgeCache.BADGE_NAMESPACE, HotFoodGuiBadgeCache.BADGE_PATH);

    private HotFoodGuiBadge() { }

    public static void extractBadge(GuiGraphicsExtractor graphics, ItemStack stack, int x, int y) {
        if (stack == null || stack.isEmpty() || !EnhancedConfig.get().hotFoodBadgeEnabled) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (!HotFoodGuiBadgeCache.isHot(mc, stack)) {
            return;
        }
        if (!HudTextures.present(mc, BADGE_TEXTURE)) {
            return;
        }
        graphics.blit(RenderPipelines.GUI_TEXTURED, BADGE_TEXTURE, x, y, 0.0f, 0.0f, 16, 16, 64, 64, 64, 64);
    }
}
