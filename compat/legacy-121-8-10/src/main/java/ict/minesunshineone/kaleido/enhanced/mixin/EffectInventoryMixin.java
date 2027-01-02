package ict.minesunshineone.kaleido.enhanced.mixin;

import ict.minesunshineone.kaleido.enhanced.BossEventsAccessor;
import ict.minesunshineone.kaleido.enhanced.CustomEffectHud;
import ict.minesunshineone.kaleido.enhanced.CustomEffectState;
import ict.minesunshineone.kaleido.enhanced.EffectInventoryCache;
import ict.minesunshineone.kaleido.enhanced.EnhancedConfig;
import ict.minesunshineone.kaleido.enhanced.wire.EffectStatusLayout;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.EffectsInInventory;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.effect.MobEffectInstance;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.gen.Invoker;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.List;
import java.util.Optional;

/** Merges synced effects cleanly into the vanilla 1.21.8 EffectsInInventory panel. */
@Mixin(EffectsInInventory.class)
abstract class EffectInventoryMixin {
    @Shadow @Final private static ResourceLocation EFFECT_BACKGROUND_LARGE_SPRITE;
    @Shadow @Final private static ResourceLocation EFFECT_BACKGROUND_SMALL_SPRITE;
    @Shadow @Final private AbstractContainerScreen<?> screen;
    @Shadow @Final private Minecraft minecraft;
    @Shadow private MobEffectInstance hoveredEffect;

    @Unique private List<Component> kaleido$hoveredCustomTooltip;

    @Unique private EffectInventoryCache kaleido$panel;

    @Invoker("getEffectName")
    abstract Component kaleido$nativeName(MobEffectInstance effect);

    @Inject(method = "renderEffects", at = @At("HEAD"), cancellable = true)
    private void kaleido$mergeEffects(GuiGraphics graphics, int mouseX, int mouseY, CallbackInfo ci) {
        this.kaleido$hoveredCustomTooltip = null;
        if (!EnhancedConfig.get().inventoryEffectPanelEnabled || this.minecraft.player == null || this.minecraft.level == null) {
            return;
        }
        EffectInventoryScreenAccessor geom = (EffectInventoryScreenAccessor) this.screen;
        int x = geom.kaleido$left() + geom.kaleido$canvasWidth() + 2;
        int available = this.screen.width - x;
        if (available < 32) {
            return;
        }
        var bossEvents = ((BossEventsAccessor) this.minecraft.gui.getBossOverlay()).kaleido$allBossEvents();
        var extra = CustomEffectState.activeEffects(bossEvents);
        if (extra.isEmpty()) {
            return;
        }

        this.hoveredEffect = null;
        if (this.kaleido$panel == null) {
            this.kaleido$panel = new EffectInventoryCache(this::kaleido$nativeName);
        }
        float tickRate = this.minecraft.level.tickRateManager().tickrate();
        var normal = this.kaleido$panel.prepare(this.minecraft, extra, tickRate);
        int total = normal.size() + extra.size();
        boolean fullSize = available >= 120;
        int spacing = EffectStatusLayout.inventorySpacing(total);
        int y = geom.kaleido$top();
        Font font = this.screen.getFont();

        for (int i = 0; i < normal.size(); i++) {
            var row = normal.get(i);
            MobEffectInstance effect = row.effect();
            Component name = row.text().name();
            Component clock = row.text().clock();
            if (fullSize) {
                graphics.blitSprite(RenderPipelines.GUI_TEXTURED, EFFECT_BACKGROUND_LARGE_SPRITE, x, y, 120, 32);
            } else {
                graphics.blitSprite(RenderPipelines.GUI_TEXTURED, EFFECT_BACKGROUND_SMALL_SPRITE, x, y, 32, 32);
            }
            graphics.blitSprite(RenderPipelines.GUI_TEXTURED, Gui.getMobEffectSprite(effect.getEffect()),
                    x + (fullSize ? 6 : 7), y + 7, 18, 18);
            if (fullSize) {
                graphics.drawString(font, name, x + 10 + 18, y + 6, -1);
                graphics.drawString(font, clock, x + 10 + 18, y + 6 + 10, 0xFF7F7F7F);
            } else if (mouseX >= x && mouseX <= x + 33 && mouseY >= y && mouseY <= y + spacing) {
                this.hoveredEffect = effect;
                this.kaleido$hoveredCustomTooltip = null;
            }
            y += spacing;
        }

        for (int i = 0; i < extra.size(); i++) {
            CustomEffectState.SyncedEffect effect = extra.get(i);
            var text = this.kaleido$panel.custom(i);
            Component name = text.name();
            Component clock = text.clock();
            if (fullSize) {
                graphics.blitSprite(RenderPipelines.GUI_TEXTURED, EFFECT_BACKGROUND_LARGE_SPRITE, x, y, 120, 32);
            } else {
                graphics.blitSprite(RenderPipelines.GUI_TEXTURED, EFFECT_BACKGROUND_SMALL_SPRITE, x, y, 32, 32);
            }
            CustomEffectHud.drawEffectIcon(graphics, this.minecraft, font, effect, x + (fullSize ? 6 : 7), y + 7, -1);
            if (fullSize) {
                graphics.drawString(font, name, x + 10 + 18, y + 6, -1);
                graphics.drawString(font, clock, x + 10 + 18, y + 6 + 10, 0xFF7F7F7F);
            } else if (mouseX >= x && mouseX <= x + 33 && mouseY >= y && mouseY <= y + spacing) {
                this.hoveredEffect = null;
                this.kaleido$hoveredCustomTooltip = text.tooltip();
            }
            y += spacing;
        }
        ci.cancel();
    }

    @Inject(method = "renderTooltip", at = @At("TAIL"))
    private void kaleido$renderCustomTooltip(GuiGraphics graphics, int mouseX, int mouseY, CallbackInfo ci) {
        if (this.hoveredEffect == null && this.kaleido$hoveredCustomTooltip != null) {
            graphics.setTooltipForNextFrame(this.screen.getFont(), this.kaleido$hoveredCustomTooltip, Optional.empty(), mouseX, mouseY);
        }
    }
}
