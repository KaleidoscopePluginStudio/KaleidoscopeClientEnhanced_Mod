package ict.minesunshineone.kaleido.enhanced.mixin;

import ict.minesunshineone.kaleido.enhanced.BossEventsAccessor;
import ict.minesunshineone.kaleido.enhanced.EffectInventoryCache;
import ict.minesunshineone.kaleido.enhanced.EffectInventoryHelper;
import ict.minesunshineone.kaleido.enhanced.EnhancedConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.Hud;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.EffectsInInventory;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.world.effect.MobEffectInstance;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.gen.Invoker;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Merges synced effects cleanly into the vanilla inventory EffectsInInventory panel. */
@Mixin(EffectsInInventory.class)
abstract class EffectInventoryMixin {
    @Shadow @Final private AbstractContainerScreen<?> screen;
    @Shadow @Final private Minecraft minecraft;

    @Unique private EffectInventoryCache kaleido$panel;

    @Invoker("getEffectName") abstract Component kaleido$nativeName(MobEffectInstance effect);
    @Invoker("extractBackground") abstract int kaleido$background(GuiGraphicsExtractor graphics, Font font, Component name, Component time, int x, int y, boolean ambient, int width);
    @Invoker("extractText") abstract void kaleido$text(GuiGraphicsExtractor graphics, Component name, Component time, Font font, int x, int y, int width, int spacing, int mouseX, int mouseY);

    @Inject(method = "extractRenderState", at = @At("HEAD"), cancellable = true)
    private void kaleido$mergeEffects(GuiGraphicsExtractor graphics, int mouseX, int mouseY, CallbackInfo ci) {
        if (!EnhancedConfig.get().inventoryEffectPanelEnabled || this.minecraft.player == null || this.minecraft.level == null) {
            return;
        }
        EffectInventoryScreenAccessor geom = (EffectInventoryScreenAccessor) this.screen;
        var bossEvents = ((BossEventsAccessor) this.minecraft.gui.hud.getBossOverlay()).kaleido$allBossEvents();
        if (this.kaleido$panel == null) {
            this.kaleido$panel = new EffectInventoryCache(this::kaleido$nativeName);
        }
        if (EffectInventoryHelper.renderModern(graphics, this.minecraft, this.screen.getFont(), this.screen.width,
                geom.kaleido$left() + geom.kaleido$canvasWidth() + 2, geom.kaleido$top(), mouseX, mouseY,
                bossEvents, this.kaleido$panel,
                (font, name, time, x, y, ambient, width) -> kaleido$background(graphics, font, name, time, x, y, ambient, width),
                (name, time, font, x, y, width, spacing, mx, my) -> kaleido$text(graphics, name, time, font, x, y, width, spacing, mx, my),
                (effect, x, y) -> graphics.blitSprite(RenderPipelines.GUI_TEXTURED, Hud.getMobEffectSprite(effect.getEffect()), x, y, 18, 18))) {
            ci.cancel();
        }
    }
}
