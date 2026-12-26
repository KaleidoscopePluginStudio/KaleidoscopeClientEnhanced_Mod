package ict.minesunshineone.kaleido.enhanced;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.world.item.ItemStack;

/** Grilling HotFoodGuiBadge renderer for MC 1.21.1-1.21.11 (zero-copy cached NBT check). */
public final class HotFoodGuiBadge {
    private static final Object BADGE_TEXTURE = HudTextures.of(
            HotFoodGuiBadgeCache.BADGE_NAMESPACE, HotFoodGuiBadgeCache.BADGE_PATH);

    private HotFoodGuiBadge() { }

    public static void renderBadge(GuiGraphics graphics, ItemStack stack, int x, int y) {
        if (stack == null || stack.isEmpty() || !EnhancedConfig.get().hotFoodBadgeEnabled) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (!HotFoodGuiBadgeCache.isHot(mc, stack)) {
            return;
        }
        if (!HudTextures.presentTexture(mc, BADGE_TEXTURE)) {
            return;
        }
        GuiCompat.blitHotBadge(graphics, BADGE_TEXTURE, x, y);
    }
}
