package ict.minesunshineone.kaleido.enhanced.mixin;

import ict.minesunshineone.kaleido.enhanced.NumbGaitRenderState;
import ict.minesunshineone.kaleido.enhanced.OilPressClient;
import ict.minesunshineone.kaleido.enhanced.wire.EnhancedMath;
import ict.minesunshineone.kaleido.enhanced.wire.OilPressMotion;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Handles Grilling Oil Press slam arms AND Grilling Numb 3rd-person flailing gait. */
@Mixin(HumanoidModel.class)
abstract class HumanoidModelMixin {
    @Shadow @Final public ModelPart leftArm;
    @Shadow @Final public ModelPart rightArm;
    @Shadow @Final public ModelPart leftLeg;
    @Shadow @Final public ModelPart rightLeg;

    @Inject(method = "setupAnim(Lnet/minecraft/client/renderer/entity/state/HumanoidRenderState;)V", at = @At("TAIL"))
    private void kaleido$poseArmsAndLegs(HumanoidRenderState state, CallbackInfo ci) {
        if (state instanceof OilPressClient.Frame frame && frame.kaleido$pressTime() >= 0.0f) {
            this.rightArm.xRot = this.leftArm.xRot = OilPressMotion.arm(frame.kaleido$pressTime(), this.rightArm.xRot);
            this.rightArm.yRot = -0.16F;
            this.leftArm.yRot = 0.16F;
            this.rightArm.zRot = 0.08F;
            this.leftArm.zRot = -0.08F;
            return;
        }
        if (state instanceof NumbGaitRenderState numb && numb.kaleido$numbGait()) {
            EnhancedMath.NumbGaitPose flail = EnhancedMath.numbFlailPose(state.walkAnimationSpeed, state.ageInTicks);
            if (flail.active()) {
                this.rightArm.xRot = flail.rightArmX();
                this.leftArm.xRot = flail.leftArmX();
                this.rightArm.zRot = flail.rightArmZ();
                this.leftArm.zRot = flail.leftArmZ();
                this.rightLeg.xRot = flail.rightLegX();
                this.leftLeg.xRot = flail.leftLegX();
                this.rightLeg.zRot = 0.0F;
                this.leftLeg.zRot = 0.0F;
            }
        }
    }
}
