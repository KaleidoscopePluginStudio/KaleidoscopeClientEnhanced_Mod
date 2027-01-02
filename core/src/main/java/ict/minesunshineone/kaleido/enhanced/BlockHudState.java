package ict.minesunshineone.kaleido.enhanced;

import ict.minesunshineone.kaleido.enhanced.wire.EnhancedWire;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;

import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Shared state, lease tracking, and per-Font layout cache for Look-At Block HUD cards (block_hud/v1).
 * Eliminates per-frame text width measurement, string concatenation, and truncation allocations.
 */
public final class BlockHudState {
    public static final int CARD_BG = 0xD81A1A1E;
    public static final int CARD_BORDER = 0x9032323A;
    public static final int DIVIDER_COLOR = 0x55484852;
    public static final int BAR_BG = 0xCC0E0E12;
    public static final int BAR_BORDER = 0x80383844;
    public static final int TITLE_COLOR = 0xFFF5F5F7;
    public static final int SUBTITLE_COLOR = 0xFFB8B8C4;
    public static final int ITEM_NAME_COLOR = 0xFFECECF0;
    public static final int ITEM_COUNT_COLOR = 0xFFD4A75A;
    public static final int BOTTOM_COUNTER_COLOR = 0xFFF5F5F7;

    public static final int PAD_X = 9;
    public static final int PAD_Y = 7;
    public static final int HEADER_HEIGHT = 14;
    public static final int MIN_CARD_WIDTH = 128;
    public static final int MAX_CARD_WIDTH = 228;
    public static final int ROW_HEIGHT = 18;
    public static final int GRID_CELL = 20;
    public static final int GRID_COLS = 4;

    private static final long LEASE_NANOS = 6_000_000_000L;

    private static WeakReference<ClientPacketListener> owner = new WeakReference<>(null);
    private static long receivedAt;
    private static byte[] lastPayload;
    private static EnhancedWire.BlockHudPacket currentPacket;
    private static PreparedCard currentCard;
    private static float fadeAlpha = 0.0f;
    private static long lastRenderNanos = 0L;
    // The server can renew an identical packet indefinitely, even after Jade has been hidden.
    private static final long JADE_GRACE_NANOS = 250_000_000L;
    private static WeakReference<Object> jadeTooltip = new WeakReference<>(null);
    private static long jadeRenderedAt;
    private static long wthitRenderedAt;

    public record PreparedItem(
            ItemStack stack,
            Object spriteTexture,
            int tintColor,
            boolean compactGrid,
            int count,
            String countText,
            String gridCountText,
            Component label
    ) { }

    public record PreparedBar(Component label, float progress, int fillColor, Component valueText, boolean hasValue) { }

    public record PreparedLine(Component text, int color) { }

    public static final class PreparedCard {
        public final Component title;
        public final int accentColor;
        public final Component subtitle;
        public final Component bottomCounter;
        public final List<PreparedItem> items;
        public final List<PreparedBar> bars;
        public final List<PreparedLine> lines;

        private final Language language = Language.getInstance();
        private Font measuredFont;
        private int cardW;
        private int cardH;
        private boolean hasBody;
        private int subtitleWidth;
        private int bottomCounterWidth;
        private Component displayTitle;
        private int[] itemCountWidths;
        private String[] itemTrimmedNames;
        private int[] barValueWidths;
        private Component[] barDisplayLabels;
        private Component[] lineDisplayTexts;

        PreparedCard(Component title, int accentColor, Component subtitle, Component bottomCounter,
                     List<PreparedItem> items, List<PreparedBar> bars, List<PreparedLine> lines) {
            this.title = title;
            this.accentColor = accentColor;
            this.subtitle = subtitle;
            this.bottomCounter = bottomCounter;
            this.items = items;
            this.bars = bars;
            this.lines = lines;
        }

        public void ensureLayout(Font font) {
            if (this.measuredFont == font) {
                return;
            }
            this.measuredFont = font;
            int contentWidth = font.width(this.title);
            this.subtitleWidth = this.subtitle != null ? font.width(this.subtitle) : 0;
            if (this.subtitle != null) {
                contentWidth = Math.max(contentWidth, contentWidth + 8 + this.subtitleWidth);
            }
            this.bottomCounterWidth = this.bottomCounter != null ? font.width(this.bottomCounter) : 0;

            int itemCount = this.items.size();
            this.itemCountWidths = new int[itemCount];
            this.itemTrimmedNames = new String[itemCount];
            int bodyHeight = 0;
            int idx = 0;
            while (idx < itemCount) {
                if (this.items.get(idx).compactGrid()) {
                    int start = idx;
                    while (idx < itemCount && this.items.get(idx).compactGrid()) {
                        idx++;
                    }
                    int count = idx - start;
                    int cols = Math.min(count, GRID_COLS);
                    int rows = (count + GRID_COLS - 1) / GRID_COLS;
                    contentWidth = Math.max(contentWidth, cols * GRID_CELL - 2);
                    bodyHeight += rows * GRID_CELL + 2;
                } else {
                    PreparedItem item = this.items.get(idx);
                    int countW = item.countText().isEmpty() ? 0 : font.width(item.countText());
                    this.itemCountWidths[idx] = countW;
                    int rowW = 20 + font.width(item.label());
                    if (countW > 0) {
                        rowW += 10 + countW;
                    }
                    contentWidth = Math.max(contentWidth, rowW);
                    bodyHeight += ROW_HEIGHT + 2;
                    idx++;
                }
            }

            int barCount = this.bars.size();
            this.barValueWidths = new int[barCount];
            for (int i = 0; i < barCount; i++) {
                PreparedBar bar = this.bars.get(i);
                int valW = bar.hasValue() ? font.width(bar.valueText()) : 0;
                this.barValueWidths[i] = valW;
                int headerW = font.width(bar.label()) + (valW == 0 ? 0 : 10 + valW);
                contentWidth = Math.max(contentWidth, Math.max(headerW, 110));
                bodyHeight += 18;
            }

            for (PreparedLine line : this.lines) {
                contentWidth = Math.max(contentWidth, font.width(line.text()));
                bodyHeight += 11;
            }

            this.cardW = Mth.clamp(contentWidth + PAD_X * 2, MIN_CARD_WIDTH, MAX_CARD_WIDTH);
            this.hasBody = bodyHeight > 0;
            this.cardH = PAD_Y + HEADER_HEIGHT + (this.hasBody ? 6 + bodyHeight : 0) + PAD_Y - 1;

            int innerSpan = this.cardW - PAD_X * 2;
            int maxTitleW = this.subtitle != null ? Math.max(24, innerSpan - this.subtitleWidth - 8) : innerSpan;
            this.displayTitle = fitComponent(font, this.title, maxTitleW);

            for (int i = 0; i < itemCount; i++) {
                PreparedItem item = this.items.get(i);
                if (item.compactGrid()) {
                    continue;
                }
                int countW = this.itemCountWidths[i];
                int maxNameW = Math.max(24, (innerSpan - 20) - (countW > 0 ? countW + 6 : 0));
                String nameRaw = item.label().getString();
                String trimmed = font.plainSubstrByWidth(nameRaw, maxNameW);
                if (trimmed.length() < nameRaw.length() && maxNameW > 12) {
                    trimmed = font.plainSubstrByWidth(nameRaw, maxNameW - 6) + "…";
                }
                this.itemTrimmedNames[i] = trimmed;
            }

            this.barDisplayLabels = new Component[barCount];
            for (int i = 0; i < barCount; i++) {
                int valW = this.barValueWidths[i];
                int maxLabelW = valW > 0 ? Math.max(24, innerSpan - valW - 8) : innerSpan;
                this.barDisplayLabels[i] = fitComponent(font, this.bars.get(i).label(), maxLabelW);
            }

            int lineCount = this.lines.size();
            this.lineDisplayTexts = new Component[lineCount];
            for (int i = 0; i < lineCount; i++) {
                this.lineDisplayTexts[i] = fitComponent(font, this.lines.get(i).text(), innerSpan);
            }
        }

        private static Component fitComponent(Font font, Component text, int maxWidth) {
            if (font.width(text) <= maxWidth) {
                return text;
            }
            String raw = text.getString();
            String trimmed = maxWidth > 12 ? font.plainSubstrByWidth(raw, maxWidth - 6) + "…" : font.plainSubstrByWidth(raw, maxWidth);
            return Component.literal(trimmed).withStyle(text.getStyle());
        }

        public int cardW() { return this.cardW; }
        public int cardH() { return this.cardH; }
        public boolean hasBody() { return this.hasBody; }
        public Component displayTitle() { return this.displayTitle; }
        public int subtitleWidth() { return this.subtitleWidth; }
        public int bottomCounterWidth() { return this.bottomCounterWidth; }
        public int itemCountWidth(int i) { return this.itemCountWidths[i]; }
        public String itemTrimmedName(int i) { return this.itemTrimmedNames[i]; }
        public int barValueWidth(int i) { return this.barValueWidths[i]; }
        public Component barDisplayLabel(int i) { return this.barDisplayLabels[i]; }
        public Component lineDisplayText(int i) { return this.lineDisplayTexts[i]; }
    }

    private BlockHudState() { }

    public static void receive(ClientPacketListener listener, byte[] data) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.getConnection() != listener || !EnhancedHandshake.isConnected(listener)) {
            return;
        }
        if (data == null || data.length == 0 || !EnhancedConfig.get().blockHudEnabled) {
            clear(listener);
            return;
        }
        long now = System.nanoTime();
        if (owner.get() == listener && Arrays.equals(lastPayload, data)) {
            receivedAt = now;
            return;
        }
        EnhancedWire.BlockHudPacket packet = EnhancedWire.BlockHudPacket.decode(data);
        if (packet == null) {
            clear(listener);
            return;
        }
        boolean wasEmpty = currentPacket == null || owner.get() != listener;
        currentPacket = packet;
        currentCard = null;
        // A progress update changes the content, not the renderer. Jade rebuilds its tooltip
        // on a different tick from packet delivery; keep the last confirmed draw across that gap.
        if (owner.get() != listener) {
            resetJade();
            owner = new WeakReference<>(listener);
        }
        lastPayload = data;
        receivedAt = now;
        if (wasEmpty) {
            fadeAlpha = 0.0f;
            lastRenderNanos = now;
        }
    }

    public static void expire(ClientPacketListener listener) {
        if (currentPacket != null && System.nanoTime() - receivedAt >= LEASE_NANOS) {
            clear(listener);
        }
    }

    public static void clear(ClientPacketListener listener) {
        if (listener == null || owner.get() == listener) {
            currentPacket = null;
            currentCard = null;
            lastPayload = null;
            lastRenderNanos = 0L;
            fadeAlpha = 0.0f;
            resetJade();
            owner.clear();
        }
    }

    // The server can renew an unchanged card. Keep its packet, lease and fade across reloads.
    public static void invalidateResources() {
        currentCard = null;
        resetJade();
    }

    public static PreparedCard currentCard(Minecraft mc) {
        if (currentPacket == null) {
            fadeAlpha = 0.0f;
            return null;
        }
        return resolveCurrentCard(mc);
    }

    /**
     * Read-only card access for the optional Jade integration.
     * Unlike {@link #currentCard(Minecraft)} this never touches the overlay fade state.
     */
    public static PreparedCard jadeCard(Minecraft mc) {
        if (currentPacket == null) {
            return null;
        }
        return resolveCurrentCard(mc);
    }

    private static void resetJade() {
        jadeTooltip.clear();
        jadeRenderedAt = 0L;
        wthitRenderedAt = 0L;
    }

    // A provider can be called for a hidden details box. Only a render of that exact tooltip
    // suppresses the standalone card. Do not retain Jade objects or link its API from core.
    public static void trackJadeTooltip(Object tooltip) {
        if (jadeTooltip.get() != tooltip) jadeTooltip = new WeakReference<>(tooltip);
    }

    public static void jadeRendered(Object tooltip) {
        // Unrelated/lingering tooltip callbacks must neither revoke nor renew a confirmed draw.
        // If Jade stops drawing our content, the existing bounded grace period restores the overlay.
        if (tooltip != null && jadeTooltip.get() == tooltip && EnhancedConfig.get().blockHudUseJade) {
            jadeRenderedAt = System.nanoTime();
        }
    }

    public static void wthitRendered() {
        if (EnhancedConfig.get().blockHudUseWthit) wthitRenderedAt = System.nanoTime();
    }

    public static boolean isHandledByViewer() {
        return isHandledByJade() || (wthitRenderedAt != 0L && EnhancedConfig.get().blockHudUseWthit
                && System.nanoTime() - wthitRenderedAt < JADE_GRACE_NANOS);
    }

    public static boolean isHandledByJade() {
        return jadeRenderedAt != 0L && EnhancedConfig.get().blockHudUseJade
                && System.nanoTime() - jadeRenderedAt < JADE_GRACE_NANOS;
    }

    private static PreparedCard resolveCurrentCard(Minecraft mc) {
        if (mc.player == null || mc.getConnection() == null || mc.getConnection() != owner.get() || McCompat.hasOpenScreen(mc)) {
            return null;
        }
        // Re-resolve translation fallbacks and sprites as well as the per-font layout.
        if (currentCard == null || currentCard.language != Language.getInstance()) {
            currentCard = prepare(currentPacket);
        }
        return currentCard;
    }

    public static float advanceAlpha() {
        if (fadeAlpha >= 1.0f) {
            return 1.0f;
        }
        long now = System.nanoTime();
        float dt = lastRenderNanos == 0L ? 0.016f : Math.clamp((now - lastRenderNanos) / 1_000_000_000.0f, 0.0f, 0.1f);
        lastRenderNanos = now;
        fadeAlpha = Math.min(1.0f, fadeAlpha + dt * 7.5f);
        return fadeAlpha * fadeAlpha * (3.0f - 2.0f * fadeAlpha);
    }

    private static PreparedCard prepare(EnhancedWire.BlockHudPacket packet) {
        Component title = HudTextResolver.resolve(packet.title());
        int accent = packet.accentColor() == 0 ? 0xFFD4A75A : (0xFF000000 | (packet.accentColor() & 0x00FFFFFF));
        Component subtitle = packet.subtitle().isEmpty() ? null : HudTextResolver.resolve(packet.subtitle());
        Component bottomCounter = packet.bottomCounter().isEmpty() ? null : HudTextResolver.resolve(packet.bottomCounter());

        List<PreparedItem> items = new ArrayList<>(packet.items().size());
        for (EnhancedWire.BlockHudItem raw : packet.items()) {
            String countText = raw.count() > 0 ? "×" + raw.count() : "";
            String gridCountText = raw.count() > 1 ? String.valueOf(raw.count()) : "";
            if (raw.isSpriteMode()) {
                Object spriteTex = HudTextures.parseSpriteTexture(raw.itemModelId());
                Component label = raw.label().isEmpty() ? Component.empty() : HudTextResolver.resolve(raw.label());
                items.add(new PreparedItem(ItemStack.EMPTY, spriteTex, raw.tintColor(), raw.compactGrid(),
                        raw.count(), countText, gridCountText, label));
            } else {
                ItemStack stack = McCompat.buildBlockHudItemStack(raw);
                Component label;
                if (!raw.label().isEmpty()) {
                    label = HudTextResolver.resolve(raw.label());
                } else if (!raw.compactGrid()) {
                    label = stack.getHoverName();
                } else {
                    label = Component.empty();
                }
                items.add(new PreparedItem(stack, null, raw.tintColor(), raw.compactGrid(),
                        raw.count(), countText, gridCountText, label));
            }
        }

        List<PreparedBar> bars = new ArrayList<>(packet.bars().size());
        for (EnhancedWire.BlockHudBar raw : packet.bars()) {
            boolean hasVal = !raw.valueText().isEmpty();
            bars.add(new PreparedBar(
                    HudTextResolver.resolve(raw.label()),
                    Mth.clamp(raw.progress(), 0.0f, 1.0f),
                    raw.fillColor() == 0 ? accent : (0xFF000000 | (raw.fillColor() & 0x00FFFFFF)),
                    hasVal ? HudTextResolver.resolve(raw.valueText()) : Component.empty(),
                    hasVal
            ));
        }

        List<PreparedLine> lines = new ArrayList<>(packet.lines().size());
        for (EnhancedWire.BlockHudLine raw : packet.lines()) {
            int color = raw.color() == 0 ? 0xFFE0E0E0 : (0xFF000000 | (raw.color() & 0x00FFFFFF));
            lines.add(new PreparedLine(HudTextResolver.resolve(raw.text()), color));
        }

        return new PreparedCard(title, accent, subtitle, bottomCounter,
                List.copyOf(items), List.copyOf(bars), List.copyOf(lines));
    }
}
