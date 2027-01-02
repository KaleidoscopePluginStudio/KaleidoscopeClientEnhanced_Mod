package ict.minesunshineone.kaleido.enhanced.wire;

import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.lang.ref.WeakReference;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** Unified wire protocol codecs and pure client-prediction math for Kaleidoscope Client Enhanced. */
public final class EnhancedWire {
    private EnhancedWire() { }

    public static final String NAMESPACE = "ict_kaleidoscope";

    // EntityType tags
    public static final String ACTIVE_TAG = "tundra_prediction/v1";
    public static final String SYNTHETIC_SNOW_TAG = "tundra_prediction/synthetic_snow_v1";

    // Existing public channels
    public static final String TUNDRA_TRACKED_CHANNEL = "tundra_prediction/tracked_v1";
    public static final String GRASS_STEALTH_CHANNEL = "grass_stealth_render/tracked_v1";
    public static final String NUMB_SELF_CHANNEL = "numb_crosshair/self_v1";
    public static final String TIPSY_TRACKED_CHANNEL = "tipsy_prediction/tracked_v1";
    public static final String WET_FLOOR_PAINTING_CHANNEL = "painting_wet_floor/v1";
    public static final String PAINTING_SHAPES_CHANNEL = "painting_shapes/v1";

    // Movement and rendering capabilities
    public static final String TROPICAL_CHANNEL = "tropical_prediction/tracked_v1";
    public static final String LAVA_SWIM_CHANNEL = "cap/fluid/swim/v1";
    public static final String DREAM_CHANNEL = "dream_motion/tracked_v1";
    public static final String CAPTAIN_CHANNEL = "cap/fluid/walk/v1";
    public static final String CAPTAIN_OFFER_CHANNEL = "cap/fluid/offer/v1";
    public static final String REVERSE_GRAVITY_CHANNEL = "cap/motion/inverted/v1";
    public static final String MOTION_OFFER_CHANNEL = "cap/motion/offer/v1";
    public static final String MULTI_JUMP_CHANNEL = "cap/motion/jumps/v1";
    public static final String CHEF_APPEARANCE_CHANNEL = "cap/appearance/uniform/v1";
    public static final String GLASSWARE_SHAPE_CHANNEL = "cap/shape/vessel/v1";

    // New enhanced v1 channels
    public static final String CLIENT_ENHANCED_CHANNEL = "client_enhanced/v1";
    public static final String NO_HUD_CHANNEL = "client_enhanced_no_hud/v1";
    public static final String EFFECT_SYNC_CHANNEL = "effect_sync/v1";
    public static final String BLOCK_HUD_CHANNEL = "block_hud/v1";
    public static final String FLATULENCE_SELF_CHANNEL = "flatulence_self/v1";
    public static final String TRASH_CAN_SEAT_CHANNEL = "trash_can_seat/v1";
    public static final String NUMB_TRACKED_CHANNEL = "numb_tracked/v1";
    public static final String SHAKER_USE_CHANNEL = "shaker_use/v1";
    public static final String OHH_YE_YE_CHANNEL = "cap/animation/dance/v1";
    public static final String TREASURE_SENSE_CHANNEL = "cap/highlight/containers/v1";
    public static final String HOSTILE_DETECTION_CHANNEL = "cap/highlight/hostiles/v1";
    public static final String BOATING_MASTER_CHANNEL = "cap/motion/boat/v1";
    public static final String GHOST_SELF_CHANNEL = "ghost_prediction/self_v1";

    public static final int TRACKED_BYTES = Integer.BYTES + 2 * Long.BYTES + 1;
    public static final int SHAKER_USE_BYTES = 1 + 2 * Integer.BYTES;
    public static final int MAX_VARIABLE_PAYLOAD_BYTES = 131_072;

    public static String ackChannel(boolean supportsOptions, boolean enabled) {
        return supportsOptions && !enabled ? NO_HUD_CHANNEL : CLIENT_ENHANCED_CHANNEL;
    }

    public static final int CAT_BENEFICIAL = 0;
    public static final int CAT_NEUTRAL = 1;
    public static final int CAT_HARMFUL = 2;

    public static final int ITEM_FLAG_GLINT = 0x01;
    public static final int ITEM_FLAG_COMPACT_GRID = 0x02;

    // -------------------------------------------------------------------------
    // Standard 21-byte Tracked payload
    // -------------------------------------------------------------------------
    public record Tracked(int entityId, UUID identity, boolean enabled) {
        public byte[] encode() {
            return ByteBuffer.allocate(TRACKED_BYTES)
                    .putInt(this.entityId)
                    .putLong(this.identity.getMostSignificantBits())
                    .putLong(this.identity.getLeastSignificantBits())
                    .put((byte) (this.enabled ? 1 : 0))
                    .array();
        }

        public static Tracked read(byte[] data) {
            if (data == null || data.length != TRACKED_BYTES || data[TRACKED_BYTES - 1] < 0 || data[TRACKED_BYTES - 1] > 1) {
                return null;
            }
            ByteBuffer input = ByteBuffer.wrap(data);
            return new Tracked(input.getInt(), new UUID(input.getLong(), input.getLong()), input.get() == 1);
        }
    }

    // -------------------------------------------------------------------------
    // effect_sync/v1
    // -------------------------------------------------------------------------
    public record EffectEntry(String effectId, int amplifier, int remainingTicks, int category, int rgbColor, String displayName) { }

    public record EffectSyncPacket(String sourceKey, List<EffectEntry> entries) {
        public byte[] encode() {
            try {
                ByteArrayOutputStream raw = new ByteArrayOutputStream();
                DataOutputStream out = new DataOutputStream(raw);
                out.writeByte(1);
                writeUtf8(out, this.sourceKey);
                int count = Math.min(this.entries.size(), 256);
                out.writeShort(count);
                for (int i = 0; i < count; i++) {
                    EffectEntry entry = this.entries.get(i);
                    writeUtf8(out, entry.effectId());
                    out.writeByte(entry.amplifier() & 0xFF);
                    out.writeInt(Math.max(0, entry.remainingTicks()));
                    out.writeByte(entry.category() & 0xFF);
                    out.writeInt(entry.rgbColor());
                    writeUtf8(out, entry.displayName() == null ? "" : entry.displayName());
                }
                return raw.toByteArray();
            } catch (IOException impossible) {
                throw new AssertionError(impossible);
            }
        }

        public static EffectSyncPacket decode(byte[] data) {
            if (data == null || data.length < 4 || data.length > MAX_VARIABLE_PAYLOAD_BYTES) {
                return null;
            }
            ByteBuffer buf = ByteBuffer.wrap(data);
            int version = buf.get() & 0xFF;
            if (version != 1) {
                return null;
            }
            String sourceKey = readUtf8(buf);
            if (sourceKey == null || sourceKey.isEmpty() || buf.remaining() < 2) {
                return null;
            }
            int count = buf.getShort() & 0xFFFF;
            if (count > 256) {
                return null;
            }
            List<EffectEntry> entries = new ArrayList<>(count);
            for (int i = 0; i < count; i++) {
                String effectId = readUtf8(buf);
                if (effectId == null || effectId.isEmpty() || buf.remaining() < 10) {
                    return null;
                }
                int amplifier = buf.get() & 0xFF;
                int remainingTicks = buf.getInt();
                int category = buf.get() & 0xFF;
                int rgbColor = buf.getInt();
                String displayName = readUtf8(buf);
                if (displayName == null || remainingTicks < 0 || category > 2) {
                    return null;
                }
                entries.add(new EffectEntry(effectId, amplifier, remainingTicks, category, rgbColor, displayName));
            }
            if (buf.hasRemaining()) {
                return null;
            }
            return new EffectSyncPacket(sourceKey, List.copyOf(entries));
        }
    }

    // -------------------------------------------------------------------------
    // block_hud/v1
    // -------------------------------------------------------------------------
    public record BlockHudItem(
            String baseItemId,
            String itemModelId,
            int customModelData,
            int tintColor,
            int flags,
            int count,
            String label
    ) {
        public boolean glint() {
            return (this.flags & ITEM_FLAG_GLINT) != 0;
        }

        public boolean compactGrid() {
            return (this.flags & ITEM_FLAG_COMPACT_GRID) != 0;
        }

        public boolean isSpriteMode() {
            return (this.baseItemId == null || this.baseItemId.isEmpty())
                    && this.itemModelId != null && !this.itemModelId.isEmpty();
        }
    }

    public record BlockHudBar(String label, float progress, int fillColor, String valueText) { }

    public record BlockHudLine(String text, int color) { }

    public record BlockHudPacket(
            String title,
            int accentColor,
            String subtitle,
            String bottomCounter,
            List<BlockHudItem> items,
            List<BlockHudBar> bars,
            List<BlockHudLine> lines
    ) {
        public byte[] encode() {
            try {
                ByteArrayOutputStream raw = new ByteArrayOutputStream();
                DataOutputStream out = new DataOutputStream(raw);
                out.writeByte(1);
                writeUtf8(out, this.title);
                out.writeInt(this.accentColor);
                writeUtf8(out, this.subtitle);
                writeUtf8(out, this.bottomCounter);
                int itemCount = Math.min(this.items.size(), 64);
                out.writeShort(itemCount);
                for (int i = 0; i < itemCount; i++) {
                    BlockHudItem item = this.items.get(i);
                    writeUtf8(out, item.baseItemId());
                    writeUtf8(out, item.itemModelId());
                    out.writeInt(item.customModelData());
                    out.writeInt(item.tintColor());
                    out.writeByte(item.flags() & 0xFF);
                    out.writeInt(item.count());
                    writeUtf8(out, item.label());
                }
                int barCount = Math.min(this.bars.size(), 16);
                out.writeShort(barCount);
                for (int i = 0; i < barCount; i++) {
                    BlockHudBar bar = this.bars.get(i);
                    writeUtf8(out, bar.label());
                    out.writeFloat(Math.clamp(bar.progress(), 0.0f, 1.0f));
                    out.writeInt(bar.fillColor());
                    writeUtf8(out, bar.valueText());
                }
                int lineCount = Math.min(this.lines.size(), 32);
                out.writeShort(lineCount);
                for (int i = 0; i < lineCount; i++) {
                    BlockHudLine line = this.lines.get(i);
                    writeUtf8(out, line.text());
                    out.writeInt(line.color());
                }
                return raw.toByteArray();
            } catch (IOException impossible) {
                throw new AssertionError(impossible);
            }
        }

        public static BlockHudPacket decode(byte[] data) {
            if (data == null || data.length < 15 || data.length > MAX_VARIABLE_PAYLOAD_BYTES) {
                return null;
            }
            ByteBuffer buf = ByteBuffer.wrap(data);
            if ((buf.get() & 0xFF) != 1) {
                return null;
            }
            String title = readUtf8(buf);
            if (title == null || buf.remaining() < 4) {
                return null;
            }
            int accentColor = buf.getInt();
            String subtitle = readUtf8(buf);
            String bottomCounter = readUtf8(buf);
            if (subtitle == null || bottomCounter == null || buf.remaining() < 2) {
                return null;
            }
            int itemCount = buf.getShort() & 0xFFFF;
            if (itemCount > 64) {
                return null;
            }
            List<BlockHudItem> items = new ArrayList<>(itemCount);
            for (int i = 0; i < itemCount; i++) {
                String baseItemId = readUtf8(buf);
                String itemModelId = readUtf8(buf);
                if (baseItemId == null || itemModelId == null || buf.remaining() < 13) {
                    return null;
                }
                int customModelData = buf.getInt();
                int tintColor = buf.getInt();
                int flags = buf.get() & 0xFF;
                int count = Math.clamp(buf.getInt(), 0, 999_999);
                String label = readUtf8(buf);
                if (label == null) {
                    return null;
                }
                items.add(new BlockHudItem(baseItemId, itemModelId, customModelData, tintColor, flags, count, label));
            }
            if (buf.remaining() < 2) {
                return null;
            }
            int barCount = buf.getShort() & 0xFFFF;
            if (barCount > 16) {
                return null;
            }
            List<BlockHudBar> bars = new ArrayList<>(barCount);
            for (int i = 0; i < barCount; i++) {
                String label = readUtf8(buf);
                if (label == null || buf.remaining() < 8) {
                    return null;
                }
                float rawProgress = buf.getFloat();
                float progress = Float.isFinite(rawProgress) ? Math.clamp(rawProgress, 0.0f, 1.0f) : 0.0f;
                int fillColor = buf.getInt();
                String valueText = readUtf8(buf);
                if (valueText == null) {
                    return null;
                }
                bars.add(new BlockHudBar(label, progress, fillColor, valueText));
            }
            if (buf.remaining() < 2) {
                return null;
            }
            int lineCount = buf.getShort() & 0xFFFF;
            if (lineCount > 32) {
                return null;
            }
            List<BlockHudLine> lines = new ArrayList<>(lineCount);
            for (int i = 0; i < lineCount; i++) {
                String text = readUtf8(buf);
                if (text == null || buf.remaining() < 4) {
                    return null;
                }
                int color = buf.getInt();
                lines.add(new BlockHudLine(text, color));
            }
            if (buf.hasRemaining()) {
                return null;
            }
            return new BlockHudPacket(title, accentColor, subtitle, bottomCounter,
                    List.copyOf(items), List.copyOf(bars), List.copyOf(lines));
        }
    }

    // -------------------------------------------------------------------------
    // shaker_use/v1
    // -------------------------------------------------------------------------
    public record ShakerUsePacket(boolean active, int ticksUsing, int maxTicks) {
        public byte[] encode() {
            return ByteBuffer.allocate(SHAKER_USE_BYTES)
                    .put((byte) (this.active ? 1 : 0))
                    .putInt(Math.max(0, this.ticksUsing))
                    .putInt(Math.max(0, this.maxTicks))
                    .array();
        }

        public static ShakerUsePacket decode(byte[] data) {
            if (data == null || data.length != SHAKER_USE_BYTES) {
                return null;
            }
            byte flag = data[0];
            if (flag != 0 && flag != 1) {
                return null;
            }
            ByteBuffer buf = ByteBuffer.wrap(data);
            buf.get();
            int ticksUsing = buf.getInt();
            int maxTicks = buf.getInt();
            if (ticksUsing < 0 || maxTicks < 0) {
                return null;
            }
            return new ShakerUsePacket(flag == 1, ticksUsing, maxTicks);
        }
    }

    // -------------------------------------------------------------------------
    // Container highlights
    // -------------------------------------------------------------------------
    public record BlockCoord(int x, int y, int z) { }

    public record TreasureSensePacket(List<BlockCoord> blocks, int[] entityIds) {
        public byte[] encode() {
            int bCount = Math.min(this.blocks.size(), 256);
            int eCount = Math.min(this.entityIds.length, 128);
            ByteBuffer buf = ByteBuffer.allocate(1 + 2 + bCount * 12 + 2 + eCount * 4);
            buf.put((byte) 1);
            buf.putShort((short) bCount);
            for (int i = 0; i < bCount; i++) {
                BlockCoord c = this.blocks.get(i);
                buf.putInt(c.x()).putInt(c.y()).putInt(c.z());
            }
            buf.putShort((short) eCount);
            for (int i = 0; i < eCount; i++) {
                buf.putInt(this.entityIds[i]);
            }
            return buf.array();
        }

        public static TreasureSensePacket decode(byte[] data) {
            if (data == null || data.length < 5 || data.length > MAX_VARIABLE_PAYLOAD_BYTES) {
                return null;
            }
            ByteBuffer buf = ByteBuffer.wrap(data);
            if ((buf.get() & 0xFF) != 1) {
                return null;
            }
            int blockCount = buf.getShort() & 0xFFFF;
            if (blockCount > 256 || buf.remaining() < blockCount * 12 + 2) {
                return null;
            }
            List<BlockCoord> blocks = new ArrayList<>(blockCount);
            for (int i = 0; i < blockCount; i++) {
                blocks.add(new BlockCoord(buf.getInt(), buf.getInt(), buf.getInt()));
            }
            int entityCount = buf.getShort() & 0xFFFF;
            if (entityCount > 128 || buf.remaining() != entityCount * 4) {
                return null;
            }
            int[] entityIds = new int[entityCount];
            for (int i = 0; i < entityCount; i++) {
                entityIds[i] = buf.getInt();
            }
            return new TreasureSensePacket(List.copyOf(blocks), entityIds);
        }
    }

    // -------------------------------------------------------------------------
    // Small fixed-size decoders & math helpers
    // -------------------------------------------------------------------------
    /** 0 = disabled, 1 = legacy double slab, 2 = non-occluding copper grate. */
    public static int glasswareCarrier(byte[] bytes) {
        return bytes != null && bytes.length == 1 && (bytes[0] == 1 || bytes[0] == 2) ? bytes[0] : 0;
    }

    /** Big-endian int amplifier in [-1..255] (-1 = off). Used by multi_jump & boating_master. */
    public static Integer readAmplifier(byte[] bytes) {
        if (bytes == null || bytes.length != Integer.BYTES) {
            return null;
        }
        int n = ByteBuffer.wrap(bytes).getInt();
        return n >= -1 && n <= 255 ? n : null;
    }

    public static byte[] encodeAmplifier(int amplifier) {
        return ByteBuffer.allocate(Integer.BYTES).putInt(amplifier).array();
    }

    public static float tundraSpeed(float friction) {
        return 1.1f + Math.max(1.0f - friction, 0.0f) * 0.5f;
    }

    public static float tropicalSpeed(float friction, float movementEfficiency) {
        float bonus = 1.0f + Math.max(1.0f - friction, 0.0f) * 0.2f;
        return bonus + movementEfficiency * (1.0f - bonus);
    }

    public static float tipsyRoll(double tick) {
        return (float) (Math.sin(tick / 19.0) * 0.6 + Math.cos(tick / 13.0) * 0.3 + Math.sin(tick / 9.0) * 0.1);
    }

    public static double numbAngle(long nanoTime) {
        return nanoTime * 0.0000000022D;
    }

    public static float numbX(double angle) {
        return (float) (Math.cos(angle) * 24.0D);
    }

    public static float numbY(double angle) {
        return (float) (Math.sin(angle) * 24.0D);
    }

    public static boolean activeTagMember(List<Integer> memberIds, int playerType) {
        return playerType >= 0 && memberIds != null && memberIds.size() == 1 && memberIds.getFirst() == playerType;
    }

    /** Render-only self state. Both the packet listener and local actor must still be current. */
    public static final class SelfEffect {
        private WeakReference<Object> listener = new WeakReference<>(null);
        private WeakReference<Object> actor = new WeakReference<>(null);

        public void accept(Object from, Object current, Object local, int entityId, UUID id, byte[] payload) {
            if (from == null || from != current || local == null || payload == null) {
                return;
            }
            if (payload.length == 0) {
                clear();
                return;
            }
            Tracked tracked = Tracked.read(payload);
            if (tracked == null || tracked.entityId() != entityId || !tracked.identity().equals(id)) {
                return;
            }
            if (!tracked.enabled()) {
                clear();
                return;
            }
            this.listener = new WeakReference<>(from);
            this.actor = new WeakReference<>(local);
        }

        public boolean enabled(Object current, Object local) {
            return current != null && local != null && this.listener.get() == current && this.actor.get() == local;
        }

        public void clear() {
            this.listener.clear();
            this.actor.clear();
        }
    }

    public static final class Session {
        private WeakReference<Object> enabledListener;
        private boolean syntheticSnow;

        public void accept(Object listener, Object currentListener, boolean hasEntitySnapshot,
                           List<Integer> memberIds, List<Integer> syntheticSnowIds, int playerType) {
            if (listener == null || listener != currentListener || !hasEntitySnapshot) {
                return;
            }
            this.enabledListener = activeTagMember(memberIds, playerType) ? new WeakReference<>(listener) : null;
            this.syntheticSnow = this.enabledListener != null && activeTagMember(syntheticSnowIds, playerType);
        }

        public boolean syntheticSnow(Object currentListener) {
            return this.syntheticSnow && enabled(currentListener);
        }

        public boolean hasAny() {
            return this.enabledListener != null;
        }

        public boolean enabled(Object currentListener) {
            return currentListener != null && this.enabledListener != null && this.enabledListener.get() == currentListener;
        }

        public void clear() {
            this.enabledListener = null;
            this.syntheticSnow = false;
        }
    }

    public static final class MultiJump {
        private int remaining;
        private boolean held;

        public void reset() {
            this.remaining = 0;
            this.held = false;
        }

        public boolean candidate(boolean grounded, boolean climbable, boolean jumping) {
            return !grounded && jumping && !this.held && (this.remaining > 0 || climbable);
        }

        public boolean step(int amplifier, boolean grounded, boolean climbable, boolean allowed, boolean falling, boolean jumping) {
            if (amplifier < 0) {
                reset();
                return false;
            }
            if (grounded || climbable) {
                this.remaining = amplifier + 1;
            }
            boolean use = candidate(grounded, climbable, jumping) && allowed && falling;
            if (use) {
                this.remaining--;
            }
            this.held = jumping;
            return use;
        }
    }

    private static void writeUtf8(DataOutputStream out, String value) throws IOException {
        byte[] bytes = (value == null ? "" : value).getBytes(StandardCharsets.UTF_8);
        if (bytes.length > 65535) {
            throw new IllegalArgumentException("UTF-8 string exceeds u16 length: " + bytes.length);
        }
        out.writeShort(bytes.length);
        out.write(bytes);
    }

    private static String readUtf8(ByteBuffer buf) {
        if (buf.remaining() < 2) {
            return null;
        }
        int len = buf.getShort() & 0xFFFF;
        if (buf.remaining() < len) {
            return null;
        }
        byte[] bytes = new byte[len];
        buf.get(bytes);
        return new String(bytes, StandardCharsets.UTF_8);
    }
}
