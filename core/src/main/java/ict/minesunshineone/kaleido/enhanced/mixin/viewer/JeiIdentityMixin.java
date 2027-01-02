package ict.minesunshineone.kaleido.enhanced.mixin.viewer;

import ict.minesunshineone.kaleido.enhanced.ClientGuide;
import mezz.jei.api.ingredients.IIngredientTypeWithSubtypes;
import mezz.jei.api.ingredients.ITypedIngredient;
import mezz.jei.api.ingredients.subtypes.UidContext;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** A vanilla carrier may represent hundreds of different stacks. Leave all unmarked stacks to JEI. */
@Pseudo
@Mixin(targets = "mezz.jei.library.ingredients.subtypes.SubtypeManager", remap = false)
abstract class JeiIdentityMixin {
    @Inject(method = "getSubtypeData(Lmezz/jei/api/ingredients/IIngredientTypeWithSubtypes;Ljava/lang/Object;Lmezz/jei/api/ingredients/subtypes/UidContext;)Ljava/lang/Object;", at = @At("HEAD"), cancellable = true)
    private void kaleido$identity(IIngredientTypeWithSubtypes<?, ?> type, Object value, UidContext context, CallbackInfoReturnable<Object> result) {
        if (value instanceof ItemStack stack) {
            String id = ClientGuide.customId(stack);
            if (!id.isEmpty()) result.setReturnValue(id);
        }
    }

    @Inject(method = "getSubtypeData(Lmezz/jei/api/ingredients/IIngredientTypeWithSubtypes;Lmezz/jei/api/ingredients/ITypedIngredient;Lmezz/jei/api/ingredients/subtypes/UidContext;)Ljava/lang/Object;", at = @At("HEAD"), cancellable = true)
    private void kaleido$typed(IIngredientTypeWithSubtypes<?, ?> type, ITypedIngredient<?> value, UidContext context, CallbackInfoReturnable<Object> result) {
        if (value.getIngredient() instanceof ItemStack stack) {
            String id = ClientGuide.customId(stack);
            if (!id.isEmpty()) result.setReturnValue(id);
        }
    }

    @Inject(method = "hasSubtypes", at = @At("HEAD"), cancellable = true)
    private void kaleido$hasIdentity(IIngredientTypeWithSubtypes<?, ?> type, Object value, CallbackInfoReturnable<Boolean> result) {
        if (value instanceof ItemStack stack && !ClientGuide.customId(stack).isEmpty()) result.setReturnValue(true);
    }
}
