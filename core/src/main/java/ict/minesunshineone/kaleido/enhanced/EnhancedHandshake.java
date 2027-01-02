package ict.minesunshineone.kaleido.enhanced;

import ict.minesunshineone.kaleido.enhanced.wire.EnhancedWire;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.protocol.common.ServerboundCustomPayloadPacket;
import net.minecraft.network.protocol.common.custom.DiscardedPayload;

import java.lang.ref.WeakReference;

/** Empty ACKs use the vanilla discarded-payload codec (MC 1.21–26.3). */
public final class EnhancedHandshake {
    private static WeakReference<ClientPacketListener> acknowledged = new WeakReference<>(null);
    private static WeakReference<ClientPacketListener> pendingOptions = new WeakReference<>(null);
    private static boolean supportsOptions;
    private static boolean blockHud;

    private EnhancedHandshake() { }

    public static void receiveOptions(ClientPacketListener listener, byte[] data) {
        if (data != null && data.length == 0 && Minecraft.getInstance().getConnection() == listener) {
            pendingOptions = new WeakReference<>(listener);
        }
    }

    public static void receiveOffer(ClientPacketListener listener, byte[] data) {
        if (data == null || data.length != 0 || Minecraft.getInstance().getConnection() != listener) {
            return;
        }
        ClientGuide.clear(null);
        InspectionState.clear(null);
        BlockHudState.clear(null);
        supportsOptions = pendingOptions.get() == listener;
        pendingOptions.clear();
        acknowledged = new WeakReference<>(listener);
        acknowledge(listener, EnhancedConfig.get().blockHudEnabled);
    }

    private static void acknowledge(ClientPacketListener listener, boolean enabled) {
        blockHud = enabled;
        String channel = EnhancedWire.ackChannel(supportsOptions, enabled);
        var id = ClientIds.of(EnhancedWire.NAMESPACE, channel);
        listener.send(new ServerboundCustomPayloadPacket(new DiscardedPayload(id)));
    }

    public static void tick() {
        ClientPacketListener listener = acknowledged.get();
        if (listener == null) {
            return;
        }
        if (Minecraft.getInstance().getConnection() != listener) {
            clear(listener);
            return;
        }
        ClientGuide.tick(listener);
        boolean enabled = EnhancedConfig.get().blockHudEnabled;
        if (blockHud != enabled) {
            InspectionState.clear(listener);
            BlockHudState.clear(listener);
            if (supportsOptions) {
                acknowledge(listener, enabled);
            } else {
                blockHud = enabled;
            }
        }
        if (supportsOptions) {
            BlockHudState.expire(listener);
        }
    }

    public static boolean isConnected(ClientPacketListener listener) {
        return listener != null && acknowledged.get() == listener;
    }

    public static void clear(ClientPacketListener listener) {
        if (pendingOptions.get() == listener) {
            pendingOptions.clear();
        }
        if (acknowledged.get() == listener) {
            BlockHudState.clear(listener);
            ClientGuide.clear(listener);
            acknowledged.clear();
            InspectionState.clear(listener);
            supportsOptions = false;
        }
    }
}
