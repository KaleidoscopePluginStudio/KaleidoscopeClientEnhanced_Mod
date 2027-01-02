package ict.minesunshineone.kaleido.enhanced;

import ict.minesunshineone.kaleido.enhanced.wire.EffectStatusCache;
import ict.minesunshineone.kaleido.enhanced.wire.EffectStatusLayout;
import ict.minesunshineone.kaleido.enhanced.wire.EnhancedEffectNames;
import ict.minesunshineone.kaleido.enhanced.wire.EnhancedWire;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.LerpingBossEvent;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.contents.PlainTextContents;

import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.function.Function;

/** Shared client-thread state for the inventory, top-right HUD and legacy BossBars. */
public final class CustomEffectState {
    private static final int MAX_CACHED_ORDINARY_BARS = 128;
    private static final Function<LerpingBossEvent, Component> MARKED_TITLE = CustomEffectState::markedTitle;
    private static final Function<Component, List<SyncedEffect>> DECODE_FALLBACK = CustomEffectState::decodeFallbackBossBar;
    private static WeakReference<ClientPacketListener> owner;
    private static final EffectStatusCache<Component, SyncedEffect> CACHE = new EffectStatusCache<>();
    private static EffectRows rows = EffectRows.EMPTY;
    private static List<LerpingBossEvent> ordinaryBars = List.of();

    public static final class SyncedEffect extends EffectStatusCache.Entry {
        public final String namespace;
        public final String path;
        public final int amplifier;
        public final int category;
        public final int rgbColor;
        public final String displayName;
        public final Component fallbackIcon;
        public final String fallbackTime;

        SyncedEffect(String namespace, String path, int amplifier, int remainingTicks, int category, int rgbColor,
                     String displayName, Component fallbackIcon, String fallbackTime) {
            super(namespace + ":" + path, remainingTicks);
            this.namespace = namespace;
            this.path = path;
            this.amplifier = amplifier;
            this.category = category;
            this.rgbColor = rgbColor;
            this.displayName = displayName;
            this.fallbackIcon = fallbackIcon;
            this.fallbackTime = fallbackTime;
        }

        public boolean isBeneficialOrNeutral() {
            return this.category != EnhancedWire.CAT_HARMFUL;
        }

        public String formattedDuration(float tickRate) {
            if (this.fallbackTime != null && this.remainingTicks < 0) {
                return this.fallbackTime;
            }
            return EffectStatusLayout.formatDuration(this.remainingTicks, tickRate);
        }
    }

    public record EffectRows(List<SyncedEffect> all, List<SyncedEffect> row1, List<SyncedEffect> row2) {
        public static final EffectRows EMPTY = new EffectRows(List.of(), List.of(), List.of());

        public boolean isEmpty() {
            return this.all.isEmpty();
        }
    }

    private CustomEffectState() { }

    private static void bind(ClientPacketListener listener) {
        if (owner != null && (listener == null || !owner.refersTo(listener))) clear(null);
        if (owner == null && listener != null) owner = new WeakReference<>(listener);
    }

    public static void receiveSync(ClientPacketListener listener, byte[] data) {
        if (listener == null || data == null || Minecraft.getInstance().getConnection() != listener) {
            return;
        }
        bind(listener);
        if (data.length == 0) {
            CACHE.clear();
            rows = EffectRows.EMPTY;
            return;
        }
        EnhancedWire.EffectSyncPacket packet = EnhancedWire.EffectSyncPacket.decode(data);
        if (packet != null) CACHE.replace(packet, CustomEffectState::decodeSync);
    }

    private static SyncedEffect decodeSync(EnhancedWire.EffectEntry entry) {
        String rawId = entry.effectId();
        int colon = rawId.indexOf(':');
        if (colon <= 0 || colon >= rawId.length() - 1) return null;
        String ns = rawId.substring(0, colon);
        String path = rawId.substring(colon + 1);
        if (!isValidResourceSegment(ns, false) || !isValidResourceSegment(path, true)) return null;
        return new SyncedEffect(ns, path, entry.amplifier(), entry.remainingTicks(), entry.category(),
                entry.rgbColor(), entry.displayName(), null, null);
    }

    public static void clear(ClientPacketListener listener) {
        if (listener == null || (owner != null && owner.refersTo(listener))) {
            CACHE.clear();
            rows = EffectRows.EMPTY;
            ordinaryBars = List.of();
            owner = null;
        }
    }

    public static void tick() {
        Minecraft mc = Minecraft.getInstance();
        bind(mc.getConnection());
        if (!mc.isPaused()) CACHE.tick();
    }

    public static boolean isEffectBossBar(Component title) {
        return title != null && EffectStatusLayout.BOSSBAR_MARKER.equals(title.getStyle().getInsertion());
    }

    private static Component markedTitle(LerpingBossEvent event) {
        Component title = event.getName();
        return isEffectBossBar(title) ? title : null;
    }

    public static Collection<LerpingBossEvent> filterOrdinaryBossBars(Collection<LerpingBossEvent> events) {
        if (events == null || events.isEmpty()) {
            if (!CACHE.isEmpty()) {
                bind(Minecraft.getInstance().getConnection());
                CACHE.active(events, MARKED_TITLE, DECODE_FALLBACK);
            }
            ordinaryBars = List.of();
            return events;
        }
        bind(Minecraft.getInstance().getConnection());
        CACHE.active(events, MARKED_TITLE, DECODE_FALLBACK);
        int count = 0, marked = 0;
        boolean unchanged = true;
        for (LerpingBossEvent event : events) {
            Component title = markedTitle(event);
            if (title != null && CACHE.represented(marked++, title)) continue;
            if (count >= ordinaryBars.size() || ordinaryBars.get(count) != event) unchanged = false;
            count++;
        }
        if (count == events.size()) {
            ordinaryBars = List.of();
            return events;
        }
        if (unchanged && count == ordinaryBars.size()) return ordinaryBars;
        List<LerpingBossEvent> filtered = new ArrayList<>(count);
        marked = 0;
        for (LerpingBossEvent event : events) {
            Component title = markedTitle(event);
            if (title == null || !CACHE.represented(marked++, title)) filtered.add(event);
        }
        // Do not retain arbitrarily large collections of unrelated events.
        if (count > MAX_CACHED_ORDINARY_BARS) {
            ordinaryBars = List.of();
            return filtered;
        }
        ordinaryBars = List.copyOf(filtered);
        return ordinaryBars;
    }

    public static List<SyncedEffect> activeEffects(Collection<LerpingBossEvent> bossEvents) {
        return activeRows(bossEvents).all();
    }

    public static EffectRows activeRows(Collection<LerpingBossEvent> bossEvents) {
        if ((bossEvents == null || bossEvents.isEmpty()) && CACHE.isEmpty()) {
            return EffectRows.EMPTY;
        }
        bind(Minecraft.getInstance().getConnection());
        List<SyncedEffect> all = CACHE.active(bossEvents, MARKED_TITLE, DECODE_FALLBACK);
        if (rows.all() == all) return rows;
        if (all.isEmpty()) {
            rows = EffectRows.EMPTY;
        } else {
            List<SyncedEffect> row1 = new ArrayList<>(all.size());
            List<SyncedEffect> row2 = new ArrayList<>(4);
            for (SyncedEffect effect : all) {
                (effect.isBeneficialOrNeutral() ? row1 : row2).add(effect);
            }
            rows = new EffectRows(all, List.copyOf(row1), List.copyOf(row2));
        }
        return rows;
    }

    public static MutableComponent resolveDisplayName(SyncedEffect effect, Minecraft mc) {
        MutableComponent base = UnifiedEffectNames.resolve(
                effect.namespace, effect.path, effect.displayName, mc.getLanguageManager().getSelected());
        if (effect.amplifier > 0 && effect.amplifier <= 9) {
            base.append(" ").append(Component.translatable("enchantment.level." + (effect.amplifier + 1)));
        }
        return base;
    }

    private static List<SyncedEffect> decodeFallbackBossBar(Component title) {
        if (title.getContents() != PlainTextContents.EMPTY) {
            return List.of();
        }
        List<Component> parts = title.getSiblings();
        if (parts.size() < 2 || parts.size() > 23) {
            return List.of();
        }
        List<SyncedEffect> result = new ArrayList<>(6);
        int i = 0;
        while (i < parts.size()) {
            if (result.size() >= 6 || i + 1 >= parts.size()) {
                return List.of();
            }
            Component icon = parts.get(i++);
            if (!icon.getSiblings().isEmpty()) {
                return List.of();
            }
            Component time = parts.get(i++);
            if (!isDurationPart(time)) {
                if (i >= parts.size()) {
                    return List.of();
                }
                time = parts.get(i++);
                if (!isDurationPart(time)) {
                    return List.of();
                }
            }
            if (i < parts.size()) {
                if (!parts.get(i++).getString(4).equals("   ") || i >= parts.size()) {
                    return List.of();
                }
            }
            String plainText = ((PlainTextContents) time.getContents()).text();
            EffectStatusLayout.FallbackMarker marker = EffectStatusLayout.parseFallbackMarker(
                    icon.getStyle().getInsertion(), plainText);
            if (marker == null || !isValidResourceSegment(marker.namespace(), false)
                    || !isValidResourceSegment(marker.path(), true)) return List.of();
            result.add(new SyncedEffect(marker.namespace(), marker.path(), marker.amplifier(),
                    marker.remainingTicks(), EnhancedEffectNames.guessFallbackCategory(marker.path()),
                    -1, "", icon, marker.timeText()));
        }
        return List.copyOf(result);
    }

    private static boolean isDurationPart(Component part) {
        return part.getSiblings().isEmpty()
                && part.getContents() instanceof PlainTextContents plain
                && plain.text().length() <= 24
                && plain.text().startsWith(" ");
    }

    private static boolean isValidResourceSegment(String value, boolean allowSlash) {
        if (value == null || value.isEmpty()) {
            return false;
        }
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            boolean ok = (c >= 'a' && c <= 'z') || (c >= '0' && c <= '9')
                    || c == '_' || c == '-' || c == '.' || (allowSlash && c == '/');
            if (!ok) {
                return false;
            }
        }
        return true;
    }
}
