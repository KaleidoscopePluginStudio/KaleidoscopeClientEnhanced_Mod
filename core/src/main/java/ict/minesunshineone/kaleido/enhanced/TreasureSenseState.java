package ict.minesunshineone.kaleido.enhanced;

import ict.minesunshineone.kaleido.enhanced.wire.EnhancedWire;
import it.unimi.dsi.fastutil.ints.IntList;
import it.unimi.dsi.fastutil.ints.IntOpenHashSet;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;

import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.List;

/** The server sends full snapshots only when targets change, even while rendering is disabled. */
public final class TreasureSenseState {
    public static final int GOLD_ARGB = 0xFFFFD700;
    public static final int GOLD_RGB = 0xFFD700;

    private static WeakReference<ClientPacketListener> owner = new WeakReference<>(null);
    private static WeakReference<ClientLevel> world = new WeakReference<>(null);
    private static List<BlockPos> highlightedBlocks = List.of();
    private static final IntOpenHashSet HIGHLIGHTED_ENTITIES = new IntOpenHashSet();

    private TreasureSenseState() { }

    public static void receive(ClientPacketListener listener, byte[] data) {
        Minecraft mc = Minecraft.getInstance();
        if (data == null || listener == null || mc.getConnection() != listener || !EnhancedHandshake.isConnected(listener)
                || mc.level == null || listener.getLevel() != mc.level) {
            return;
        }
        if (data.length == 0) {
            clear(listener);
            return;
        }
        EnhancedWire.TreasureSensePacket pkt = EnhancedWire.TreasureSensePacket.decode(data);
        if (pkt == null) {
            return;
        }
        List<BlockPos> blocks = new ArrayList<>(pkt.blocks().size());
        for (EnhancedWire.BlockCoord c : pkt.blocks()) {
            blocks.add(new BlockPos(c.x(), c.y(), c.z()));
        }
        // Never rebind the previous snapshot to a new connection on a malformed packet.
        owner = new WeakReference<>(listener);
        world = new WeakReference<>(mc.level);
        highlightedBlocks = List.copyOf(blocks);
        HIGHLIGHTED_ENTITIES.clear();
        for (int id : pkt.entityIds()) {
            HIGHLIGHTED_ENTITIES.add(id);
        }
    }

    public static void forget(ClientPacketListener listener, IntList ids) {
        if (HIGHLIGHTED_ENTITIES.isEmpty() || listener == null || owner.get() != listener || world.get() != listener.getLevel()) {
            return;
        }
        for (int i = 0; i < ids.size(); i++) {
            HIGHLIGHTED_ENTITIES.remove(ids.getInt(i));
        }
    }

    public static void clear(ClientPacketListener listener) {
        if (listener == null || owner.get() == listener) {
            highlightedBlocks = List.of();
            HIGHLIGHTED_ENTITIES.clear();
            owner.clear();
            world.clear();
        }
    }

    private static boolean visible(Minecraft mc) {
        ClientPacketListener listener = mc.getConnection();
        return listener != null && listener == owner.get() && EnhancedHandshake.isConnected(listener)
                && mc.level != null && mc.level == world.get() && mc.level == listener.getLevel()
                && EnhancedConfig.get().treasureSenseXrayEnabled;
    }

    public static boolean hasBlocks() {
        return !blocks().isEmpty();
    }

    public static List<BlockPos> blocks() {
        return !highlightedBlocks.isEmpty() && visible(Minecraft.getInstance()) ? highlightedBlocks : List.of();
    }

    public static boolean isTreasureMinecart(Entity entity) {
        if (HIGHLIGHTED_ENTITIES.isEmpty() || entity == null || entity.isRemoved()
                || !HIGHLIGHTED_ENTITIES.contains(entity.getId())) {
            return false;
        }
        Minecraft mc = Minecraft.getInstance();
        return visible(mc) && entity.level() == mc.level && mc.level.getEntity(entity.getId()) == entity;
    }
}
