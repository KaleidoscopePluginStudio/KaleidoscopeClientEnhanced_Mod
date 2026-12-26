package ict.minesunshineone.kaleido.enhanced;

import ict.minesunshineone.kaleido.enhanced.wire.EffectStatusLayout;
import ict.minesunshineone.kaleido.enhanced.wire.EnhancedMath;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.LerpingBossEvent;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.effect.MobEffectInstance;

import java.util.Collection;
import java.util.List;

/** Unified top-right MobEffect HUD renderer for MC 1.21.1-1.21.11 (GuiGraphics). */
public final class CustomEffectHud {
    private CustomEffectHud() { }

    public static void receiveSync(ClientPacketListener listener, byte[] data) {
        CustomEffectState.receiveSync(listener, data);
    }

    public static void clear(ClientPacketListener listener) {
        CustomEffectState.clear(listener);
    }

    public static void tick() {
        CustomEffectState.tick();
    }

    public static boolean isEffectBossBar(Component title) {
        return CustomEffectState.isEffectBossBar(title);
    }

    public static Collection<LerpingBossEvent> filterOrdinaryBossBars(Collection<LerpingBossEvent> events) {
        return CustomEffectState.filterOrdinaryBossBars(events);
    }

    public static List<CustomEffectState.SyncedEffect> activeEffects(Collection<LerpingBossEvent> bossEvents) {
        return CustomEffectState.activeEffects(bossEvents);
    }

    public static MutableComponent resolveDisplayName(CustomEffectState.SyncedEffect effect, Minecraft mc) {
        return CustomEffectState.resolveDisplayName(effect, mc);
    }

    public static float computeBlinkAlpha(int remainingTicks) {
        return EffectStatusLayout.computeBlinkAlpha(remainingTicks);
    }

    public static void renderTopRightHud(GuiGraphics graphics, Minecraft mc, Collection<LerpingBossEvent> bossEvents) {
        if (!EnhancedConfig.get().vanillaTopRightEffectHud || mc.player == null || McCompat.currentScreenShowsEffects(mc)) {
            return;
        }
        CustomEffectState.EffectRows rows = CustomEffectState.activeRows(bossEvents);
        if (rows.isEmpty()) {
            return;
        }

        int vanillaBeneficial = 0;
        int vanillaHarmful = 0;
        for (MobEffectInstance inst : mc.player.getActiveEffects()) {
            if (!inst.showIcon()) {
                continue;
            }
            if (inst.getEffect().value().isBeneficial()) {
                vanillaBeneficial++;
            } else {
                vanillaHarmful++;
            }
        }

        int screenW = graphics.guiWidth();
        int baseY = mc.isDemo() ? 16 : 1;
        renderHudRow(graphics, mc, rows.row1(), vanillaBeneficial, screenW, baseY);
        renderHudRow(graphics, mc, rows.row2(), vanillaHarmful, screenW, baseY + 26);
    }

    private static void renderHudRow(GuiGraphics graphics, Minecraft mc, List<CustomEffectState.SyncedEffect> effects,
                                     int vanillaCount, int screenW, int rowY) {
        if (effects.isEmpty()) {
            return;
        }
        int rowWidth = EffectStatusLayout.customRowWidth(screenW, vanillaCount);
        int step = EffectStatusLayout.rowStep(effects.size(), rowWidth);

        for (int i = 0; i < effects.size(); i++) {
            CustomEffectState.SyncedEffect effect = effects.get(i);
            int x = EffectStatusLayout.slotX(rowWidth, i + 1, step);
            if (x < 1) {
                break;
            }
            GuiCompat.blitEffectBackground(graphics, x, rowY);
            float alpha = EffectStatusLayout.computeBlinkAlpha(effect.remainingTicks);
            drawEffectIcon(graphics, mc, mc.font, effect, x + 3, rowY + 3, EnhancedMath.argbWhite(alpha));
        }
    }

    public static void drawEffectIcon(GuiGraphics graphics, Minecraft mc, Font font,
                                      CustomEffectState.SyncedEffect effect, int x, int y, float alpha) {
        drawEffectIcon(graphics, mc, font, effect, x, y, EnhancedMath.argbWhite(alpha));
    }

    public static void drawEffectIcon(GuiGraphics graphics, Minecraft mc, Font font,
                                      CustomEffectState.SyncedEffect effect, int x, int y, int tintArgb) {
        Object texture = HudTextures.effect(mc, effect.idString, effect.namespace, effect.path);
        if (texture != null) {
            GuiCompat.blitTinted(graphics, texture, x, y, 0.0f, 0.0f, 18, 18, 18, 18, tintArgb);
            return;
        }
        if (effect.fallbackIcon != null && McCompat.hasCustomGlyphFont(effect.fallbackIcon)) {
            graphics.drawString(font, effect.fallbackIcon, x + 3, y + 4, tintArgb);
            return;
        }
        int rgb = effect.rgbColor >= 0 ? effect.rgbColor : 0xD4A75A;
        int alpha = (tintArgb >>> 24) & 0xFF;
        int fill = (alpha << 24) | (rgb & 0x00FFFFFF);
        graphics.fill(x + 4, y + 4, x + 14, y + 14, fill);
    }
}
