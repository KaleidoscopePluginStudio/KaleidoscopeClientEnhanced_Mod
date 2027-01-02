package ict.minesunshineone.kaleido.enhanced.mixin.viewer;

import ict.minesunshineone.kaleido.enhanced.ClientGuide;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Relinquish exact overlaps before another viewer registers, then reclaim entries it has removed. */
@Pseudo
@Mixin(targets = "cc.cebridge.client.ViewerHooks", remap = false)
abstract class BridgeCatalogMixin {
    @Inject(method = "changed()V", at = @At("HEAD"))
    private static void kaleido$yield(CallbackInfo ci) { ClientGuide.beforeBridgeUpdate(); }

    @Inject(method = "changed()V", at = @At("RETURN"))
    private static void kaleido$reconcile(CallbackInfo ci) { ClientGuide.afterBridgeUpdate(); }
}
