package ict.minesunshineone.kaleido.enhanced.wire;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.function.Function;

/** Client-thread state for one connection. BossBar titles are replaced on name updates. */
public final class EffectStatusCache<T, E extends EffectStatusCache.Entry> {
    static final int MAX_SOURCES = 16;
    static final int MAX_ENTRIES = 72;
    static final int MAX_TITLES = 128;

    public abstract static class Entry {
        public final String idString;
        public int remainingTicks;

        protected Entry(String idString, int remainingTicks) {
            this.idString = idString;
            this.remainingTicks = remainingTicks;
        }
    }

    private record Bar<T, E>(T title, List<E> effects) { }

    private final LinkedHashMap<String, List<E>> sources = new LinkedHashMap<>();
    private final ArrayList<Bar<T, E>> bars = new ArrayList<>();
    private List<E> snapshot = List.of();

    /** Replace a complete source. A full table still accepts updates and clears for existing keys. */
    public void replace(EnhancedWire.EffectSyncPacket packet, Function<EnhancedWire.EffectEntry, E> decode) {
        String key = packet.sourceKey();
        if (sources.size() >= MAX_SOURCES && !sources.containsKey(key)) {
            return;
        }
        ArrayList<E> entries = new ArrayList<>(Math.min(MAX_ENTRIES, packet.entries().size()));
        for (EnhancedWire.EffectEntry raw : packet.entries()) {
            if (raw.remainingTicks() <= 0) continue;
            E effect = decode.apply(raw);
            if (effect != null) entries.add(effect);
            if (entries.size() == MAX_ENTRIES) break;
        }
        if (entries.isEmpty()) {
            if (sources.remove(key) == null) return;
        } else {
            sources.put(key, entries);
        }
        snapshot = null;
    }

    public void tick() {
        if (sources.isEmpty()) return;
        // Tick hidden duplicates as well. Legacy durations are server labels, not local timers.
        var iterator = sources.values().iterator();
        while (iterator.hasNext()) {
            List<E> entries = iterator.next();
            for (int i = entries.size() - 1; i >= 0; i--) {
                if (--entries.get(i).remainingTicks <= 0) {
                    entries.remove(i);
                    snapshot = null;
                }
            }
            if (entries.isEmpty()) iterator.remove();
        }
    }

    /** Cache only the ordered, currently present marked titles, including failed parses. */
    public <B> List<E> active(Collection<B> events, Function<B, T> markedTitle, Function<T, List<E>> decode) {
        int count = 0;
        if (events != null && !events.isEmpty()) {
            for (B event : events) {
                T title = markedTitle.apply(event);
                if (title == null) continue;
                if (count == bars.size()) {
                    bars.add(new Bar<>(title, decode.apply(title)));
                    snapshot = null;
                } else if (bars.get(count).title() != title) {
                    bars.set(count, new Bar<>(title, decode.apply(title)));
                    snapshot = null;
                }
                if (++count == MAX_TITLES) break;
            }
        }
        while (bars.size() > count) {
            bars.removeLast();
            snapshot = null;
        }
        if (snapshot == null) snapshot = merge();
        return snapshot;
    }

    /** Only suppress a legacy title if every row it describes made it into the merged HUD. */
    public boolean represented(int index, T title) {
        if (index >= bars.size() || snapshot == null) return false;
        var bar = bars.get(index);
        if (bar.title() != title || bar.effects().isEmpty()) return false;
        if (snapshot.size() < MAX_ENTRIES) return true;
        for (E effect : bar.effects()) {
            if (snapshot.stream().noneMatch(row -> row.idString.equals(effect.idString))) return false;
        }
        return true;
    }

    private List<E> merge() {
        if (sources.isEmpty() && bars.isEmpty()) return List.of();
        LinkedHashMap<String, E> merged = new LinkedHashMap<>();
        for (List<E> entries : sources.values()) {
            for (E effect : entries) {
                if (merged.size() == MAX_ENTRIES) return List.copyOf(merged.values());
                merged.put(effect.idString, effect);
            }
        }
        for (Bar<T, E> bar : bars) {
            for (E effect : bar.effects()) {
                if (merged.size() == MAX_ENTRIES) return List.copyOf(merged.values());
                merged.putIfAbsent(effect.idString, effect);
            }
        }
        return List.copyOf(merged.values());
    }

    public boolean isEmpty() {
        return sources.isEmpty() && bars.isEmpty();
    }

    public void clear() {
        sources.clear();
        bars.clear();
        snapshot = List.of();
    }
}
