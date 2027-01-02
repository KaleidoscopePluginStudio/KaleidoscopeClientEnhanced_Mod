package ict.minesunshineone.kaleido.enhanced.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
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
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.entity.state.PlayerRenderState;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(EntityRenderDispatcher.class)
abstract class EntityRenderDispatcherMixin {
    @ModifyExpressionValue(method = "render(Lnet/minecraft/world/entity/Entity;DDDFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;ILnet/minecraft/client/renderer/entity/EntityRenderer;)V",
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraft/client/renderer/entity/EntityRenderer;createRenderState(Lnet/minecraft/world/entity/Entity;F)Lnet/minecraft/client/renderer/entity/state/EntityRenderState;"))
    private EntityRenderState kaleido$extractEnhancedEntityStates(
            EntityRenderState state, Entity actor, double x, double y, double z, float partialTick) {
        if (state instanceof GrassStealthRenderState grass) {
            grass.kaleido$grassHidden(GrassClientPrediction.hidden(actor));
        }
        if (state instanceof PlayerRenderState playerState && DreamClientPrediction.active(actor)) {
            playerState.isInWater = true;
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
        return state;
    }

    @Inject(method = "render(Lnet/minecraft/client/renderer/entity/state/EntityRenderState;DDDLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;ILnet/minecraft/client/renderer/entity/EntityRenderer;)V",
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraft/client/renderer/entity/EntityRenderer;render(Lnet/minecraft/client/renderer/entity/state/EntityRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V",
                    shift = At.Shift.BEFORE))
    private <S extends EntityRenderState> void kaleido$pushOhhYeYePose(
            S state, double x, double y, double z, PoseStack pose, MultiBufferSource buffer, int packedLight,
            EntityRenderer<?, S> renderer, CallbackInfo ci) {
        if (state instanceof OhhYeYeRenderState oyy && oyy.kaleido$ohhYeYe()) {
            pose.pushPose();
            EnhancedMath.OhhYeYePose oyyPose = EnhancedMath.ohhYeYeTransform(oyy.kaleido$ohhYeYeTime(), state.boundingBoxHeight);
            pose.translate(0.0F, oyyPose.halfHeight(), 0.0F);
            pose.mulPose(Axis.YP.rotationDegrees(oyyPose.yawDegrees()));
            pose.translate(0.0F, -oyyPose.halfHeight(), 0.0F);
            pose.scale(oyyPose.scaleXZ(), oyyPose.scaleY(), oyyPose.scaleXZ());
        }
    }

    @Inject(method = "render(Lnet/minecraft/client/renderer/entity/state/EntityRenderState;DDDLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;ILnet/minecraft/client/renderer/entity/EntityRenderer;)V",
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraft/client/renderer/entity/EntityRenderer;render(Lnet/minecraft/client/renderer/entity/state/EntityRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V",
                    shift = At.Shift.AFTER))
    private <S extends EntityRenderState> void kaleido$popOhhYeYePose(
            S state, double x, double y, double z, PoseStack pose, MultiBufferSource buffer, int packedLight,
            EntityRenderer<?, S> renderer, CallbackInfo ci) {
        if (state instanceof OhhYeYeRenderState oyy && oyy.kaleido$ohhYeYe()) {
            pose.popPose();
        }
    }
}
