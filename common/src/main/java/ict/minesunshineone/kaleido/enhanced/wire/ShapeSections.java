package ict.minesunshineone.kaleido.enhanced.wire;

import java.nio.BufferUnderflowException;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.BitSet;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;
import java.util.regex.Pattern;

/** One play listener, one writer. Readers see a whole section and its matching dictionary. */
public final class ShapeSections<T> {
    public static final String OFFER = "shape/offer/v1";
    public static final String APPEND = "shape/append/v1";
    public static final int PAGE = 5;
    private static final int MAX_LOCAL = 4096;
    public static final String SECTION = "shape/section/v1";
    private static final int MAX_IDS = 512, MAX_NAME = 64, MAX_BOXES = 16, CELLS = 4096, MAX_SECTIONS = 128;
    public static final int MAX_BYTES = 3 + MAX_IDS * (2 + 1 + MAX_NAME + 2 * (1 + MAX_BOXES * 12));
    private static final long LEASE = 4_000_000_000L;
    private static final Pattern CARRIER = Pattern.compile("minecraft:[a-z0-9_./-]+");

    private static final Section[] EMPTY_TABLE = new Section[0];

    public record Box(int x0, int y0, int z0, int x1, int y1, int z1) { }
    public record Definition(String carrier, List<Box> outline, List<Box> collision) { }
    private record Key(int x, int y, int z) { }
    private record Section(int sx, int sy, int sz, short[] ids, int size, long updated) {
        boolean live(long now) {
            long age = now - updated;
            return age >= 0 && age < LEASE;
        }
    }
    private record Scope<T>(Object level, List<T> dictionary, Map<Key, Section> sections, Section[] table) {
        Scope(Object level, List<T> dictionary) {
            this(level, dictionary, new ConcurrentHashMap<>(), EMPTY_TABLE);
        }

        Scope<T> publish() {
            return new Scope<>(level, dictionary, sections, buildTable(sections));
        }
    }

    private static int hash(int sx, int sy, int sz) {
        int h = sx * 0x9E3779B9 ^ sy * 0x85EBCA6B ^ sz * 0xC2B2AE35;
        return h ^ (h >>> 16);
    }

    private static Section[] buildTable(Map<Key, Section> sections) {
        int count = sections.size();
        if (count == 0) return EMPTY_TABLE;
        int cap = Integer.highestOneBit(Math.max(16, count * 2) - 1) << 1;
        int mask = cap - 1;
        Section[] table = new Section[cap];
        for (Section section : sections.values()) {
            int idx = hash(section.sx, section.sy, section.sz) & mask;
            while (table[idx] != null) {
                idx = (idx + 1) & mask;
            }
            table[idx] = section;
        }
        return table;
    }

    private final Function<Definition, T> compile;
    private volatile Scope<T> scope = new Scope<>(null, List.of());
    private boolean negotiated;

    public ShapeSections(Function<Definition, T> compile) {
        this.compile = compile;
    }

    public boolean offer(boolean enhanced, byte[] data) {
        if (!enhanced || negotiated || data == null || data.length != 0) return false;
        negotiated = true;
        return true;
    }

    public void reset(boolean disconnect) {
        scope = new Scope<>(null, disconnect ? List.of() : scope.dictionary);
        if (disconnect) negotiated = false;
    }

    public int sectionCount() {
        return scope.sections.size();
    }

    public void expire(long now) {
        Scope<T> current = scope;
        if (current.sections.values().removeIf(section -> !section.live(now))) {
            scope = current.publish();
        }
    }

    public T lookup(Object level, int x, int y, int z, long now) {
        Scope<T> current = scope;
        if (level == null || current.level != level) return null;
        Section[] table = current.table;
        if (table.length == 0) return null;
        int sx = x >> 4, sy = y >> 4, sz = z >> 4;
        int mask = table.length - 1;
        int idx = hash(sx, sy, sz) & mask;
        Section section;
        while (true) {
            Section candidate = table[idx];
            if (candidate == null) return null;
            if (candidate.sx == sx && candidate.sy == sy && candidate.sz == sz) {
                section = candidate;
                break;
            }
            idx = (idx + 1) & mask;
        }
        if (!section.live(now)) return null;
        int local = ((y & 15) << 8) | ((z & 15) << 4) | (x & 15);
        return current.dictionary.get(section.ids[local]); // Slot zero is always null.
    }

    public List<T> dictionarySnapshot() {
        return scope.dictionary;
    }

    /** Reject malformed frames atomically: never install a prefix or extend a lease on failure. */
    public boolean receive(Object level, byte[] data, long now) {
        if (!negotiated || level == null || data == null || data.length > MAX_BYTES) return false;
        Scope<T> current = scope;
        if (current.level != null && current.level != level) return false;
        if (data.length == 0) {
            scope = new Scope<>(level, List.of());
            return true;
        }
        ByteBuffer buf = ByteBuffer.wrap(data);
        int op = buf.get() & 255;
        try {
            if (op == 1 || op == PAGE) return dictionary(level, current, buf, op == PAGE);
            if (op < 2 || op > 4 || current.dictionary.isEmpty()) return false;
            if (current.level == null) current = new Scope<>(level, current.dictionary);
            if (!update(current, op, buf, now)) return false;
            scope = current.publish();
            return true;
        } catch (BufferUnderflowException ex) {
            return false;
        }
    }

    private boolean dictionary(Object level, Scope<T> current, ByteBuffer buf, boolean page) {
        int first = page ? buf.getChar() : 0;
        int count = buf.getChar();
        if (count > MAX_IDS || page && (count == 0 || first == 0 || first + count > MAX_LOCAL + 1)) return false;
        boolean append = first > 1;
        if (append && first != current.dictionary.size()) return false;
        List<T> next = new ArrayList<>(page ? first + count : MAX_IDS + 1);
        if (append) next.addAll(current.dictionary);
        else next.addAll(Collections.nCopies(page ? 1 : MAX_IDS + 1, null));
        for (int i = 0; i < count; i++) {
            int id = page ? first + i : buf.getChar(), length = buf.get() & 255;
            if (length == 0 || length > MAX_NAME || !page && (id == 0 || id > MAX_IDS || next.get(id) != null)) return false;
            byte[] name = new byte[length];
            buf.get(name);
            String carrier = new String(name, StandardCharsets.US_ASCII);
            if (!CARRIER.matcher(carrier).matches()) return false;
            List<Box> outline = boxes(buf, buf.get() & 255);
            if (outline == null) return false;
            int collisionCount = buf.get() & 255;
            List<Box> collision = page && collisionCount == 255 ? outline : boxes(buf, collisionCount);
            if (collision == null) return false;
            T entry = compile.apply(new Definition(carrier, outline, collision));
            if (page) next.add(entry); else next.set(id, entry);
        }
        if (buf.hasRemaining()) return false;
        scope = append ? new Scope<>(level, next, current.sections, current.table) : new Scope<>(level, next);
        return true;
    }

    private static List<Box> boxes(ByteBuffer buf, int count) {
        if (count > MAX_BOXES) return null;
        List<Box> result = new ArrayList<>(count);
        for (int i = 0; i < count; i++) {
            // Only the box coordinates are signed. Preserve overhangs, in units of 1/256 block.
            int x0 = buf.getShort(), y0 = buf.getShort(), z0 = buf.getShort();
            int x1 = buf.getShort(), y1 = buf.getShort(), z1 = buf.getShort();
            if (x0 < -256 || y0 < -256 || z0 < -256 || x1 > 512 || y1 > 512 || z1 > 512
                    || x0 >= x1 || y0 >= y1 || z0 >= z1) return null;
            result.add(new Box(x0, y0, z0, x1, y1, z1));
        }
        return List.copyOf(result);
    }

    private static <T> boolean update(Scope<T> current, int op, ByteBuffer buf, long now) {
        Key key = new Key(buf.getInt(), buf.getInt(), buf.getInt());
        Map<Key, Section> sections = current.sections;
        Section previous = sections.get(key);
        if (previous != null && !previous.live(now)) previous = null;
        if (op == 4) {
            if (buf.hasRemaining() || previous == null) return false;
            sections.put(key, new Section(key.x, key.y, key.z, previous.ids, previous.size, now));
            return true;
        }
        int count = buf.getChar();
        if (count > CELLS || buf.remaining() != count * 4) return false;
        if (count == 0) {
            if (op == 2) sections.remove(key);
            return true;
        }
        // Never apply a delta to stale cells, even when the periodic sweep has not run yet.
        boolean patch = op == 3 && previous != null;
        short[] ids = patch ? previous.ids.clone() : new short[CELLS];
        int size = patch ? previous.size : 0;
        BitSet seen = new BitSet(CELLS);
        for (int i = 0; i < count; i++) {
            int local = buf.getChar(), id = buf.getChar();
            if (local >= CELLS || seen.get(local) || id >= current.dictionary.size() || (id != 0 && current.dictionary.get(id) == null)) {
                return false;
            }
            seen.set(local);
            if (ids[local] != 0) size--;
            if (id != 0) size++;
            ids[local] = (short) id;
        }
        if (size == 0) {
            sections.remove(key);
        } else {
            if (previous == null && sections.size() >= MAX_SECTIONS) {
                sections.values().removeIf(section -> !section.live(now));
                if (sections.size() >= MAX_SECTIONS) return false;
            }
            sections.put(key, new Section(key.x, key.y, key.z, ids, size, now));
        }
        return true;
    }
}
