package ict.minesunshineone.kaleido.enhanced;

import ict.minesunshineone.kaleido.enhanced.wire.EnhancedMath;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.world.item.component.CustomData;

import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/** Shared state & zero-copy parser for Grilling's skewer eating HUD across all 10 MC versions. */
public final class SkewerHudState {
    public static final String NS = "kaleidoscope_grilling";
    public static final String BASE_PATH = "textures/gui/skewer_eating_base.png";
    public static final String YELLOW_PATH = "textures/gui/skewer_eating_progress_yellow.png";
    public static final String GREEN_PATH = "textures/gui/skewer_eating_progress_green.png";
    public static final String ATLAS_PATH = "textures/gui/skewer_eating_icons.png";
    public static final int WIDTH = 102;
    public static final int HEIGHT = 5;
    public static final int ICON = 16;
    public static final int MINIMUM = 25;

    private static Display display;
    private static int[] cachedAtlasDims;
    private static final Frame REUSABLE_FRAME = new Frame();

    private record Glyph(char ch, Style style) { }
    public record Layer(int index, int argb) { }
    public record Display(WeakReference<LocalPlayer> owner, WeakReference<ClientPacketListener> connection,
                          CustomData stamp, String token, int tick, List<Layer> layers) { }
    public static final class Frame {
        private int fill, x, y, iconX, iconY, atlasWidth, atlasHeight;
        private boolean ready;
        private List<Layer> layers = List.of();

        Frame set(int fill, int x, int y, int iconX, int iconY, boolean ready,
                  int atlasWidth, int atlasHeight, List<Layer> layers) {
            this.fill = fill;
            this.x = x;
            this.y = y;
            this.iconX = iconX;
            this.iconY = iconY;
            this.ready = ready;
            this.atlasWidth = atlasWidth;
            this.atlasHeight = atlasHeight;
            this.layers = layers;
            return this;
        }

        public int fill() { return fill; }
        public int x() { return x; }
        public int y() { return y; }
        public int iconX() { return iconX; }
        public int iconY() { return iconY; }
        public boolean ready() { return ready; }
        public int atlasWidth() { return atlasWidth; }
        public int atlasHeight() { return atlasHeight; }
        public List<Layer> layers() { return layers; }
    }

    private SkewerHudState() { }

    public static void clear() {
        display = null;
    }

    public static void invalidateResources() {
        cachedAtlasDims = null;
    }

    private static String token(CustomData data) {
        CompoundTag tag = McCompat.customDataTag(data);
        if (tag == null) {
            return "";
        }
        CompoundTag pbv = McCompat.getCompound(tag, "PublicBukkitValues");
        return pbv == null ? "" : McCompat.getString(pbv, NS + ":eating_token");
    }

    public static boolean receive(ClientPacketListener connection, Component text) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.getConnection() != connection || !McCompat.isSkewerHudFont(text.getStyle())) {
            return false;
        }
        var glyphs = new ArrayList<Glyph>();
        boolean invalid = text.visit((style, content) -> {
            if (!McCompat.isSkewerHudFont(style) || glyphs.size() + content.length() > 36) {
                return Optional.of(Boolean.TRUE);
            }
            for (int i = 0; i < content.length(); i++) {
                glyphs.add(new Glyph(content.charAt(i), style));
            }
            return Optional.empty();
        }, Style.EMPTY).isPresent();
        if (invalid) {
            return false;
        }
        int n = glyphs.size();
        if (n == 1 && glyphs.getFirst().ch == '\uf100') {
            display = null;
            return true;
        }
        if (n < 6 || n % 2 != 0 || glyphs.getFirst().ch != '\uf164' || !bar(glyphs.get(1).ch)
                || !space(glyphs.get(2).ch) || !space(glyphs.getLast().ch)) {
            return false;
        }
        var layers = new ArrayList<Layer>((n - 4) / 2);
        boolean pending = glyphs.get(1).ch < '\ue080';
        for (int i = 3; i < n - 1; i += 2) {
            var icon = glyphs.get(i);
            if (icon.ch < '\ue200' || icon.ch >= '\uf000' || !space(glyphs.get(i + 1).ch)) {
                return false;
            }
            int index = icon.ch - '\ue200';
            if (((index & 1) == 1) != pending) {
                return false;
            }
            int tint = icon.style.getColor() == null ? 0xffffff : icon.style.getColor().getValue();
            String metadata = icon.style.getInsertion();
            if (metadata != null && metadata.startsWith("ict_skewer:") && metadata.length() <= 17) {
                try {
                    tint = Integer.parseUnsignedInt(metadata.substring(11), 16) & 0xffffff;
                } catch (NumberFormatException malformed) {
                    return false;
                }
            } else if (pending && tint != 0xffffff) {
                tint = EnhancedMath.skewerUndim(tint);
            }
            layers.add(new Layer(index & ~1, 0xff000000 | tint));
        }
        var actor = mc.player;
        if (actor == null || !actor.isUsingItem()) {
            display = null;
            return true;
        }
        var stamp = actor.getUseItem().get(DataComponents.CUSTOM_DATA);
        var previous = display;
        String marker = previous != null && previous.owner.get() == actor && stamp == previous.stamp
                ? previous.token : token(stamp);
        if (marker.length() != 36) {
            display = null;
            return true;
        }
        display = new Display(new WeakReference<>(actor), new WeakReference<>(connection),
                stamp, marker, actor.tickCount, List.copyOf(layers));
        return true;
    }

    public static Frame prepareFrame(int guiWidth, int guiHeight, DeltaTracker delta) {
        Display current = display;
        if (current == null) {
            return null;
        }
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null || current.owner.get() != player || current.connection.get() != mc.getConnection()
                || !player.isUsingItem() || player.tickCount - current.tick > 10) {
            display = null;
            return null;
        }
        var item = player.getUseItem();
        var stamp = item.get(DataComponents.CUSTOM_DATA);
        if (stamp != current.stamp && !current.token.equals(token(stamp))) {
            display = null;
            return null;
        }
        int duration = item.getUseDuration(player);
        if (duration <= 0) {
            return null;
        }
        float elapsed = McCompat.ticksUsingItem(player, delta);
        boolean ready = elapsed >= MINIMUM;
        int fill = Math.clamp(Math.round(WIDTH * elapsed / duration), 0, WIDTH);
        int x = guiWidth / 2 + 50 - WIDTH / 2;
        int y = guiHeight - 54;
        int iconX = x + Math.round(WIDTH * MINIMUM / (float) duration) - ICON / 2;
        int iconY = y - (ICON - HEIGHT) / 2;
        int[] dims = cachedAtlasDims;
        if (dims == null) {
            dims = McCompat.atlasDimensions(mc, NS, ATLAS_PATH);
            if (dims[0] > 0 && dims[1] > 0) {
                cachedAtlasDims = dims;
            }
        }
        return REUSABLE_FRAME.set(fill, x, y, iconX, iconY, ready, dims[0], dims[1], current.layers);
    }

    private static boolean bar(char ch) {
        return ch >= '\ue000' && ch <= '\ue066' || ch >= '\ue080' && ch <= '\ue0e6';
    }

    private static boolean space(char ch) {
        return ch >= '\uf000' && ch <= '\uf200';
    }
}
