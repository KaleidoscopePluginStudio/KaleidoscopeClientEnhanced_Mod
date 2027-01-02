package ict.minesunshineone.kaleido.enhanced;

import ict.minesunshineone.kaleido.enhanced.wire.EffectStatusLayout;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.components.LerpingBossEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.world.effect.MobEffectInstance;

import java.util.Collection;

/** Shared row-rendering loop for modern (1.21.11–26.3) EffectInventoryMixin implementations. */
public final class EffectInventoryHelper {
    private EffectInventoryHelper() { }

    @FunctionalInterface
    public interface BackgroundDrawer {
        int draw(Font font, Component name, Component time, int x, int y, boolean ambient, int width);
    }

    @FunctionalInterface
    public interface TextDrawer {
        void draw(Component name, Component time, Font font, int x, int y, int width, int spacing, int mouseX, int mouseY);
    }

    @FunctionalInterface
    public interface VanillaIconDrawer {
        void draw(MobEffectInstance effect, int x, int y);
    }

    public static boolean renderModern(Object graphics, Minecraft mc, Font font, int screenWidth,
                                       int x, int yStart, int mouseX, int mouseY,
                                       Collection<LerpingBossEvent> bossEvents, EffectInventoryCache panel,
                                       BackgroundDrawer background, TextDrawer textDrawer, VanillaIconDrawer vanillaIcon) {
        int right = screenWidth - x;
        if (right < 32) {
            return false;
        }
        var extra = CustomEffectState.activeEffects(bossEvents);
        if (extra.isEmpty()) {
            return false;
        }
        float tickRate = mc.level.tickRateManager().tickrate();
        var normal = panel.prepare(mc, extra, tickRate);
        int spacing = EffectStatusLayout.inventorySpacing(normal.size() + extra.size());
        int width = right >= 120 ? right - 7 : 32;
        int y = yStart;

        for (int i = 0; i < normal.size(); i++) {
            var row = normal.get(i);
            MobEffectInstance effect = row.effect();
            Component name = row.text().name();
            Component clock = row.text().clock();
            int box = background.draw(font, name, clock, x, y, effect.isAmbient(), width);
            textDrawer.draw(name, clock, font, x, y, box, spacing, mouseX, mouseY);
            vanillaIcon.draw(effect, x + 7, y + 7);
            y += spacing;
        }
        for (int i = 0; i < extra.size(); i++) {
            CustomEffectState.SyncedEffect effect = extra.get(i);
            var text = panel.custom(i);
            Component name = text.name();
            Component clock = text.clock();
            int box = background.draw(font, name, clock, x, y, false, width);
            textDrawer.draw(name, clock, font, x, y, box, spacing, mouseX, mouseY);
            CustomEffectHud.drawEffectIcon(graphics, mc, font, effect, x + 7, y + 7, -1);
            y += spacing;
        }
        return true;
    }
}
