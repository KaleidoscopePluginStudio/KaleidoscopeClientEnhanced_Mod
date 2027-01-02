package ict.minesunshineone.kaleido.enhanced.mixin;

import ict.minesunshineone.kaleido.enhanced.DreamClientPrediction;
import ict.minesunshineone.kaleido.enhanced.GrassClientPrediction;
import ict.minesunshineone.kaleido.enhanced.GrassStealthRenderState;
import ict.minesunshineone.kaleido.enhanced.NumbClientPrediction;
import ict.minesunshineone.kaleido.enhanced.NumbGaitRenderState;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.entity.state.PlayerRenderState;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(EntityRenderer.class)
abstract class EntityRendererMixin<T extends Entity, S extends EntityRenderState> {
    @Inject(method = "createRenderState(Lnet/minecraft/world/entity/Entity;F)Lnet/minecraft/client/renderer/entity/state/EntityRenderState;",
            at = @At("RETURN"))
    private void kaleido$extractEnhancedEntityStates(T actor, float partialTick, CallbackInfoReturnable<S> cir) {
        S state = cir.getReturnValue();
        if (state instanceof GrassStealthRenderState grass) {
            grass.kaleido$grassHidden(GrassClientPrediction.hidden(actor));
        }
        if (state instanceof PlayerRenderState playerState && DreamClientPrediction.active(actor)) {
            playerState.isInWater = true;
        }
        if (state instanceof NumbGaitRenderState numb) {
            numb.kaleido$numbGait(NumbClientPrediction.flailingActive(actor));
        }
    }
}
