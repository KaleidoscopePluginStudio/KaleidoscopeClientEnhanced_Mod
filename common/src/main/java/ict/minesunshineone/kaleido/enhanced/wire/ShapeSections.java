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
    public static final String SECTION = "shape/section/v1";
    private static final int MAX_IDS = 512, MAX_NAME = 64, MAX_BOXES = 16, CELLS = 4096, MAX_SECTIONS = 128;
    public static final int MAX_BYTES = 3 + MAX_IDS * (2 + 1 + MAX_NAME + 2 * (1 + MAX_BOXES * 12));
    private static final long LEASE = 4_000_000_000L;
    private static final Pattern CARRIER = Pattern.compile("minecraft:[a-z0-9_./-]+");

    public record Box(int x0, int y0, int z0, int x1, int y1, int z1) { }
    public record Definition(String carrier, List<Box> outline, List<Box> collision) { }
    private record Key(int x, int y, int z) { }
    private record Section(short[] ids, int size, long updated) {
        boolean live(long now) {
            long age = now - updated;
            return age >= 0 && age < LEASE;
        }
    }
    private record Scope<T>(Object level, List<T> dictionary, Map<Key, Section> sections) {
        Scope(Object level, List<T> dictionary) {
            this(level, dictionary, new ConcurrentHashMap<>());
        }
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
        scope.sections.values().removeIf(section -> !section.live(now));
    }

    public T lookup(Object level, int x, int y, int z, long now) {
        Scope<T> current = scope;
        if (level == null || current.level != level || current.sections.isEmpty()) return null;
        Section section = current.sections.get(new Key(x >> 4, y >> 4, z >> 4));
        if (section == null || !section.live(now)) return null;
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
            if (op == 1) return replaceDictionary(level, buf);
            if (op < 2 || op > 4 || current.dictionary.isEmpty()) return false;
            if (current.level == null) current = new Scope<>(level, current.dictionary);
            if (!update(current, op, buf, now)) return false;
            scope = current;
            return true;
        } catch (BufferUnderflowException ex) {
            return false;
        }
    }

    private boolean replaceDictionary(Object level, ByteBuffer buf) {
        int count = buf.getChar();
        if (count > MAX_IDS) return false;
        List<T> next = new ArrayList<>(Collections.nCopies(MAX_IDS + 1, null));
        for (int i = 0; i < count; i++) {
            int id = buf.getChar(), length = buf.get() & 255;
            if (id == 0 || id > MAX_IDS || next.get(id) != null || length == 0 || length > MAX_NAME) return false;
            byte[] name = new byte[length];
            buf.get(name);
            String carrier = new String(name, StandardCharsets.US_ASCII);
            if (!CARRIER.matcher(carrier).matches()) return false;
            List<Box> outline = boxes(buf);
            if (outline == null) return false;
            List<Box> collision = boxes(buf);
            if (collision == null) return false;
            next.set(id, compile.apply(new Definition(carrier, outline, collision)));
        }
        if (buf.hasRemaining()) return false;
        scope = new Scope<>(level, next);
        return true;
    }

    private static List<Box> boxes(ByteBuffer buf) {
        int count = buf.get() & 255;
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
            sections.put(key, new Section(previous.ids, previous.size, now));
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
            if (local >= CELLS || seen.get(local) || id > MAX_IDS || (id != 0 && current.dictionary.get(id) == null)) {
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
            sections.put(key, new Section(ids, size, now));
        }
        return true;
    }
}
