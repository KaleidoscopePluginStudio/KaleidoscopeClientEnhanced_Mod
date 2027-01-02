package ict.minesunshineone.kaleido.enhanced;

import net.minecraft.core.BlockPos;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.vehicle.minecart.AbstractMinecartContainer;

import java.util.List;

/** Treasure Sense X-ray renderer for MC 1.21.11-26.3 (native Gizmos). */
public final class TreasureSenseClientEffect {
    private static final GizmoStyle GOLD_WIREFRAME = GizmoStyle.stroke(TreasureSenseState.GOLD_ARGB, 2.0f);

    private TreasureSenseClientEffect() { }

    public static void emitGizmos() {
        List<BlockPos> blocks = TreasureSenseState.blocks();
        if (blocks.isEmpty()) {
            return;
        }
        for (BlockPos pos : blocks) {
            Gizmos.cuboid(pos, GOLD_WIREFRAME).setAlwaysOnTop();
        }
    }

    public static boolean isTreasureMinecart(Entity entity) {
        return entity instanceof AbstractMinecartContainer && TreasureSenseState.isTreasureMinecart(entity);
    }
}
