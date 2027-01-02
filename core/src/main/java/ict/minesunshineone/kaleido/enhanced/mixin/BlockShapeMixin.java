package ict.minesunshineone.kaleido.enhanced.mixin;

import ict.minesunshineone.kaleido.enhanced.BlockShapeGate;
import ict.minesunshineone.kaleido.enhanced.GlasswareShapeConnection;
import ict.minesunshineone.kaleido.enhanced.McCompat;
import ict.minesunshineone.kaleido.enhanced.PaintingShapeConnection;
import ict.minesunshineone.kaleido.enhanced.SectionShapeClient;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Prefer the server's per-position shape. Legacy carrier-wide shapes are a fallback only. */
@Mixin(BlockBehaviour.BlockStateBase.class)
abstract class BlockShapeMixin {
    @Unique private static final VoxelShape kaleido$floor = Block.box(1, 0, 1, 15, 1, 15);
    @Unique private static final VoxelShape kaleido$ceiling = Block.box(1, 15, 1, 15, 16, 15);
    @Unique private static final VoxelShape kaleido$north = Block.box(1, 1, 15, 15, 15, 16);
    @Unique private static final VoxelShape kaleido$south = Block.box(1, 1, 0, 15, 15, 1);
    @Unique private static final VoxelShape kaleido$west = Block.box(15, 1, 1, 16, 15, 15);
    @Unique private static final VoxelShape kaleido$east = Block.box(0, 1, 1, 1, 15, 15);
    @Unique private static final VoxelShape kaleido$glassware = Block.box(4, 0, 4, 12, 10, 12);

    @Unique
    private VoxelShape kaleido$painting(BlockGetter level) {
        if (!BlockShapeGate.hasLegacyShapes() || !(level instanceof ClientLevel)) {
            return null;
        }
        BlockState state = (BlockState) (Object) this;
        if (!state.is(Blocks.IRON_TRAPDOOR) || !state.getValue(TrapDoorBlock.POWERED)) {
            return null;
        }
        Minecraft client = Minecraft.getInstance();
        if (client == null || level != client.level || !(client.getConnection() instanceof PaintingShapeConnection scope)) {
            return null;
        }
        int mask = scope.kaleido$paintingShapeMask();
        if (mask == 0) {
            return null;
        }
        Direction facing = state.getValue(TrapDoorBlock.FACING);
        boolean top = state.getValue(TrapDoorBlock.HALF) == Half.TOP;
        boolean wet = state.getValue(TrapDoorBlock.WATERLOGGED);
        if (state.getValue(TrapDoorBlock.OPEN)) {
            if (!top || (mask & (wet ? 16 : 32)) == 0) {
                return null;
            }
            return switch (facing) {
                case NORTH -> kaleido$north;
                case SOUTH -> kaleido$south;
                case WEST -> kaleido$west;
                case EAST -> kaleido$east;
                default -> null;
            };
        }
        if (facing != Direction.EAST) {
            return null;
        }
        if (top) {
            return (mask & (wet ? 4 : 8)) != 0 ? kaleido$ceiling : null;
        }
        return (mask & (wet ? 1 : 2)) != 0 ? kaleido$floor : null;
    }

    @Unique
    private boolean kaleido$isGlassware(BlockGetter level) {
        if (!BlockShapeGate.hasLegacyShapes() || !(level instanceof ClientLevel)) {
            return false;
        }
        int carrier = McCompat.glasswareCarrierType((BlockState) (Object) this);
        if (carrier == 0) {
            return false;
        }
        Minecraft client = Minecraft.getInstance();
        return client != null && level == client.level && client.getConnection() instanceof GlasswareShapeConnection scope
                && scope.kaleido$glasswareCarrier() == carrier;
    }

    @Unique
    private VoxelShape kaleido$legacyShape(BlockGetter level) {
        if (!BlockShapeGate.hasLegacyShapes()) return null;
        VoxelShape painting = kaleido$painting(level);
        if (painting != null) return painting;
        return kaleido$isGlassware(level) ? kaleido$glassware : null;
    }

    @Unique
    private void kaleido$shape(BlockGetter level, BlockPos pos, boolean collision, CallbackInfoReturnable<VoxelShape> cir) {
        BlockState state = (BlockState) (Object) this;
        if (state.isAir()) return;
        VoxelShape shape = SectionShapeClient.lookup(level, pos, state, collision);
        if (shape == null) shape = kaleido$legacyShape(level);
        if (shape != null) cir.setReturnValue(shape);
    }

    @Inject(method = "getShape(Lnet/minecraft/world/level/BlockGetter;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/phys/shapes/CollisionContext;)Lnet/minecraft/world/phys/shapes/VoxelShape;",
            at = @At("HEAD"), cancellable = true)
    private void kaleido$outline(BlockGetter level, BlockPos pos, CollisionContext context, CallbackInfoReturnable<VoxelShape> cir) {
        kaleido$shape(level, pos, false, cir);
    }

    @Inject(method = "getCollisionShape(Lnet/minecraft/world/level/BlockGetter;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/phys/shapes/CollisionContext;)Lnet/minecraft/world/phys/shapes/VoxelShape;",
            at = @At("HEAD"), cancellable = true)
    private void kaleido$collision(BlockGetter level, BlockPos pos, CollisionContext context, CallbackInfoReturnable<VoxelShape> cir) {
        kaleido$shape(level, pos, true, cir);
    }

    @Inject(method = "getCollisionShape(Lnet/minecraft/world/level/BlockGetter;Lnet/minecraft/core/BlockPos;)Lnet/minecraft/world/phys/shapes/VoxelShape;",
            at = @At("HEAD"), cancellable = true)
    private void kaleido$cachedCollision(BlockGetter level, BlockPos pos, CallbackInfoReturnable<VoxelShape> cir) {
        kaleido$shape(level, pos, true, cir);
    }

    @Inject(method = "getBlockSupportShape(Lnet/minecraft/world/level/BlockGetter;Lnet/minecraft/core/BlockPos;)Lnet/minecraft/world/phys/shapes/VoxelShape;",
            at = @At("HEAD"), cancellable = true)
    private void kaleido$support(BlockGetter level, BlockPos pos, CallbackInfoReturnable<VoxelShape> cir) {
        kaleido$shape(level, pos, true, cir);
    }

    @Inject(method = "isSuffocating(Lnet/minecraft/world/level/BlockGetter;Lnet/minecraft/core/BlockPos;)Z",
            at = @At("HEAD"), cancellable = true)
    private void kaleido$barrierSuffocation(BlockGetter view, BlockPos pos, CallbackInfoReturnable<Boolean> cir) {
        if (!BlockShapeGate.hasSections()) return;
        BlockState state = (BlockState) (Object) this;
        if (!state.is(Blocks.BARRIER)) return;

        // BlockCollisions can pass a chunk rather than the level. Never load or accept a stale chunk.
        if (view instanceof LevelChunk chunk) {
            if (!(chunk.getLevel() instanceof ClientLevel level) || level != Minecraft.getInstance().level
                    || level.getChunkSource().getChunkNow(pos.getX() >> 4, pos.getZ() >> 4) != chunk) return;
            view = level;
        }
        VoxelShape shape = SectionShapeClient.lookup(view, pos, state, true);
        if (shape != null && !Block.isShapeFullBlock(shape)) cir.setReturnValue(false);
    }

    @Inject(method = "isCollisionShapeFullBlock", at = @At("HEAD"), cancellable = true)
    private void kaleido$fullBlock(BlockGetter level, BlockPos pos, CallbackInfoReturnable<Boolean> cir) {
        BlockState state = (BlockState) (Object) this;
        if (state.isAir()) return;
        VoxelShape shape = SectionShapeClient.lookup(level, pos, state, true);
        if (shape != null) cir.setReturnValue(Block.isShapeFullBlock(shape));
        else if (kaleido$legacyShape(level) != null) cir.setReturnValue(false);
    }

    @Inject(method = "isFaceSturdy(Lnet/minecraft/world/level/BlockGetter;Lnet/minecraft/core/BlockPos;Lnet/minecraft/core/Direction;Lnet/minecraft/world/level/block/SupportType;)Z",
            at = @At("HEAD"), cancellable = true)
    private void kaleido$sturdy(BlockGetter level, BlockPos pos, Direction direction, net.minecraft.world.level.block.SupportType support, CallbackInfoReturnable<Boolean> cir) {
        BlockState state = (BlockState) (Object) this;
        if (state.isAir()) return;
        if (SectionShapeClient.lookup(level, pos, state, true) != null || kaleido$legacyShape(level) != null) {
            cir.setReturnValue(support.isSupporting(state, level, pos, direction));
        }
    }

    @Inject(method = "getDestroySpeed", at = @At("HEAD"), cancellable = true)
    private void kaleido$paintingHardness(BlockGetter level, BlockPos pos, CallbackInfoReturnable<Float> cir) {
        if (BlockShapeGate.hasLegacyShapes() && kaleido$painting(level) != null) {
            cir.setReturnValue(0.8F);
        }
    }

    @Inject(method = "getDestroyProgress", at = @At("HEAD"), cancellable = true)
    private void kaleido$paintingProgress(Player player, BlockGetter level, BlockPos pos, CallbackInfoReturnable<Float> cir) {
        if (BlockShapeGate.hasLegacyShapes() && kaleido$painting(level) != null) {
            cir.setReturnValue(player.getDestroySpeed(Blocks.STRUCTURE_VOID.defaultBlockState()) / 0.8F / 30.0F);
        }
    }
}
