package ict.minesunshineone.kaleido.enhanced.wire;

import java.io.ByteArrayInputStream;
import java.io.DataInputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.zip.DataFormatException;
import java.util.zip.Inflater;

/** Bounded, transactional catalog/v1 receiver. Unchanged sections retain their object identity across commits. */
public final class GuideWire {
    private GuideWire() { }
    public static final int FRAME = 24_000;
    public static final int INPUT = 0, TOOL = 1, LIQUID = 2, CONTAINER = 3, OUTPUT = 4, BYPRODUCT = 5;
    public record Icon(String id, EnhancedWire.BlockHudItem view, byte[] stack) { }
    public record Slot(int role, int position, List<String> choices, int count, float chance, String label) {
        public boolean output() { return role == OUTPUT || role == BYPRODUCT; }
    }
    public record Recipe(String id, boolean ordered, List<Slot> slots, List<String> notes) { }
    public record Group(String id, String name, String icon, List<Recipe> recipes) { }
    public record Section(String namespace, String title, List<Icon> icons, List<Group> groups) { }
    public record Blob(int raw, byte[] bytes) { }

    public static final class Receiver {
        private Map<String, Blob> committed = Map.of();
        private Map<String, Blob> staging;
        private final Set<String> changed = new HashSet<>();
        private String key;
        private Blob partial;
        private int offset;
        private int total;

        public void reset() {
            committed = Map.of();
            abort();
        }

        private void abort() {
            staging = null;
            partial = null;
            key = null;
            changed.clear();
            offset = total = 0;
        }

        public Map<String, Blob> receive(byte[] data) throws IOException {
            try {
                if (data == null || data.length == 0 || data.length > FRAME) throw new IOException("Bad guide frame");
                var in = new DataInputStream(new ByteArrayInputStream(data));
                int operation = in.readUnsignedByte();
                if (operation == 0 && in.available() == 0) {
                    abort();
                    staging = new HashMap<>(committed);
                    return null;
                }
                if (staging == null) throw new IOException("Missing guide begin");
                if (operation == 2 && partial == null && in.available() == 0) {
                    long raw = 0, packed = 0;
                    for (Blob blob : staging.values()) { raw += blob.raw; packed += blob.bytes.length; }
                    if (raw > 48L << 20 || packed > 24L << 20) throw new IOException("Guide too large");
                    committed = Map.copyOf(staging);
                    abort();
                    return committed;
                }
                String name = in.readUTF();
                if (name.isEmpty() || name.length() > 256) throw new IOException("Bad guide key");
                if (operation == 3 && partial == null && in.available() == 0 && changed.add(name) && staging.remove(name) != null) return null;
                if (operation != 1) throw new IOException("Unexpected guide operation");
                int raw = in.readInt(), packed = in.readInt(), position = in.readInt();
                if (partial == null) {
                    if (!changed.add(name) || changed.size() > 1024 || raw < 1 || raw > 8 << 20 || packed < 1
                            || packed > 4 << 20 || (total += packed) > 24 << 20 || position != 0) throw new IOException("Bad guide size");
                    partial = new Blob(raw, new byte[packed]);
                    key = name;
                    offset = 0;
                }
                int n = in.available();
                if (!name.equals(key) || partial.raw != raw || packed != partial.bytes.length || offset != position
                        || n == 0 || n > packed - offset) throw new IOException("Corrupt guide chunk");
                in.readFully(partial.bytes, offset, n);
                offset += n;
                if (offset == packed) {
                    staging.put(key, partial);
                    if (staging.size() > 512) throw new IOException("Too many guide sections");
                    partial = null;
                }
                return null;
            } catch (IOException failure) {
                abort();
                throw failure;
            }
        }
    }

    /** Called by a worker, never the network or render thread. */
    public static Section decode(String key, Blob blob) throws IOException {
        if (blob.raw < 1 || blob.raw > 8 << 20 || blob.bytes.length > 4 << 20) throw new IOException("Invalid guide size");
        byte[] raw = new byte[blob.raw];
        Inflater inflater = new Inflater();
        try {
            inflater.setInput(blob.bytes);
            if (inflater.inflate(raw) != raw.length || !inflater.finished() || inflater.getRemaining() != 0) {
                throw new IOException("Invalid guide compression");
            }
        } catch (DataFormatException e) {
            throw new IOException("Corrupt guide", e);
        } finally {
            inflater.end();
        }
        var in = new DataInputStream(new ByteArrayInputStream(raw));
        if (in.readUnsignedByte() != 1) throw new IOException("Unknown guide version");
        String namespace = in.readUTF(), title = in.readUTF();
        if (!namespace.matches("[a-z0-9._-]+") || !(key.equals("items/" + namespace) || key.equals("recipes/" + namespace))) {
            throw new IOException("Invalid guide namespace");
        }
        List<Icon> icons = new ArrayList<>();
        for (int i = size(in, 20_000); i > 0; i--) {
            String id = in.readUTF(), base = in.readUTF(), model = in.readUTF();
            if (!id.startsWith(namespace + ":") || base.isEmpty()) throw new IOException("Invalid guide item");
            var view = new EnhancedWire.BlockHudItem(base, model, in.readInt(), in.readInt(), in.readBoolean() ? 1 : 0, 1, in.readUTF());
            byte[] stack = new byte[size(in, 65535)];
            in.readFully(stack);
            icons.add(new Icon(id, view, stack));
        }
        List<Group> groups = new ArrayList<>();
        int recipeCount = 0, choiceCount = 0;
        for (int i = size(in, 256); i > 0; i--) {
            String group = in.readUTF(), name = in.readUTF(), icon = in.readUTF();
            List<Recipe> recipes = new ArrayList<>();
            for (int j = size(in, 20_000); j > 0; j--) {
                if (++recipeCount > 20_000) throw new IOException("Too many recipes");
                String id = in.readUTF();
                boolean ordered = in.readBoolean();
                List<Slot> slots = new ArrayList<>();
                for (int k = size(in, 64); k > 0; k--) {
                    int role = in.readUnsignedByte(), pos = in.readUnsignedByte(), count = in.readInt();
                    float chance = in.readFloat();
                    String label = in.readUTF();
                    List<String> choices = strings(in, 4096);
                    if (role > BYPRODUCT || pos >= 64 || count < 0 || !Float.isFinite(chance) || chance < 0 || chance > 1
                            || choices.isEmpty() || (choiceCount += choices.size()) > 400_000) throw new IOException("Invalid recipe slot");
                    slots.add(new Slot(role, pos, choices, count, chance, label));
                }
                recipes.add(new Recipe(id, ordered, List.copyOf(slots), strings(in, 128)));
            }
            groups.add(new Group(group, name, icon, List.copyOf(recipes)));
        }
        if (in.available() != 0 || (key.startsWith("items/") ? !groups.isEmpty() : !icons.isEmpty())) throw new IOException("Invalid guide section");
        return new Section(namespace, title, List.copyOf(icons), List.copyOf(groups));
    }

    private static int size(DataInputStream in, int limit) throws IOException {
        int n = in.readUnsignedShort();
        if (n > limit || n > in.available()) throw new IOException("Invalid guide collection length");
        return n;
    }

    private static List<String> strings(DataInputStream in, int limit) throws IOException {
        List<String> out = new ArrayList<>();
        for (int i = size(in, limit); i > 0; i--) out.add(in.readUTF());
        return List.copyOf(out);
    }
}
