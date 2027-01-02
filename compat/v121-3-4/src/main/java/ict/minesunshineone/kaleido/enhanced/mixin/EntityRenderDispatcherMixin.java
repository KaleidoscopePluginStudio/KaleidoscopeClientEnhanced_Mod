package ict.minesunshineone.kaleido.enhanced.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import ict.minesunshineone.kaleido.enhanced.OhhYeYeClientEffect;
import ict.minesunshineone.kaleido.enhanced.wire.EnhancedMath;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(EntityRenderDispatcher.class)
abstract class EntityRenderDispatcherMixin {
    @Inject(method = "render(Lnet/minecraft/world/entity/Entity;DDDFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;ILnet/minecraft/client/renderer/entity/EntityRenderer;)V",
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraft/client/renderer/entity/EntityRenderer;render(Lnet/minecraft/client/renderer/entity/state/EntityRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V",
                    shift = At.Shift.BEFORE))
    private void kaleido$pushOhhYeYePose(Entity actor, double x, double y, double z, float partialTick,
                                         PoseStack pose, MultiBufferSource buffer, int light,
                                         EntityRenderer<?, ?> renderer, CallbackInfo ci) {
        if (OhhYeYeClientEffect.isAffected(actor) && actor.level() != null) {
            pose.pushPose();
            double time = (double) actor.level().getGameTime() + partialTick;
            EnhancedMath.OhhYeYePose oyyPose = EnhancedMath.ohhYeYeTransform(time, actor.getBbHeight());
            pose.translate(0.0F, oyyPose.halfHeight(), 0.0F);
            pose.mulPose(Axis.YP.rotationDegrees(oyyPose.yawDegrees()));
            pose.translate(0.0F, -oyyPose.halfHeight(), 0.0F);
            pose.scale(oyyPose.scaleXZ(), oyyPose.scaleY(), oyyPose.scaleXZ());
        }
    }

    @Inject(method = "render(Lnet/minecraft/world/entity/Entity;DDDFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;ILnet/minecraft/client/renderer/entity/EntityRenderer;)V",
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraft/client/renderer/entity/EntityRenderer;render(Lnet/minecraft/client/renderer/entity/state/EntityRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V",
                    shift = At.Shift.AFTER))
    private void kaleido$popOhhYeYePose(Entity actor, double x, double y, double z, float partialTick,
                                        PoseStack pose, MultiBufferSource buffer, int light,
                                        EntityRenderer<?, ?> renderer, CallbackInfo ci) {
        if (OhhYeYeClientEffect.isAffected(actor) && actor.level() != null) {
            pose.popPose();
        }
    }
}
