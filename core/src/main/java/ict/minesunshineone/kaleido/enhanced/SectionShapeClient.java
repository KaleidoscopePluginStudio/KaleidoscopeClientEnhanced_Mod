package ict.minesunshineone.kaleido.enhanced;

import ict.minesunshineone.kaleido.enhanced.wire.ShapeSections;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.protocol.common.ServerboundCustomPayloadPacket;
import net.minecraft.network.protocol.common.custom.DiscardedPayload;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.BooleanOp;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.slf4j.LoggerFactory;

import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Coordinate grants belong to the play listener, never to a global block state or its vanilla cache. */
public final class SectionShapeClient {
    public interface Connection {
        SectionShapeClient kaleido$sectionShapes();
    }

    private static final boolean DEBUG = Boolean.getBoolean("kaleidoscope.shapeDebug");
    private final ShapeSections<Entry> grants = new ShapeSections<>(Entry::new);
    private volatile Set<Block> carriers = Set.of();
    private volatile long lastNanos;
    private final int[] packets = new int[6];
    private int rejected, outlines, collisions, mismatches;
    private long lastReport;

    void offer(ClientPacketListener listener, byte[] data) {
        if (!grants.offer(EnhancedHandshake.isConnected(listener), data)) return;
        // Older servers ignore this optional capability and still receive the original ACK.
        listener.send(new ServerboundCustomPayloadPacket(new DiscardedPayload(
                ClientIds.of(EnhancedPayloads.SHAPE_OFFER.id().getNamespace(), ShapeSections.APPEND))));
        listener.send(acknowledgement());
        if (DEBUG) LoggerFactory.getLogger("KaleidoscopeClientEnhanced").info("[shape] offer acknowledged");
    }

    static ServerboundCustomPayloadPacket acknowledgement() {
        return new ServerboundCustomPayloadPacket(new DiscardedPayload(EnhancedPayloads.SHAPE_OFFER.id()));
    }

    void receive(ClientPacketListener listener, byte[] data) {
        ClientLevel level = Minecraft.getInstance().level;
        long now = System.nanoTime();
        lastNanos = now;
        boolean accepted = EnhancedHandshake.isConnected(listener) && level != null && level == listener.getLevel()
                && grants.receive(level, data, now);
        if (accepted) {
            if (data.length == 0) {
                carriers = Set.of();
            } else if (data[0] == 1 || data[0] == ShapeSections.PAGE) {
                rebuildCarriers();
            }
        }
        if (DEBUG) {
            if (accepted) packets[data.length == 0 ? 0 : data[0]]++;
            else rejected++;
        }
        BlockShapeGate.setSectionsActive(grants.sectionCount() != 0, carriers);
    }

    // Vanilla registry entries are stable; never walk the whole registry for each new bottle.
    private static final class VanillaBlocks {
        static final Map<String, Block> BY_PATH = new HashMap<>();
        static {
            for (Block block : (Iterable<Block>) BuiltInRegistries.BLOCK) {
                var key = BuiltInRegistries.BLOCK.getKey(block);
                if (key != null && "minecraft".equals(key.getNamespace())) BY_PATH.put(key.getPath(), block);
            }
        }
    }

    private void rebuildCarriers() {
        Set<Block> blocks = new HashSet<>();
        for (Entry entry : grants.dictionarySnapshot()) {
            if (entry == null) continue;
            Block block = entry.carrierBlock();
            if (block != null) blocks.add(block);
        }
        carriers = Set.copyOf(blocks);
    }

    void reset(boolean disconnect) {
        grants.reset(disconnect);
        if (disconnect) carriers = Set.of();
    }

    public static void tick() {
        if (!BlockShapeGate.hasSections() && !DEBUG) return;
        if (!(Minecraft.getInstance().getConnection() instanceof Connection connection)) return;
        SectionShapeClient client = connection.kaleido$sectionShapes();
        long now = System.nanoTime();
        client.lastNanos = now;
        client.grants.expire(now);
        BlockShapeGate.setSectionsActive(client.grants.sectionCount() != 0, client.carriers);
        if (DEBUG && (client.lastReport == 0 || now - client.lastReport >= 5_000_000_000L)) client.report(now);
    }

    private void report(long now) {
        lastReport = now;
        if (grants.sectionCount() + rejected + outlines + collisions + mismatches == 0
                && Arrays.stream(packets).sum() == 0) return;
        LoggerFactory.getLogger("KaleidoscopeClientEnhanced").info(
                "[shape] sections={} clear={} dictionary={} replace={} delta={} renew={} pages={} rejected={} outlineHits={} collisionHits={} carrierMismatch={}",
                grants.sectionCount(), packets[0], packets[1], packets[2], packets[3], packets[4], packets[5], rejected, outlines, collisions, mismatches);
        Arrays.fill(packets, 0);
        rejected = outlines = collisions = mismatches = 0;
    }

    public static VoxelShape lookup(BlockGetter level, BlockPos pos, BlockState state, boolean collision) {
        Block block = state.getBlock();
        if (!BlockShapeGate.hasCarrier(block) || !(level instanceof ClientLevel) || state.isAir()) return null;
        Minecraft mc = Minecraft.getInstance();
        if (mc == null || mc.level != level) return null;
        ClientPacketListener listener = mc.getConnection();
        if (!(listener instanceof Connection connection) || listener.getLevel() != level
                || !EnhancedHandshake.isConnected(listener)) return null;
        SectionShapeClient client = connection.kaleido$sectionShapes();
        long now = client.lastNanos;
        if (now == 0L) now = System.nanoTime();
        Entry entry = client.grants.lookup(level, pos.getX(), pos.getY(), pos.getZ(), now);
        if (entry == null) return null;
        if (entry.carrierBlock() != block) {
            if (DEBUG) client.mismatches++;
            return null;
        }
        if (DEBUG) {
            if (collision) client.collisions++;
            else client.outlines++;
        }
        return entry.shape(collision);
    }

    /** Only materialize geometry for definitions that actually match a queried block. Empty is not a miss. */
    static final class Entry {
        private final ShapeSections.Definition definition;
        final String path;
        private Block carrierBlock;
        private volatile boolean carrierResolved;
        private volatile VoxelShape outline, collision;

        Entry(ShapeSections.Definition definition) {
            this.definition = definition;
            this.path = definition.carrier().substring("minecraft:".length());
        }

        boolean matches(String namespace, String blockPath) {
            return "minecraft".equals(namespace) && path.equals(blockPath);
        }

        Block carrierBlock() {
            if (!carrierResolved) {
                carrierBlock = VanillaBlocks.BY_PATH.get(path);
                carrierResolved = true;
            }
            return carrierBlock;
        }

        VoxelShape shape(boolean useCollision) {
            VoxelShape cached = useCollision ? collision : outline;
            if (cached != null) return cached;
            VoxelShape shape = build(useCollision ? definition.collision() : definition.outline());
            if (definition.outline() == definition.collision()) outline = collision = shape;
            else if (useCollision) collision = shape;
            else outline = shape;
            return shape;
        }

        private static VoxelShape build(List<ShapeSections.Box> boxes) {
            VoxelShape result = Shapes.empty();
            for (ShapeSections.Box box : boxes) {
                VoxelShape part = Shapes.box(box.x0() / 256.0, box.y0() / 256.0, box.z0() / 256.0,
                        box.x1() / 256.0, box.y1() / 256.0, box.z1() / 256.0);
                result = Shapes.joinUnoptimized(result, part, BooleanOp.OR);
            }
            return result.optimize();
        }
    }
}
