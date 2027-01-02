package ict.minesunshineone.kaleido.enhanced.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.vertex.PoseStack;
import ict.minesunshineone.kaleido.enhanced.ChefAppearanceClient;
import ict.minesunshineone.kaleido.enhanced.ChefRenderState;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.VillagerLikeModel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.layers.VillagerProfessionLayer;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.client.renderer.entity.state.VillagerDataHolderRenderState;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

/** Swaps Butcher profession texture to Chef for both Villager and ZombieVillager on MC 1.21.4. */
@Mixin(VillagerProfessionLayer.class)
abstract class ChefAppearanceMixin<S extends LivingEntityRenderState & VillagerDataHolderRenderState, M extends EntityModel<S> & VillagerLikeModel>
        extends RenderLayer<S, M> {
    @Shadow @Final private String path;

    protected ChefAppearanceMixin(RenderLayerParent<S, M> renderer) {
        super(renderer);
    }

    @WrapOperation(method = "render(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;ILnet/minecraft/client/renderer/entity/state/LivingEntityRenderState;FF)V",
            at = @At(value = "INVOKE", ordinal = 1,
                    target = "Lnet/minecraft/client/renderer/entity/layers/VillagerProfessionLayer;renderColoredCutoutModel(Lnet/minecraft/client/model/EntityModel;Lnet/minecraft/resources/ResourceLocation;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;ILnet/minecraft/client/renderer/entity/state/LivingEntityRenderState;I)V"))
    private <E extends LivingEntityRenderState> void kaleido$chefSkin(EntityModel<E> model, ResourceLocation texture, PoseStack pose,
                                                                      MultiBufferSource buffer, int packedLight, E state, int color,
                                                                      Operation<Void> original) {
        boolean isChef = state instanceof ChefRenderState chef && chef.kaleido$chef();
        ResourceLocation effective = ChefAppearanceClient.overrideProfessionTexture(isChef, this.path, texture);
        original.call(model, effective, pose, buffer, packedLight, state, color);
    }
}
