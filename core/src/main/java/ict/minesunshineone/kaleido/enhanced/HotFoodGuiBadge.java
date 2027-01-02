package ict.minesunshineone.kaleido.enhanced;

import net.minecraft.client.Minecraft;
import net.minecraft.world.item.ItemStack;

/** Grilling HotFoodGuiBadge renderer across MC 1.21-26.3 (zero-copy cached NBT & texture presence check). */
public final class HotFoodGuiBadge {
    private static final Object BADGE_TEXTURE = HudTextures.of(
            HotFoodGuiBadgeCache.BADGE_NAMESPACE, HotFoodGuiBadgeCache.BADGE_PATH);
    // 0 = unknown, 1 = present, -1 = absent
    private static byte badgePresent;

    private HotFoodGuiBadge() { }

    public static void invalidateResources() {
        badgePresent = 0;
    }

    public static void renderBadge(Object graphics, ItemStack stack, int x, int y) {
        if (stack == null || stack.isEmpty() || !EnhancedConfig.get().hotFoodBadgeEnabled) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (!HotFoodGuiBadgeCache.isHot(mc, stack)) {
            return;
        }
        byte present = badgePresent;
        if (present == 0) {
            present = HudTextures.presentTexture(mc, BADGE_TEXTURE) ? (byte) 1 : (byte) -1;
            badgePresent = present;
        }
        if (present < 0) {
            return;
        }
        GuiDraw.blitHotBadge(graphics, BADGE_TEXTURE, x, y);
    }
}
