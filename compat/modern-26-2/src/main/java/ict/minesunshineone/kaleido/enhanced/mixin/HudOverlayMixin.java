package ict.minesunshineone.kaleido.enhanced.mixin;

import ict.minesunshineone.kaleido.enhanced.BlockHudOverlay;
import ict.minesunshineone.kaleido.enhanced.BossEventsAccessor;
import ict.minesunshineone.kaleido.enhanced.CustomEffectHud;
import ict.minesunshineone.kaleido.enhanced.NumbClientPrediction;
import ict.minesunshineone.kaleido.enhanced.ShakerUseOverlay;
import ict.minesunshineone.kaleido.enhanced.SkewerHudOverlay;
import ict.minesunshineone.kaleido.enhanced.TipsyClientPrediction;
import ict.minesunshineone.kaleido.enhanced.TrashCanClientEffect;
import ict.minesunshineone.kaleido.enhanced.wire.EnhancedWire;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.Hud;
import net.minecraft.client.gui.components.BossHealthOverlay;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Hud.class)
abstract class HudOverlayMixin {
    @Shadow @Final private Minecraft minecraft;
    @Shadow @Final private BossHealthOverlay bossOverlay;
    @Unique private boolean kaleido$numbCrosshairPose;

    @Inject(method = "extractCameraOverlays", at = @At("TAIL"))
    private void kaleido$cameraOverlays(GuiGraphicsExtractor graphics, DeltaTracker delta, CallbackInfo ci) {
        TipsyClientPrediction.renderVignette(graphics, delta.getGameTimeDeltaPartialTick(false));
        TrashCanClientEffect.renderOverlay(graphics);
    }

    @Inject(method = "extractCrosshair", at = @At("HEAD"))
    private void kaleido$moveNumbCrosshair(GuiGraphicsExtractor graphics, DeltaTracker delta, CallbackInfo ci) {
        this.kaleido$numbCrosshairPose = this.minecraft.options.getCameraType().isFirstPerson()
                && NumbClientPrediction.crosshairActive(this.minecraft);
        if (!this.kaleido$numbCrosshairPose) {
            return;
        }
        double angle = EnhancedWire.numbAngle(System.nanoTime());
        graphics.pose().pushMatrix().translate(EnhancedWire.numbX(angle), EnhancedWire.numbY(angle));
    }

    @Inject(method = "extractCrosshair", at = @At("RETURN"))
    private void kaleido$restoreCrosshairAndDrawCards(GuiGraphicsExtractor graphics, DeltaTracker delta, CallbackInfo ci) {
        if (this.kaleido$numbCrosshairPose) {
            graphics.pose().popMatrix();
            this.kaleido$numbCrosshairPose = false;
        }
        BlockHudOverlay.render(graphics);
        ShakerUseOverlay.render(graphics, delta);
    }

    @Inject(method = "extractEffects", at = @At("RETURN"))
    private void kaleido$extractTopRightEffects(GuiGraphicsExtractor graphics, DeltaTracker delta, CallbackInfo ci) {
        var bossEvents = ((BossEventsAccessor) this.bossOverlay).kaleido$allBossEvents();
        CustomEffectHud.renderTopRightHud(graphics, this.minecraft, bossEvents);
    }

    @Inject(method = "extractItemHotbar", at = @At("RETURN"))
    private void kaleido$extractSkewer(GuiGraphicsExtractor graphics, DeltaTracker delta, CallbackInfo ci) {
        SkewerHudOverlay.render(graphics, delta);
    }
}
