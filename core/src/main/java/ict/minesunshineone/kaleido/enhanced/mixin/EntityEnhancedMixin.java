package ict.minesunshineone.kaleido.enhanced.mixin;

import ict.minesunshineone.kaleido.enhanced.WaterSurfaceMotion;
import ict.minesunshineone.kaleido.enhanced.DreamClientPrediction;
import ict.minesunshineone.kaleido.enhanced.HostileDetectionClientEffect;
import ict.minesunshineone.kaleido.enhanced.LavaSwimming;
import ict.minesunshineone.kaleido.enhanced.InvertedGravity;
import ict.minesunshineone.kaleido.enhanced.TreasureSenseClientEffect;
import ict.minesunshineone.kaleido.enhanced.TreasureSenseState;
import ict.minesunshineone.kaleido.enhanced.TundraClientPrediction;
import net.minecraft.tags.FluidTags;
import net.minecraft.tags.TagKey;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Entity.class)
abstract class EntityEnhancedMixin {
    // --- Tundra Strider ---
    @Inject(method = "getBlockSpeedFactor", at = @At("HEAD"), cancellable = true)
    private void kaleido$tundraSpeed(CallbackInfoReturnable<Float> cir) {
        Float factor = TundraClientPrediction.factor((Entity) (Object) this);
        if (factor != null) {
            cir.setReturnValue(factor);
        }
    }

    // --- Captain Gift water walking ---
    @Inject(method = "collide", at = @At("RETURN"), cancellable = true)
    private void kaleido$captainWaterSurface(Vec3 requested, CallbackInfoReturnable<Vec3> cir) {
        Vec3 original = cir.getReturnValue();
        Vec3 result = WaterSurfaceMotion.collide((Entity) (Object) this, original);
        if (result != original) {
            cir.setReturnValue(result);
        }
    }

    // --- Lava Swim physics & fire suppression ---
    @Inject(method = "isInWater", at = @At("HEAD"), cancellable = true)
    private void kaleido$lavaAsWater(CallbackInfoReturnable<Boolean> cir) {
        if (LavaSwimming.activeLava((Entity) (Object) this) != null) {
            cir.setReturnValue(true);
        }
    }

    @Inject(method = "isInLava", at = @At("HEAD"), cancellable = true)
    private void kaleido$hideLavaFlag(CallbackInfoReturnable<Boolean> cir) {
        if (LavaSwimming.active((Entity) (Object) this)) {
            cir.setReturnValue(false);
        }
    }

    @Inject(method = "getFluidHeight", at = @At("HEAD"), cancellable = true)
    private void kaleido$useNativeLavaHeight(TagKey<Fluid> tag, CallbackInfoReturnable<Double> cir) {
        if (tag != FluidTags.WATER && tag != FluidTags.LAVA) {
            return;
        }
        Entity actor = (Entity) (Object) this;
        FluidState lava = LavaSwimming.activeLava(actor);
        if (lava != null) {
            cir.setReturnValue(tag == FluidTags.LAVA ? 0.0 : (double) lava.getHeight(actor.level(), actor.blockPosition()));
        }
    }

    @Inject(method = "displayFireAnimation", at = @At("HEAD"), cancellable = true)
    private void kaleido$hideFireInLava(CallbackInfoReturnable<Boolean> cir) {
        if (LavaSwimming.suppressFire((Entity) (Object) this)) {
            cir.setReturnValue(false);
        }
    }

    @Inject(method = "isOnFire", at = @At("HEAD"), cancellable = true)
    private void kaleido$hideFirstPersonFireInLava(CallbackInfoReturnable<Boolean> cir) {
        if (LavaSwimming.suppressFire((Entity) (Object) this)) {
            cir.setReturnValue(false);
        }
    }

    @Inject(method = "tick", at = @At("TAIL"))
    private void kaleido$lavaFallDistance(CallbackInfo ci) {
        Entity actor = (Entity) (Object) this;
        if (actor.fallDistance != 0 && LavaSwimming.activeLava(actor) != null) {
            actor.fallDistance = 0;
        }
    }

    // --- Hostile Detection & Treasure Sense glowing ---
    @Inject(method = "isCurrentlyGlowing", at = @At("HEAD"), cancellable = true)
    private void kaleido$enhancedGlowing(CallbackInfoReturnable<Boolean> cir) {
        Entity self = (Entity) (Object) this;
        if (HostileDetectionClientEffect.shouldGlow(self) || TreasureSenseClientEffect.isTreasureMinecart(self)) {
            cir.setReturnValue(true);
        }
    }

    @Inject(method = "getTeamColor", at = @At("HEAD"), cancellable = true)
    private void kaleido$treasureGlowColor(CallbackInfoReturnable<Integer> cir) {
        if (TreasureSenseClientEffect.isTreasureMinecart((Entity) (Object) this)) {
            cir.setReturnValue(TreasureSenseState.GOLD_RGB);
        }
    }

    // --- End Dream air swimming ---
    @Inject(method = "updateSwimming", at = @At("HEAD"), cancellable = true)
    private void kaleido$dreamSwim(CallbackInfo ci) {
        Entity actor = (Entity) (Object) this;
        if (DreamClientPrediction.predicts(actor)) {
            actor.setSwimming(actor.isSprinting() && !actor.isPassenger());
            ci.cancel();
        }
    }

    @Inject(method = "canSpawnSprintParticle", at = @At("HEAD"), cancellable = true)
    private void kaleido$dreamNoSprintDust(CallbackInfoReturnable<Boolean> cir) {
        if (DreamClientPrediction.active((Entity) (Object) this)) {
            cir.setReturnValue(false);
        }
    }

    @Inject(method = "isVisuallyCrawling", at = @At("HEAD"), cancellable = true)
    private void kaleido$dreamNotCrawling(CallbackInfoReturnable<Boolean> cir) {
        if (DreamClientPrediction.active((Entity) (Object) this)) {
            cir.setReturnValue(false);
        }
    }

    // --- Reverse Gravity ---
    @Inject(method = "turn(DD)V", at = @At("HEAD"), cancellable = true)
    private void kaleido$invertMouse(double yaw, double pitch, CallbackInfo ci) {
        Entity self = (Entity) (Object) this;
        if (!InvertedGravity.active(self)) {
            return;
        }
        float dy = (float) (-yaw * 0.15F);
        float dx = (float) (-pitch * 0.15F);
        self.setXRot(Mth.clamp(self.getXRot() + dx, -90F, 90F));
        self.setYRot(self.getYRot() + dy);
        self.xRotO = Mth.clamp(self.xRotO + dx, -90F, 90F);
        self.yRotO += dy;
        Entity vehicle = self.getVehicle();
        if (vehicle != null) {
            vehicle.onPassengerTurned(self);
        }
        ci.cancel();
    }

    @Inject(method = "getEyePosition(F)Lnet/minecraft/world/phys/Vec3;", at = @At("RETURN"), cancellable = true)
    private void kaleido$reversePickEye(float partialTick, CallbackInfoReturnable<Vec3> cir) {
        Entity self = (Entity) (Object) this;
        if (InvertedGravity.active(self)) {
            cir.setReturnValue(InvertedGravity.offsetEye(self, cir.getReturnValue()));
        }
    }
}
