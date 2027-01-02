package ict.minesunshineone.kaleido.enhanced.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import ict.minesunshineone.kaleido.enhanced.DreamClientPrediction;
import ict.minesunshineone.kaleido.enhanced.GrassClientPrediction;
import ict.minesunshineone.kaleido.enhanced.GrassStealthRenderState;
import ict.minesunshineone.kaleido.enhanced.NumbClientPrediction;
import ict.minesunshineone.kaleido.enhanced.NumbGaitRenderState;
import ict.minesunshineone.kaleido.enhanced.OhhYeYeClientEffect;
import ict.minesunshineone.kaleido.enhanced.OhhYeYeRenderState;
import ict.minesunshineone.kaleido.enhanced.wire.EnhancedMath;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(EntityRenderDispatcher.class)
abstract class EntityRenderDispatcherMixin {
    @Inject(method = "extractEntity", at = @At("RETURN"))
    private void kaleido$extractEnhancedEntityStates(Entity actor, float partialTick, CallbackInfoReturnable<EntityRenderState> cir) {
        EntityRenderState state = cir.getReturnValue();
        if (state instanceof GrassStealthRenderState grass) {
            grass.kaleido$grassHidden(GrassClientPrediction.hidden(actor));
        }
        if (state instanceof AvatarRenderState avatar && DreamClientPrediction.active(actor)) {
            avatar.isInWater = true;
        }
        if (state instanceof NumbGaitRenderState numb) {
            numb.kaleido$numbGait(NumbClientPrediction.flailingActive(actor));
        }
        if (state instanceof OhhYeYeRenderState oyy) {
            boolean affected = OhhYeYeClientEffect.isAffected(actor);
            oyy.kaleido$ohhYeYe(affected);
            if (affected && actor.level() != null) {
                oyy.kaleido$ohhYeYeTime((double) actor.level().getGameTime() + partialTick);
            }
        }
    }

    @Inject(method = "submit", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/entity/EntityRenderer;submit(Lnet/minecraft/client/renderer/entity/state/EntityRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;Lnet/minecraft/client/renderer/state/level/CameraRenderState;)V",
            shift = At.Shift.BEFORE))
    private void kaleido$pushOhhYeYePose(EntityRenderState state, CameraRenderState camera,
                                         double x, double y, double z, PoseStack pose,
                                         SubmitNodeCollector collector, CallbackInfo ci) {
        if (state instanceof OhhYeYeRenderState oyy && oyy.kaleido$ohhYeYe()) {
            pose.pushPose();
            EnhancedMath.OhhYeYePose oyyPose = EnhancedMath.ohhYeYeTransform(oyy.kaleido$ohhYeYeTime(), state.boundingBoxHeight);
            pose.translate(0.0F, oyyPose.halfHeight(), 0.0F);
            pose.mulPose(Axis.YP.rotationDegrees(oyyPose.yawDegrees()));
            pose.translate(0.0F, -oyyPose.halfHeight(), 0.0F);
            pose.scale(oyyPose.scaleXZ(), oyyPose.scaleY(), oyyPose.scaleXZ());
        }
    }

    @Inject(method = "submit", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/entity/EntityRenderer;submit(Lnet/minecraft/client/renderer/entity/state/EntityRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;Lnet/minecraft/client/renderer/state/level/CameraRenderState;)V",
            shift = At.Shift.AFTER))
    private void kaleido$popOhhYeYePose(EntityRenderState state, CameraRenderState camera,
                                        double x, double y, double z, PoseStack pose,
                                        SubmitNodeCollector collector, CallbackInfo ci) {
        if (state instanceof OhhYeYeRenderState oyy && oyy.kaleido$ohhYeYe()) {
            pose.popPose();
        }
    }
}
