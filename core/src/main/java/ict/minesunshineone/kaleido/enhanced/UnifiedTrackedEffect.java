package ict.minesunshineone.kaleido.enhanced;

import ict.minesunshineone.kaleido.enhanced.wire.EnhancedWire;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.ints.IntList;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;

import java.lang.ref.WeakReference;
import java.util.UUID;

/** Unified tracked-entity state shared across all public, private, and enhanced 21-byte channels. */
public enum UnifiedTrackedEffect {
    GRASS_STEALTH,
    TIPSY,
    NUMB_TRACKED,
    FLATULENCE_SELF,
    TRASH_CAN_SEAT,
    TROPICAL,
    LAVA_SWIM,
    DREAM,
    CAPTAIN,
    REVERSE_GRAVITY,
    CHEF_APPEARANCE,
    OHH_YE_YE,
    HOSTILE_DETECTION,
    GHOST_SELF;

    private static final UnifiedTrackedEffect[] CHANNELS = values();
    private static WeakReference<ClientPacketListener> owner = new WeakReference<>(null);
    private static WeakReference<ClientLevel> trackedWorld = new WeakReference<>(null);

    private final Int2ObjectOpenHashMap<UUID> remote = new Int2ObjectOpenHashMap<>();
    private UUID ownCarrier;
    private WeakReference<Entity> ownActor = new WeakReference<>(null);

    public static void levelChanged(ClientPacketListener listener) {
        if (owner.get() == listener) {
            ClientLevel level = listener.getLevel();
            bind(level == null ? null : listener, level);
        }
    }

    private static void bind(ClientPacketListener listener, ClientLevel level) {
        boolean newSession = owner.get() != listener;
        if (!newSession && trackedWorld.get() == level) {
            return;
        }
        for (UnifiedTrackedEffect effect : CHANNELS) {
            effect.remote.clear();
            if (newSession) {
                effect.clearLocal();
            }
        }
        owner = new WeakReference<>(listener);
        trackedWorld = new WeakReference<>(level);
    }

    private void clearLocal() {
        this.ownCarrier = null;
        this.ownActor.clear();
    }

    public void receive(ClientPacketListener listener, byte[] data) {
        Minecraft mc = Minecraft.getInstance();
        if (data == null || mc.getConnection() != listener || mc.level == null || listener.getLevel() != mc.level) {
            return;
        }
        if (data.length == 0) {
            this.remote.clear();
            clearLocal();
            return;
        }
        EnhancedWire.Tracked update = EnhancedWire.Tracked.read(data);
        if (update == null) {
            return;
        }
        bind(listener, mc.level);
        Entity own = mc.player;
        if (own != null && own.getId() == update.entityId() && own.getUUID().equals(update.identity())) {
            if (update.enabled()) {
                this.ownCarrier = update.identity();
                this.ownActor = new WeakReference<>(own);
            } else {
                clearLocal();
            }
        } else if (mc.level.getEntity(update.entityId()) instanceof LivingEntity actor && actor.getUUID().equals(update.identity())) {
            if (update.enabled()) {
                this.remote.put(update.entityId(), update.identity());
            } else {
                this.remote.remove(update.entityId(), update.identity());
            }
        }
    }

    public static void forget(ClientPacketListener listener, IntList ids) {
        if (owner.get() != listener || trackedWorld.get() != listener.getLevel()) {
            return;
        }
        for (UnifiedTrackedEffect effect : CHANNELS) {
            if (effect.remote.isEmpty()) {
                continue;
            }
            for (int i = 0; i < ids.size(); i++) {
                effect.remote.remove(ids.getInt(i));
            }
        }
    }

    public boolean hasAny() {
        return this.ownCarrier != null || !this.remote.isEmpty();
    }

    public boolean active(Entity actor) {
        return active(actor, false);
    }

    public boolean active(Entity actor, boolean requireExactLocalActor) {
        if (!(actor instanceof LivingEntity) || !actor.level().isClientSide()
                || (this.ownCarrier == null && this.remote.isEmpty())) {
            return false;
        }
        Minecraft mc = Minecraft.getInstance();
        ClientPacketListener listener = mc.getConnection();
        if (actor.level() != mc.level || listener == null || listener != owner.get()) {
            return false;
        }
        boolean exact = requireExactLocalActor || this == DREAM || this == TRASH_CAN_SEAT
                || this == FLATULENCE_SELF || this == REVERSE_GRAVITY || this == OHH_YE_YE;
        return actor == mc.player
                ? (!exact || this.ownActor.get() == actor) && actor.getUUID().equals(this.ownCarrier)
                : !this.remote.isEmpty() && trackedWorld.get() == mc.level && actor.getUUID().equals(this.remote.get(actor.getId()));
    }

    public boolean activeLocal() {
        Minecraft mc = Minecraft.getInstance();
        return mc.player != null && active(mc.player, false);
    }

    /** Returns live entity IDs currently active in this channel (including local player if active). */
    public void collectActiveIds(ClientLevel level, Entity localPlayer, it.unimi.dsi.fastutil.ints.IntSet target) {
        Minecraft mc = Minecraft.getInstance();
        ClientPacketListener listener = mc.getConnection();
        if (level == null || listener == null || listener != owner.get()) {
            return;
        }
        if (localPlayer == mc.player && localPlayer != null && localPlayer.level() == level && active(localPlayer)) {
            target.add(localPlayer.getId());
        }
        if (trackedWorld.get() == level && !this.remote.isEmpty()) {
            var it = this.remote.int2ObjectEntrySet().fastIterator();
            while (it.hasNext()) {
                var entry = it.next();
                Entity entity = level.getEntity(entry.getIntKey());
                if (entity != mc.player && entity instanceof LivingEntity && entity.getUUID().equals(entry.getValue())) {
                    target.add(entry.getIntKey());
                }
            }
        }
    }
}
