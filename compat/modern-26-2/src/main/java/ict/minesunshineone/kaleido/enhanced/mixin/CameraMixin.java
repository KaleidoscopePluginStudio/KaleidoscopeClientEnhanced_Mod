package ict.minesunshineone.kaleido.enhanced.mixin;

import ict.minesunshineone.kaleido.enhanced.InvertedGravity;
import ict.minesunshineone.kaleido.enhanced.TipsyState;
import ict.minesunshineone.kaleido.enhanced.TrashCanState;
import net.minecraft.client.Camera;
import net.minecraft.client.DeltaTracker;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.joml.Vector3fc;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Camera.class)
abstract class CameraMixin {
    @Shadow @Final private static Vector3fc UP;
    @Shadow @Final private static Vector3fc LEFT;
    @Shadow @Final private Quaternionf rotation;
    @Shadow @Final private Vector3f up;
    @Shadow @Final private Vector3f left;
    @Shadow private float yRot;
    @Shadow private int matrixPropertiesDirty;

    @Shadow public abstract float getCameraEntityPartialTicks(DeltaTracker time);
    @Shadow public abstract Entity entity();
    @Shadow public abstract Vec3 position();
    @Shadow protected abstract void setPosition(Vec3 value);
    @Shadow protected abstract void setRotation(float yRot, float xRot);

    @Inject(method = "update", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/Camera;alignWithEntity(F)V", shift = At.Shift.AFTER))
    private void kaleido$cameraEffects(DeltaTracker time, CallbackInfo ci) {
        // 1) Cookery Trash Can seat: lock pitch to 0 in first-person
        if (TrashCanState.isLocalFirstPersonSeated()) {
            this.setRotation(this.yRot, 0.0f);
        }

        // 2) Reverse Gravity: invert camera eye Y
        Entity target = this.entity();
        if (InvertedGravity.active(target)) {
            this.setPosition(InvertedGravity.offsetEye(target, this.position()));
        }

        // 3) Combined camera Z-roll: Tavern Tipsy + Reverse Gravity
        float degrees = TipsyState.roll(this.getCameraEntityPartialTicks(time))
                + InvertedGravity.cameraRoll();
        if (degrees == 0.0f) {
            return;
        }
        this.rotation.rotateZ(-degrees * ((float) Math.PI / 180f));
        UP.rotate(this.rotation, this.up);
        LEFT.rotate(this.rotation, this.left);
        this.matrixPropertiesDirty |= 3;
    }
}
