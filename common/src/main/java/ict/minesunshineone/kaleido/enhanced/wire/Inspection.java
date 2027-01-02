package ict.minesunshineone.kaleido.enhanced.wire;

import java.io.ByteArrayInputStream;
import java.io.DataInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;

/** inspect/v1: server-authorized block position or interaction entity and an optional display-only icon. */
public record Inspection(int x, int y, int z, int entity, int flags, int tier, int power,
                         String id, String title, String source, EnhancedWire.BlockHudItem icon) {
    public boolean crop() { return (flags & 64) != 0; }
    public boolean required() { return (flags & 128) != 0; }
    public int tools() { return flags & 63; }

    public static Inspection decode(byte[] bytes) {
        if (bytes == null || bytes.length < 29 || bytes.length > 8192) return null;
        try (DataInputStream input = new DataInputStream(new ByteArrayInputStream(bytes))) {
            if (input.readUnsignedByte() != 1) return null;
            int x = input.readInt(), y = input.readInt(), z = input.readInt(), entity = input.readInt();
            int flags = input.readUnsignedByte(), tier = input.readUnsignedByte(), power = input.readInt();
            if (tier > 3 || power < 0) return null;
            String id = text(input), title = text(input), source = text(input);
            EnhancedWire.BlockHudItem icon = null;
            if (input.available() > 0) {
                String base = text(input), model = text(input);
                int cmd = input.readInt(), tint = input.readInt(), glint = input.readUnsignedByte();
                if (glint > 1 || base.isEmpty()) return null;
                icon = new EnhancedWire.BlockHudItem(base, model, cmd, tint, glint, 1, "");
            }
            return input.available() == 0 ? new Inspection(x, y, z, entity, flags, tier, power, id, title, source, icon) : null;
        } catch (IOException invalid) {
            return null;
        }
    }

    private static String text(DataInputStream input) throws IOException {
        int length = input.readUnsignedShort();
        if (length > input.available()) throw new IOException("Truncated inspection field");
        return new String(input.readNBytes(length), StandardCharsets.UTF_8);
    }
}
