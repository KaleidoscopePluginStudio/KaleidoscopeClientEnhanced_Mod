package ict.minesunshineone.kaleido.enhanced.mixin;

import ict.minesunshineone.kaleido.enhanced.BlockHudState;
import ict.minesunshineone.kaleido.enhanced.CustomEffectState;
import ict.minesunshineone.kaleido.enhanced.EnhancedConfig;
import ict.minesunshineone.kaleido.enhanced.EnhancedHandshake;
import ict.minesunshineone.kaleido.enhanced.HotFoodGuiBadge;
import ict.minesunshineone.kaleido.enhanced.HotFoodGuiBadgeCache;
import ict.minesunshineone.kaleido.enhanced.HudTextures;
import ict.minesunshineone.kaleido.enhanced.OhhYeYeClientEffect;
import ict.minesunshineone.kaleido.enhanced.SectionShapeClient;
import ict.minesunshineone.kaleido.enhanced.ShakerUseState;
import ict.minesunshineone.kaleido.enhanced.SkewerHudState;
import ict.minesunshineone.kaleido.enhanced.TipsyState;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Minecraft.class)
abstract class ClientTickMixin {
    // ReloadableResourceManager can replace its backing packs without changing object identity.
    @Inject(method = "onResourceLoadFinished", at = @At("RETURN"))
    private void kaleido$invalidateHudTextures(CallbackInfo ci) {
        HudTextures.invalidate();
        BlockHudState.invalidateResources();
        SkewerHudState.invalidateResources();
        OhhYeYeClientEffect.clear();
        HotFoodGuiBadgeCache.clear();
        HotFoodGuiBadge.invalidateResources();
        EnhancedConfig.reloadIfLoaded();
    }

    @Inject(method = "tick", at = @At("TAIL"))
    private void kaleido$clientTick(CallbackInfo ci) {
        EnhancedHandshake.tick();
        SectionShapeClient.tick();
        CustomEffectState.tick();
        TipsyState.tick();
        ShakerUseState.tick();
        OhhYeYeClientEffect.tick();
    }
}
