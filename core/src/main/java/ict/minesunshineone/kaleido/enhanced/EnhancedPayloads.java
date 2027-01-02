package ict.minesunshineone.kaleido.enhanced;

import ict.minesunshineone.kaleido.enhanced.wire.CapabilityBindings;
import ict.minesunshineone.kaleido.enhanced.wire.EnhancedWire;
import ict.minesunshineone.kaleido.enhanced.wire.OilMotion;
import ict.minesunshineone.kaleido.enhanced.wire.OilPressMotion;
import ict.minesunshineone.kaleido.enhanced.wire.ShapeSections;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/** Unified registry of ict_kaleidoscope:* S2C CustomPacketPayload types & codecs (MC 1.21–26.3). */
public record EnhancedPayloads(Type<EnhancedPayloads> type, byte[] data, boolean extension) implements CustomPacketPayload {
    public static final Type<EnhancedPayloads> TUNDRA_TRACKED = type(EnhancedWire.TUNDRA_TRACKED_CHANNEL);
    public static final Type<EnhancedPayloads> GRASS_STEALTH = type(EnhancedWire.GRASS_STEALTH_CHANNEL);
    public static final Type<EnhancedPayloads> NUMB_SELF = type(EnhancedWire.NUMB_SELF_CHANNEL);
    public static final Type<EnhancedPayloads> TIPSY_TRACKED = type(EnhancedWire.TIPSY_TRACKED_CHANNEL);
    public static final Type<EnhancedPayloads> WET_FLOOR_PAINTING = type(EnhancedWire.WET_FLOOR_PAINTING_CHANNEL);
    public static final Type<EnhancedPayloads> PAINTING_SHAPES = type(EnhancedWire.PAINTING_SHAPES_CHANNEL);
    public static final Type<EnhancedPayloads> SHAPE_OFFER = type(ShapeSections.OFFER);
    public static final Type<EnhancedPayloads> SHAPE_SECTION = type(ShapeSections.SECTION);
    public static final Type<EnhancedPayloads> OIL_OFFER = type(OilMotion.OFFER);
    public static final Type<EnhancedPayloads> OIL_SELF = type(OilMotion.SELF);
    public static final Type<EnhancedPayloads> OIL_PRESS = type(OilPressMotion.CHANNEL);

    public static final Type<EnhancedPayloads> TROPICAL = type(EnhancedWire.TROPICAL_CHANNEL);
    public static final Type<EnhancedPayloads> LAVA_SWIM = type(EnhancedWire.LAVA_SWIM_CHANNEL);
    public static final Type<EnhancedPayloads> DREAM = type(EnhancedWire.DREAM_CHANNEL);
    public static final Type<EnhancedPayloads> CAPTAIN = type(EnhancedWire.CAPTAIN_CHANNEL);
    public static final Type<EnhancedPayloads> CAPTAIN_OFFER = type(EnhancedWire.CAPTAIN_OFFER_CHANNEL);
    public static final Type<EnhancedPayloads> REVERSE_GRAVITY = type(EnhancedWire.REVERSE_GRAVITY_CHANNEL);
    public static final Type<EnhancedPayloads> MOTION_OFFER = type(EnhancedWire.MOTION_OFFER_CHANNEL);
    public static final Type<EnhancedPayloads> MULTI_JUMP = type(EnhancedWire.MULTI_JUMP_CHANNEL);
    public static final Type<EnhancedPayloads> CHEF_APPEARANCE = type(EnhancedWire.CHEF_APPEARANCE_CHANNEL);
    public static final Type<EnhancedPayloads> GLASSWARE_SHAPE = type(EnhancedWire.GLASSWARE_SHAPE_CHANNEL);

    public static final Type<EnhancedPayloads> CLIENT_ENHANCED = type(EnhancedWire.CLIENT_ENHANCED_CHANNEL);
    public static final Type<EnhancedPayloads> NO_HUD = type(EnhancedWire.NO_HUD_CHANNEL);
    public static final Type<EnhancedPayloads> EFFECT_SYNC = type(EnhancedWire.EFFECT_SYNC_CHANNEL);
    public static final Type<EnhancedPayloads> CATALOG_OFFER = type("catalog_offer/v1");
    public static final Type<EnhancedPayloads> CATALOG = type("catalog/v1");
    public static final Type<EnhancedPayloads> INSPECT_OFFER = type("inspect_offer/v1");
    public static final Type<EnhancedPayloads> INSPECT = type("inspect/v1");
    public static final Type<EnhancedPayloads> BLOCK_HUD = type(EnhancedWire.BLOCK_HUD_CHANNEL);
    public static final Type<EnhancedPayloads> FLATULENCE_SELF = type(EnhancedWire.FLATULENCE_SELF_CHANNEL);
    public static final Type<EnhancedPayloads> TRASH_CAN_SEAT = type(EnhancedWire.TRASH_CAN_SEAT_CHANNEL);
    public static final Type<EnhancedPayloads> NUMB_TRACKED = type(EnhancedWire.NUMB_TRACKED_CHANNEL);
    public static final Type<EnhancedPayloads> SHAKER_USE = type(EnhancedWire.SHAKER_USE_CHANNEL);
    public static final Type<EnhancedPayloads> OHH_YE_YE = type(EnhancedWire.OHH_YE_YE_CHANNEL);
    public static final Type<EnhancedPayloads> TREASURE_SENSE = type(EnhancedWire.TREASURE_SENSE_CHANNEL);
    public static final Type<EnhancedPayloads> HOSTILE_DETECTION = type(EnhancedWire.HOSTILE_DETECTION_CHANNEL);
    public static final Type<EnhancedPayloads> BOATING_MASTER = type(EnhancedWire.BOATING_MASTER_CHANNEL);
    public static final Type<EnhancedPayloads> GHOST_SELF = type(EnhancedWire.GHOST_SELF_CHANNEL);

    private static final Type<EnhancedPayloads> BINDINGS = type("capabilities/v1");
    private static final Map<String, Type<EnhancedPayloads>> CAPABILITIES = List.of(
            LAVA_SWIM, CAPTAIN, CAPTAIN_OFFER, REVERSE_GRAVITY, MOTION_OFFER, MULTI_JUMP,
            CHEF_APPEARANCE, GLASSWARE_SHAPE, OHH_YE_YE, TREASURE_SENSE, HOSTILE_DETECTION, BOATING_MASTER
    ).stream().collect(Collectors.toUnmodifiableMap(t -> {
        String path = t.id().getPath();
        return path.substring("cap/".length(), path.length() - "/v1".length());
    }, Function.identity()));

    static CapabilityBindings newBindings() {
        CapabilityBindings bindings = new CapabilityBindings(CAPABILITIES.keySet());
        // Optional local profile for servers predating capability advertisements.
        var file = FabricLoader.getInstance().getConfigDir().resolve("kaleidoscope_channels.properties");
        if (Files.isRegularFile(file, LinkOption.NOFOLLOW_LINKS)) {
            try (var input = Files.newInputStream(file, LinkOption.NOFOLLOW_LINKS)) {
                if (!bindings.accept(input.readNBytes(CapabilityBindings.MAX_BYTES + 1))) {
                    throw new IOException("Invalid channel table");
                }
            } catch (IOException | SecurityException ex) {
                org.slf4j.LoggerFactory.getLogger("KaleidoscopeClientEnhanced").warn("Ignoring local channel table", ex);
            }
        }
        return bindings;
    }

    static Type<EnhancedPayloads> route(CapabilityBindings bindings, EnhancedPayloads packet) {
        if (packet.type == BINDINGS) {
            bindings.accept(packet.data);
            return null;
        }
        if (!packet.extension) return packet.type;
        String capability = bindings.lookup(packet.type.id().getPath());
        return capability == null ? null : CAPABILITIES.get(capability);
    }

    // Resolve on the play thread, not the decoder thread: a manifest and its first update can be in one read.
    public static FallbackProvider<RegistryFriendlyByteBuf> extensions(FallbackProvider<RegistryFriendlyByteBuf> vanilla) {
        return id -> {
            if (!EnhancedWire.NAMESPACE.equals(id.getNamespace())) return vanilla.create(id);
            Type<EnhancedPayloads> incoming = new Type<>(id);
            return CustomPacketPayload.<RegistryFriendlyByteBuf, EnhancedPayloads>codec(
                    (payload, buffer) -> buffer.writeBytes(payload.data),
                    buffer -> new EnhancedPayloads(incoming, readBounded(buffer, CapabilityBindings.MAX_BYTES), true));
        };
    }

    private static byte[] readBounded(FriendlyByteBuf buffer, int limit) {
        int size = buffer.readableBytes();
        if (size > limit) {
            buffer.skipBytes(size);
            return null;
        }
        byte[] bytes = new byte[size];
        buffer.readBytes(bytes);
        return bytes;
    }

    public static void registerAll(List<CustomPacketPayload.TypeAndCodec<? super RegistryFriendlyByteBuf, ?>> target) {
        addVariable(target, BINDINGS, CapabilityBindings.MAX_BYTES);
        addFixed(target, SHAPE_OFFER, 0, false);
        addVariable(target, SHAPE_SECTION, ShapeSections.MAX_BYTES);
        addTracked(target, TUNDRA_TRACKED);
        addTracked(target, GRASS_STEALTH);
        addTracked(target, NUMB_SELF);
        addTracked(target, TIPSY_TRACKED);
        addFixed(target, WET_FLOOR_PAINTING, 1, false);
        addFixed(target, PAINTING_SHAPES, 1, false);
        addFixed(target, OIL_OFFER, 0, false);
        addFixed(target, OIL_SELF, OilMotion.BYTES, true);
        addFixed(target, OIL_PRESS, OilPressMotion.WIRE_BYTES, false);

        addTracked(target, TROPICAL);
        addTracked(target, LAVA_SWIM);
        addTracked(target, DREAM);
        addTracked(target, CAPTAIN);
        addFixed(target, CAPTAIN_OFFER, EnhancedWire.TRACKED_BYTES, true);
        addTracked(target, REVERSE_GRAVITY);
        addFixed(target, MOTION_OFFER, 0, false);
        addFixed(target, MULTI_JUMP, Integer.BYTES, false);
        addTracked(target, CHEF_APPEARANCE);
        addFixed(target, GLASSWARE_SHAPE, 1, false);

        addFixed(target, CLIENT_ENHANCED, 0, false);
        addFixed(target, NO_HUD, 0, false);
        addVariable(target, EFFECT_SYNC);
        addVariable(target, BLOCK_HUD);
        addFixed(target, CATALOG_OFFER, 0, false);
        addVariable(target, CATALOG, ict.minesunshineone.kaleido.enhanced.wire.GuideWire.FRAME);
        addFixed(target, INSPECT_OFFER, 0, false);
        addVariable(target, INSPECT, 8192);
        addTracked(target, FLATULENCE_SELF);
        addTracked(target, TRASH_CAN_SEAT);
        addTracked(target, NUMB_TRACKED);
        addFixed(target, SHAKER_USE, EnhancedWire.SHAKER_USE_BYTES, true);
        addTracked(target, OHH_YE_YE);
        addVariable(target, TREASURE_SENSE);
        addTracked(target, HOSTILE_DETECTION);
        addFixed(target, BOATING_MASTER, Integer.BYTES, true);
        addTracked(target, GHOST_SELF);
    }

    private static Type<EnhancedPayloads> type(String path) {
        return new Type<>(ClientIds.of(EnhancedWire.NAMESPACE, path));
    }

    private static void addTracked(List<CustomPacketPayload.TypeAndCodec<? super RegistryFriendlyByteBuf, ?>> target,
                                   Type<EnhancedPayloads> type) {
        addFixed(target, type, EnhancedWire.TRACKED_BYTES, true);
    }

    private static void addFixed(List<CustomPacketPayload.TypeAndCodec<? super RegistryFriendlyByteBuf, ?>> target,
                                 Type<EnhancedPayloads> type, int bytes, boolean allowReset) {
        StreamCodec<FriendlyByteBuf, EnhancedPayloads> codec = CustomPacketPayload.codec(
                (payload, buffer) -> buffer.writeBytes(payload.data),
                buffer -> {
                    int length = buffer.readableBytes();
                    if (length != bytes && !(length == 0 && allowReset)) {
                        buffer.skipBytes(length);
                        return new EnhancedPayloads(type, null, false);
                    }
                    byte[] body = new byte[length];
                    buffer.readBytes(body);
                    return new EnhancedPayloads(type, body, false);
                }
        );
        target.add(new CustomPacketPayload.TypeAndCodec<>(type, codec));
    }

    private static void addVariable(List<CustomPacketPayload.TypeAndCodec<? super RegistryFriendlyByteBuf, ?>> target,
                                    Type<EnhancedPayloads> type) {
        addVariable(target, type, EnhancedWire.MAX_VARIABLE_PAYLOAD_BYTES);
    }

    private static void addVariable(List<CustomPacketPayload.TypeAndCodec<? super RegistryFriendlyByteBuf, ?>> target,
                                    Type<EnhancedPayloads> type, int limit) {
        StreamCodec<FriendlyByteBuf, EnhancedPayloads> codec = CustomPacketPayload.codec(
                (payload, buffer) -> buffer.writeBytes(payload.data),
                buffer -> new EnhancedPayloads(type, readBounded(buffer, limit), false)
        );
        target.add(new CustomPacketPayload.TypeAndCodec<>(type, codec));
    }
}
