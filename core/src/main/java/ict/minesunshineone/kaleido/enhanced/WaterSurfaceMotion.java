package ict.minesunshineone.kaleido.enhanced;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.core.BlockPos;
import net.minecraft.network.protocol.common.ServerboundCustomPayloadPacket;
import net.minecraft.network.protocol.common.custom.DiscardedPayload;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.lang.ref.WeakReference;

public final class WaterSurfaceMotion {
    private static final ThreadLocal<BlockPos.MutableBlockPos> CURSOR = ThreadLocal.withInitial(BlockPos.MutableBlockPos::new);
    private static WeakReference<ClientPacketListener> acknowledged = new WeakReference<>(null);
    private static final int[][] OFFSETS = {
            {1, 0, 1}, {1, 0, 0}, {1, -1, 0}, {1, 0, -1},
            {0, 0, 1}, {0, 0, 0}, {0, -1, 0}, {0, 0, -1},
            {-1, 0, 1}, {-1, 0, 0}, {-1, -1, 0}, {-1, 0, -1}
    };

    private WaterSurfaceMotion() { }

    public static void offer(ClientPacketListener listener, EnhancedPayloads packet) {
        byte[] data = packet.data();
        if (data == null || data.length != 0 || Minecraft.getInstance().getConnection() != listener || acknowledged.get() == listener) {
            return;
        }
        acknowledged = new WeakReference<>(listener);
        listener.send(new ServerboundCustomPayloadPacket(new DiscardedPayload(packet.type().id())));
    }

    public static void clear(ClientPacketListener listener) {
        if (listener == null || acknowledged.get() == listener) {
            acknowledged.clear();
        }
    }

    public static Vec3 collide(Entity actor, Vec3 movement) {
        if (movement.y > 0 || actor.isShiftKeyDown() || !UnifiedTrackedEffect.CAPTAIN.active(actor)) {
            return movement;
        }
        Level level = actor.level();
        int sx = actor.getBlockX();
        int sy = actor.getBlockY();
        int sz = actor.getBlockZ();
        AABB bb = actor.getBoundingBox();
        double minX = bb.minX - 0.5;
        double minY = bb.minY - 0.5;
        double minZ = bb.minZ - 0.5;
        double maxX = bb.maxX + 0.5;
        double maxY = bb.maxY + 0.5;
        double maxZ = bb.maxZ + 0.5;
        BlockPos.MutableBlockPos cursor = CURSOR.get();
        double y = movement.y;
        double actorY = actor.getY();
        for (int[] offset : OFFSETS) {
            int px = sx + offset[0];
            int py = sy + offset[1];
            int pz = sz + offset[2];
            cursor.set(px, py, pz);
            FluidState fluid = level.getFluidState(cursor);
            if (fluid.isEmpty() || !fluid.is(FluidTags.WATER)) {
                continue;
            }
            double surface = py + (double) fluid.getOwnHeight();
            if (px < maxX && px + 1.0 > minX
                    && surface < maxY && surface + 1.0 > minY
                    && pz < maxZ && pz + 1.0 > minZ) {
                y = Math.max(y, surface - actorY);
            }
        }
        if (y <= movement.y) {
            return movement;
        }
        actor.fallDistance = 0;
        actor.setOnGround(true);
        return new Vec3(movement.x, y, movement.z);
    }
}
