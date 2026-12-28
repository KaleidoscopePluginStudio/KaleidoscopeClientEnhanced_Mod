package ict.minesunshineone.kaleido.enhanced.mixin;

import ict.minesunshineone.kaleido.enhanced.BlockShapeGate;
import ict.minesunshineone.kaleido.enhanced.SectionShapeClient;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** A connected wire's directional bits encode a fixed model, not connections to adjacent crops. */
@Mixin(ClientLevel.class)
abstract class CarrierPredictionMixin {
    @Inject(method = "setBlock(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;II)Z",
            at = @At("HEAD"), cancellable = true)
    private void kaleido$keepModel(BlockPos pos, BlockState next, int flags, int depth,
                                   CallbackInfoReturnable<Boolean> result) {
        // Only recursive, client-predicted wire-to-wire updates. Authoritative updates use UPDATE_KNOWN_SHAPE.
        if (depth >= Block.UPDATE_LIMIT || !BlockShapeGate.hasSections()
                || (flags & (Block.UPDATE_NEIGHBORS | Block.UPDATE_KNOWN_SHAPE)) != 0
                || !next.is(Blocks.TRIPWIRE)) return;
        var level = (ClientLevel) (Object) this;
        var current = level.getBlockState(pos);
        if (current.is(Blocks.TRIPWIRE) && current != next && SectionShapeClient.lookup(level, pos, current, false) != null) {
            result.setReturnValue(false);
        }
    }
}
