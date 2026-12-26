package ict.minesunshineone.kaleido.enhanced;

import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.material.FluidState;

public final class LavaSwimming {
    private LavaSwimming() { }

    public static boolean active(Entity entity) {
        return UnifiedTrackedEffect.LAVA_SWIM.active(entity);
    }

    public static FluidState activeLava(Entity entity) {
        if (!active(entity)) {
            return null;
        }
        FluidState state = entity.level().getFluidState(entity.blockPosition());
        return state.is(FluidTags.LAVA) ? state : null;
    }

    /** True while entity has lava_swim AND is physically standing/swimming in lava (suppresses fire overlay & flames). */
    public static boolean suppressFire(Entity entity) {
        if (!active(entity)) {
            return false;
        }
        var feet = entity.blockPosition();
        FluidState atFeet = entity.level().getFluidState(feet);
        if (atFeet.is(FluidTags.LAVA)) {
            return true;
        }
        int eyeY = (int) Math.floor(entity.getEyeY());
        if (eyeY == entity.getBlockY()) {
            return false;
        }
        FluidState atEye = entity.level().getFluidState(net.minecraft.core.BlockPos.containing(entity.getX(), entity.getEyeY(), entity.getZ()));
        return atEye.is(FluidTags.LAVA);
    }
}
