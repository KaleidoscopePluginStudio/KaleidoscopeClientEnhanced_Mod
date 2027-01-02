package ict.minesunshineone.kaleido.enhanced.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import ict.minesunshineone.kaleido.enhanced.BossEventsAccessor;
import ict.minesunshineone.kaleido.enhanced.CustomEffectState;
import net.minecraft.client.gui.components.BossHealthOverlay;
import net.minecraft.client.gui.components.LerpingBossEvent;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

import java.util.Collection;
import java.util.Map;
import java.util.UUID;

@Mixin(BossHealthOverlay.class)
abstract class BossOverlayMixin implements BossEventsAccessor {
    @Shadow @Final private Map<UUID, LerpingBossEvent> events;

    @Override
    public Collection<LerpingBossEvent> kaleido$allBossEvents() {
        return this.events.values();
    }

    @ModifyExpressionValue(method = "extractRenderState", at = @At(value = "INVOKE", target = "Ljava/util/Map;values()Ljava/util/Collection;"))
    private Collection<LerpingBossEvent> kaleido$suppressEffectBossBars(Collection<LerpingBossEvent> original) {
        return CustomEffectState.filterOrdinaryBossBars(original);
    }
}
