package ict.minesunshineone.kaleido.enhanced.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import ict.minesunshineone.kaleido.enhanced.DreamClientPrediction;
import ict.minesunshineone.kaleido.enhanced.InvertedGravity;
import ict.minesunshineone.kaleido.enhanced.LivingEntityHooks;
import ict.minesunshineone.kaleido.enhanced.OilClientPrediction;
import ict.minesunshineone.kaleido.enhanced.SkewerClockState;
import ict.minesunshineone.kaleido.enhanced.TropicalClientPrediction;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(LivingEntity.class)
abstract class LivingEntityEnhancedMixin implements SkewerClockState {
    @Shadow protected ItemStack useItem;
    @Shadow protected int useItemRemaining;
    @Shadow protected abstract double getEffectiveGravity();
    @Shadow protected abstract void travelInWater(Vec3 input, double gravity, boolean sinking, double y);

    @Unique private final LivingEntityHooks.SkewerClockTracker kaleido$skewer = new LivingEntityHooks.SkewerClockTracker();

    @ModifyExpressionValue(method = "aiStep", allow = 1, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/LivingEntity;isAffectedByFluids()Z"))
    private boolean kaleido$oilJump(boolean original) {
        return original && !((Object) this instanceof Player actor && OilClientPrediction.jump(actor));
    }

    @Inject(method = "getBlockSpeedFactor", at = @At("HEAD"), cancellable = true)
    private void kaleido$tropicalFactor(CallbackInfoReturnable<Float> cir) {
        Float value = TropicalClientPrediction.factor((LivingEntity) (Object) this);
        if (value != null) cir.setReturnValue(value);
    }

    @Inject(method = "shouldTravelInFluid", at = @At("HEAD"), cancellable = true)
    private void kaleido$fluidEntry(FluidState fluid, CallbackInfoReturnable<Boolean> cir) {
        if ((Object) this instanceof Player actor
                && (OilClientPrediction.travel(actor) || DreamClientPrediction.fluid(actor, fluid))) {
            cir.setReturnValue(true);
        }
    }

    @Inject(method = "travelInFluid", at = @At("HEAD"), cancellable = true)
    private void kaleido$fluidTravel(Vec3 input, CallbackInfo ci) {
        if (LivingEntityHooks.modernFluidTravel(this)) {
            Player actor = (Player) (Object) this;
            this.travelInWater(input, this.getEffectiveGravity(), actor.getDeltaMovement().y <= 0, actor.getY());
            ci.cancel();
        }
    }

    @Inject(method = "tick", at = @At("HEAD"))
    private void kaleido$reverseAir(CallbackInfo ci) {
        LivingEntityHooks.reverseAir(this);
    }

    @Inject(method = "tick", at = @At("TAIL"))
    private void kaleido$ceilingGround(CallbackInfo ci) {
        LivingEntityHooks.ceilingGround(this);
    }

    @Inject(method = "travel", at = @At("TAIL"))
    private void kaleido$reverseLevitation(Vec3 input, CallbackInfo ci) {
        LivingEntityHooks.reverseLevitation(this);
    }

    @ModifyArg(method = "jumpFromGround", index = 1, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/LivingEntity;setDeltaMovement(DDD)V"))
    private double kaleido$reverseJump(double velocityY) {
        return InvertedGravity.active((LivingEntity) (Object) this) ? -velocityY : velocityY;
    }

    @Inject(method = "calculateFallDamage", at = @At("HEAD"), cancellable = true)
    private void kaleido$ignoreReverseFall(double distance, float multiplier, CallbackInfoReturnable<Integer> cir) {
        if (InvertedGravity.active((LivingEntity) (Object) this)) cir.setReturnValue(0);
    }

    @Inject(method = "updatingUsingItem", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/LivingEntity;updateUsingItem(Lnet/minecraft/world/item/ItemStack;)V"))
    private void kaleido$matchSkewerDuration(CallbackInfo ci) {
        this.useItemRemaining = this.kaleido$skewer.reconcile(this, this.useItem, this.useItemRemaining);
    }

    @Inject(method = "stopUsingItem", at = @At("RETURN"))
    private void kaleido$endSkewerClock(CallbackInfo ci) {
        this.kaleido$skewer.stopped();
    }

    @Inject(method = "onSyncedDataUpdated(Lnet/minecraft/network/syncher/EntityDataAccessor;)V", at = @At("RETURN"))
    private void kaleido$serverEndedSkewer(EntityDataAccessor<?> accessor, CallbackInfo ci) {
        this.kaleido$skewer.onSyncedData(this.useItem);
    }

    @Override
    public boolean kaleido$alternateSkewerClock(ItemStack stack) {
        return this.kaleido$skewer.isAlternate(this.useItem, stack);
    }
}
