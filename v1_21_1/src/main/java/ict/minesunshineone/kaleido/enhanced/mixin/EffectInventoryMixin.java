package ict.minesunshineone.kaleido.enhanced.mixin;

import com.mojang.blaze3d.systems.RenderSystem;
import ict.minesunshineone.kaleido.enhanced.BossEventsAccessor;
import ict.minesunshineone.kaleido.enhanced.CustomEffectHud;
import ict.minesunshineone.kaleido.enhanced.CustomEffectState;
import ict.minesunshineone.kaleido.enhanced.EffectInventoryCache;
import ict.minesunshineone.kaleido.enhanced.EnhancedConfig;
import ict.minesunshineone.kaleido.enhanced.wire.EffectStatusLayout;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.EffectRenderingInventoryScreen;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.MobEffectTextureManager;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.gen.Invoker;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.List;
import java.util.Optional;

/** Merges synced effects cleanly into the vanilla 1.21.1 EffectRenderingInventoryScreen. */
@Mixin(EffectRenderingInventoryScreen.class)
abstract class EffectInventoryMixin<T extends AbstractContainerMenu> extends AbstractContainerScreen<T> {
    @Unique private static final ResourceLocation KALEIDO_BG_LARGE = ResourceLocation.withDefaultNamespace("container/inventory/effect_background_large");
    @Unique private static final ResourceLocation KALEIDO_BG_SMALL = ResourceLocation.withDefaultNamespace("container/inventory/effect_background_small");

    protected EffectInventoryMixin(T menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
    }

    @Unique private EffectInventoryCache kaleido$panel;

    @Invoker("getEffectName")
    abstract Component kaleido$nativeName(MobEffectInstance effect);

    @Inject(method = "renderEffects", at = @At("HEAD"), cancellable = true)
    private void kaleido$mergeEffects(GuiGraphics graphics, int mouseX, int mouseY, CallbackInfo ci) {
        Minecraft mc = this.minecraft;
        if (!EnhancedConfig.get().inventoryEffectPanelEnabled || mc == null || mc.player == null || mc.level == null) {
            return;
        }
        EffectInventoryScreenAccessor geom = (EffectInventoryScreenAccessor) this;
        int x = geom.kaleido$left() + geom.kaleido$canvasWidth() + 2;
        int available = this.width - x;
        if (available < 32) {
            return;
        }
        var bossEvents = ((BossEventsAccessor) mc.gui.getBossOverlay()).kaleido$allBossEvents();
        var extra = CustomEffectState.activeEffects(bossEvents);
        if (extra.isEmpty()) {
            return;
        }

        if (this.kaleido$panel == null) {
            this.kaleido$panel = new EffectInventoryCache(this::kaleido$nativeName);
        }
        float tickRate = mc.level.tickRateManager().tickrate();
        var normal = this.kaleido$panel.prepare(mc, extra, tickRate);
        int total = normal.size() + extra.size();
        boolean fullSize = available >= 120;
        int spacing = EffectStatusLayout.inventorySpacing(total);
        int y = geom.kaleido$top();
        Font font = this.font;
        MobEffectTextureManager sprites = mc.getMobEffectTextures();

        List<Component> hoveredTooltip = null;

        RenderSystem.enableBlend();
        try {
            for (int i = 0; i < normal.size(); i++) {
                var row = normal.get(i);
                MobEffectInstance effect = row.effect();
                Component name = row.text().name();
                Component clock = row.text().clock();
                graphics.setColor(1.0f, 1.0f, 1.0f, 1.0f);
                if (fullSize) {
                    graphics.blitSprite(KALEIDO_BG_LARGE, x, y, 120, 32);
                } else {
                    graphics.blitSprite(KALEIDO_BG_SMALL, x, y, 32, 32);
                }
                TextureAtlasSprite sprite = sprites.get(effect.getEffect());
                graphics.blit(x + (fullSize ? 6 : 7), y + 7, 0, 18, 18, sprite);
                if (fullSize) {
                    graphics.drawString(font, name, x + 10 + 18, y + 6, 0xFFFFFF);
                    graphics.drawString(font, clock, x + 10 + 18, y + 6 + 10, 0x7F7F7F);
                } else if (mouseX >= x && mouseX <= x + 33 && mouseY >= y && mouseY < y + spacing) {
                    hoveredTooltip = row.text().tooltip();
                }
                y += spacing;
            }

            for (int i = 0; i < extra.size(); i++) {
                CustomEffectState.SyncedEffect effect = extra.get(i);
                var text = this.kaleido$panel.custom(i);
                Component name = text.name();
                Component clock = text.clock();
                graphics.setColor(1.0f, 1.0f, 1.0f, 1.0f);
                if (fullSize) {
                    graphics.blitSprite(KALEIDO_BG_LARGE, x, y, 120, 32);
                } else {
                    graphics.blitSprite(KALEIDO_BG_SMALL, x, y, 32, 32);
                }
                CustomEffectHud.drawEffectIcon(graphics, mc, font, effect, x + (fullSize ? 6 : 7), y + 7, -1);
                if (fullSize) {
                    graphics.drawString(font, name, x + 10 + 18, y + 6, 0xFFFFFF);
                    graphics.drawString(font, clock, x + 10 + 18, y + 6 + 10, 0x7F7F7F);
                } else if (mouseX >= x && mouseX <= x + 33 && mouseY >= y && mouseY < y + spacing) {
                    hoveredTooltip = text.tooltip();
                }
                y += spacing;
            }
        } finally {
            graphics.setColor(1.0f, 1.0f, 1.0f, 1.0f);
            RenderSystem.disableBlend();
        }

        if (hoveredTooltip != null) {
            graphics.renderTooltip(font, hoveredTooltip, Optional.empty(), mouseX, mouseY);
        }
        ci.cancel();
    }
}
