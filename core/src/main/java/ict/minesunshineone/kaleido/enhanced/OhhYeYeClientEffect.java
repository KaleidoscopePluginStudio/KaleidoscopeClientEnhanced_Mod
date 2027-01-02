package ict.minesunshineone.kaleido.enhanced;

import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.ints.IntOpenHashSet;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;

import java.lang.ref.WeakReference;

/** Area animation membership refreshes at 10 Hz; motion and positional audio remain continuous. */
public final class OhhYeYeClientEffect {
    private static final double SPREAD_RANGE = 16.0;
    private static final double HEAR_RANGE_SQR = 4096.0; // 64^2

    private static final IntOpenHashSet BUFFED_IDS = new IntOpenHashSet();
    private static final IntOpenHashSet LAST_SOURCES = new IntOpenHashSet();
    private static int ticksUntilScan;
    private static final IntOpenHashSet AFFECTED_IDS = new IntOpenHashSet();
    private static final IntOpenHashSet AUDIBLE_SCRATCH = new IntOpenHashSet();
    private static final Int2ObjectOpenHashMap<OhhYeYeSoundInstance> PLAYING = new Int2ObjectOpenHashMap<>();
    private static WeakReference<ClientLevel> lastLevel = new WeakReference<>(null);

    private OhhYeYeClientEffect() { }

    public static void tick() {
        if (!UnifiedTrackedEffect.OHH_YE_YE.hasAny() && AFFECTED_IDS.isEmpty() && PLAYING.isEmpty()) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        Entity player = mc.player;
        if (level == null || player == null || mc.getConnection() == null) {
            if (lastLevel.get() != null || !PLAYING.isEmpty() || !AFFECTED_IDS.isEmpty()) clear();
            return;
        }
        if (level != lastLevel.get()) {
            clear();
            lastLevel = new WeakReference<>(level);
        }

        BUFFED_IDS.clear();
        UnifiedTrackedEffect.OHH_YE_YE.collectActiveIds(level, player, BUFFED_IDS);

        if (BUFFED_IDS.isEmpty()) {
            AFFECTED_IDS.clear();
            LAST_SOURCES.clear();
            ticksUntilScan = 0;
            if (!PLAYING.isEmpty()) {
                stopAll(mc);
            }
            return;
        }

        if (ticksUntilScan-- <= 0 || !LAST_SOURCES.equals(BUFFED_IDS)) {
            ticksUntilScan = 1;
            LAST_SOURCES.clear();
            LAST_SOURCES.addAll(BUFFED_IDS);
            AFFECTED_IDS.clear();
            collectNearby(level);
        }

        if (!EnhancedConfig.get().ohhYeYeMusicEnabled || !OhhYeYeSoundInstance.available(mc)) {
            if (!PLAYING.isEmpty()) {
                stopAll(mc);
            }
            return;
        }

        AUDIBLE_SCRATCH.clear();
        var soundIter = BUFFED_IDS.intIterator();
        while (soundIter.hasNext()) {
            int id = soundIter.nextInt();
            Entity entity = level.getEntity(id);
            if (entity instanceof LivingEntity living && living.isAlive() && living.distanceToSqr(player) <= HEAR_RANGE_SQR) {
                AUDIBLE_SCRATCH.add(id);
                OhhYeYeSoundInstance current = PLAYING.get(id);
                if (current == null || current.entity() != living || current.isStopped()
                        || !mc.getSoundManager().isActive(current)) {
                    if (current != null) {
                        current.stopNow();
                        mc.getSoundManager().stop(current);
                    }
                    OhhYeYeSoundInstance next = new OhhYeYeSoundInstance(living);
                    mc.getSoundManager().play(next);
                    PLAYING.put(id, next);
                }
            }
        }

        var playingIt = PLAYING.int2ObjectEntrySet().fastIterator();
        while (playingIt.hasNext()) {
            var entry = playingIt.next();
            if (!AUDIBLE_SCRATCH.contains(entry.getIntKey())) {
                entry.getValue().stopNow();
                mc.getSoundManager().stop(entry.getValue());
                playingIt.remove();
            }
        }
    }

    private static void collectNearby(ClientLevel level) {
        var iter = BUFFED_IDS.intIterator();
        while (iter.hasNext()) {
            int sourceId = iter.nextInt();
            AFFECTED_IDS.add(sourceId);
            Entity source = level.getEntity(sourceId);
            if (source != null) {
                for (Entity nearby : level.getEntities(source, source.getBoundingBox().inflate(SPREAD_RANGE),
                        e -> e instanceof LivingEntity)) {
                    AFFECTED_IDS.add(nearby.getId());
                }
            }
        }
    }

    public static boolean hasAnyActive() {
        return !AFFECTED_IDS.isEmpty();
    }

    public static boolean isAffected(Entity entity) {
        return entity != null && !AFFECTED_IDS.isEmpty() && entity.level() == lastLevel.get() && AFFECTED_IDS.contains(entity.getId());
    }

    public static void clear() {
        OhhYeYeSoundInstance.invalidate();
        stopAll(Minecraft.getInstance());
        BUFFED_IDS.clear();
        AFFECTED_IDS.clear();
        AUDIBLE_SCRATCH.clear();
        ticksUntilScan = 0;
        LAST_SOURCES.clear();
        lastLevel.clear();
    }

    private static void stopAll(Minecraft mc) {
        if (PLAYING.isEmpty()) {
            return;
        }
        for (OhhYeYeSoundInstance sound : PLAYING.values()) {
            sound.stopNow();
            if (mc != null && mc.getSoundManager() != null) {
                mc.getSoundManager().stop(sound);
            }
        }
        PLAYING.clear();
    }
}
