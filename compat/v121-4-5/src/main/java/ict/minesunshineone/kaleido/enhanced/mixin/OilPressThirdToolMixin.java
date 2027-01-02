package ict.minesunshineone.kaleido.enhanced.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import ict.minesunshineone.kaleido.enhanced.OilPressClient;
import ict.minesunshineone.kaleido.enhanced.wire.OilPressMotion;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.layers.ItemInHandLayer;
import net.minecraft.client.renderer.entity.state.ArmedEntityRenderState;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.world.entity.HumanoidArm;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ItemInHandLayer.class)
abstract class OilPressThirdToolMixin {
    @Inject(method = "renderArmWithItem", at = @At("HEAD"), cancellable = true)
    private void kaleido$independentTool(ArmedEntityRenderState state, ItemStackRenderState item,
                                         HumanoidArm arm, PoseStack pose, MultiBufferSource buffer,
                                         int packedLight, CallbackInfo ci) {
        if (arm != state.mainArm || !(state instanceof OilPressClient.Frame frame)
                || frame.kaleido$pressTime() < 0.0f || frame.kaleido$pressModel().isEmpty()) {
            return;
        }
        OilPressClient.renderThirdPersonTool(
                OilPressMotion.thirdPerson(frame.kaleido$pressTime(), arm == HumanoidArm.RIGHT),
                frame.kaleido$pressModel(), pose, buffer, packedLight);
        ci.cancel();
    }
}
