package ict.minesunshineone.kaleido.enhanced.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import ict.minesunshineone.kaleido.enhanced.OilPressClient;
import ict.minesunshineone.kaleido.enhanced.wire.OilPressMotion;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.ItemInHandRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ItemInHandRenderer.class)
abstract class OilPressFirstRenderMixin {
    @Unique private final ItemStackRenderState kaleido$pressModel = new ItemStackRenderState();

    @Inject(method = "renderArmWithItem", at = @At("HEAD"), cancellable = true)
    private void kaleido$submitStrike(AbstractClientPlayer player, float partial, float pitch, InteractionHand hand,
                                      float swing, ItemStack held, float equip, PoseStack pose,
                                      SubmitNodeCollector nodes, int light, CallbackInfo ci) {
        if (!(player instanceof OilPressClient.Actor actor)) {
            return;
        }
        float progress = actor.kaleido$pressFraction(partial);
        if (progress < 0.0f) {
            return;
        }
        ItemStack tool = actor.kaleido$pressTool();
        if (tool.isEmpty()) {
            return;
        }
        if (hand == InteractionHand.MAIN_HAND) {
            this.kaleido$pressModel.clear();
            Minecraft.getInstance().getItemModelResolver().updateForLiving(this.kaleido$pressModel, tool, ItemDisplayContext.FIXED, player);
            if (!this.kaleido$pressModel.isEmpty()) {
                OilPressClient.submit(OilPressMotion.firstPerson(progress), this.kaleido$pressModel, pose, nodes, light, 0);
            }
        }
        ci.cancel();
    }
}
