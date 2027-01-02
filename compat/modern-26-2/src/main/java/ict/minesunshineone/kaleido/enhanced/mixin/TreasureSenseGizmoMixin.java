package ict.minesunshineone.kaleido.enhanced.mixin;

import ict.minesunshineone.kaleido.enhanced.TreasureSenseClientEffect;
import ict.minesunshineone.kaleido.enhanced.TreasureSenseState;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.gizmos.Gizmos;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LevelRenderer.class)
abstract class TreasureSenseGizmoMixin {
    @Shadow public abstract Gizmos.TemporaryCollection collectPerFrameRenderThreadGizmos();

    @Inject(method = "finalizeGizmoCollection", at = @At("HEAD"))
    private void kaleido$emitTreasureSenseBoxes(CallbackInfo ci) {
        if (!TreasureSenseState.hasBlocks()) {
            return;
        }
        try (var ignored = this.collectPerFrameRenderThreadGizmos()) {
            TreasureSenseClientEffect.emitGizmos();
        }
    }
}
