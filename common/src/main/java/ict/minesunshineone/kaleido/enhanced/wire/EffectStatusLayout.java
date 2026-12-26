package ict.minesunshineone.kaleido.enhanced.wire;

import java.util.function.Predicate;

/** Pure layout, duration formatting, blink curve, and fallback marker helpers for HUD & Inventory effects. */
public final class EffectStatusLayout {
    public static final String BOSSBAR_MARKER = "ict_kaleidoscope:effect_hud/v1";
    public static final String EFFECT_MARKER = "ict_kaleidoscope:status_effect/v1/";
    public static final String TR_PREFIX = "@tr:";

    public record FallbackMarker(String namespace, String path, int amplifier, int remainingTicks, String timeText) { }

    public record HudTextResolution(boolean translatable, String value) { }

    private EffectStatusLayout() { }

    public static String formatDuration(int remainingTicks, float tickRate) {
        return formatSeconds(durationSeconds(remainingTicks, tickRate));
    }

    public static int durationSeconds(int remainingTicks, float tickRate) {
        int ticks = Math.max(0, remainingTicks);
        float rate = tickRate > 0.0f ? tickRate : 20.0f;
        return (int) (ticks / rate);
    }

    public static String formatSeconds(int totalSeconds) {
        int minutes = totalSeconds / 60;
        int seconds = totalSeconds % 60;
        if (minutes >= 60) {
            int hours = minutes / 60;
            minutes = minutes % 60;
            return hours + ":" + twoDigits(minutes) + ":" + twoDigits(seconds);
        }
        return minutes + ":" + twoDigits(seconds);
    }

    private static String twoDigits(int value) {
        return value < 10 ? "0" + value : Integer.toString(value);
    }

    public static int parseDurationTicks(String timeStr) {
        if (timeStr == null || timeStr.isEmpty()) {
            return -1;
        }
        try {
            String[] parts = timeStr.split(":");
            long totalSeconds;
            if (parts.length == 2) {
                int m = Integer.parseInt(parts[0]);
                int s = Integer.parseInt(parts[1]);
                if (m < 0 || s < 0) return -1;
                totalSeconds = m * 60L + s;
            } else if (parts.length == 3) {
                int h = Integer.parseInt(parts[0]);
                int m = Integer.parseInt(parts[1]);
                int s = Integer.parseInt(parts[2]);
                if (h < 0 || m < 0 || s < 0) return -1;
                totalSeconds = h * 3600L + m * 60L + s;
            } else {
                return -1;
            }
            return (int) Math.min(Integer.MAX_VALUE, totalSeconds * 20L);
        } catch (NumberFormatException ignored) {
        }
        return -1;
    }

    /** Exact vanilla MobEffect <=10s blinking alpha curve. */
    public static float computeBlinkAlpha(int remainingTicks) {
        if (remainingTicks < 0 || remainingTicks > 200) {
            return 1.0f;
        }
        int secsFromTen = 10 - remainingTicks / 20;
        float base = Math.clamp(remainingTicks / 10.0f / 5.0f * 0.5f, 0.0f, 0.5f);
        float osc = (float) Math.cos(remainingTicks * Math.PI / 5.0) * Math.clamp(secsFromTen / 10.0f * 0.25f, 0.0f, 0.25f);
        return Math.clamp(base + osc, 0.0f, 1.0f);
    }

    /** Vanilla draws each visible icon at width - 25 * n, even when our row is compressed. */
    public static int customRowWidth(int screenWidth, int vanillaCount) {
        return (int) Math.max(0L, screenWidth - 25L * Math.max(0, vanillaCount));
    }

    public static int rowStep(int totalCount, int screenWidth) {
        int maxRowWidth = Math.max(25, screenWidth - 8);
        int step = 25;
        if (totalCount * 25 > maxRowWidth && totalCount > 1) {
            step = Math.max(12, (maxRowWidth - 24) / (totalCount - 1));
        }
        return step;
    }

    public static int slotX(int screenWidth, int slotIndex, int step) {
        return screenWidth - 25 - (slotIndex - 1) * step;
    }

    public static int inventorySpacing(int totalCount) {
        return totalCount > 5 ? Math.max(1, 132 / (totalCount - 1)) : 33;
    }

    public static FallbackMarker parseFallbackMarker(String marker, String durationLabel) {
        if (marker == null || durationLabel == null || marker.length() > 170 || !marker.startsWith(EFFECT_MARKER)) {
            return null;
        }
        int split = marker.lastIndexOf('/');
        if (split <= EFFECT_MARKER.length() || split == marker.length() - 1) {
            return null;
        }
        String idText = marker.substring(EFFECT_MARKER.length(), split);
        int colon = idText.indexOf(':');
        if (colon < 1 || colon == idText.length() - 1) {
            return null;
        }
        String namespace = idText.substring(0, colon);
        String path = idText.substring(colon + 1);
        if (!EnhancedEffectNames.isManagedEffectNamespace(namespace)) {
            return null;
        }
        int amp;
        try {
            amp = Integer.parseInt(marker.substring(split + 1));
        } catch (NumberFormatException ignored) {
            return null;
        }
        if (amp < 0 || amp > 255) {
            return null;
        }
        String prefix = amp == 0 ? " " : " " + (amp + 1) + " ";
        if (!durationLabel.startsWith(prefix) || durationLabel.length() == prefix.length()) {
            return null;
        }
        String timeStr = durationLabel.substring(prefix.length());
        return new FallbackMarker(namespace, path, amp, parseDurationTicks(timeStr), timeStr);
    }

    public static HudTextResolution resolveHudText(String raw, Predicate<String> hasKey) {
        if (raw == null || raw.isEmpty()) {
            return new HudTextResolution(false, "");
        }
        if (!raw.startsWith(TR_PREFIX)) {
            return new HudTextResolution(false, raw);
        }
        String body = raw.substring(TR_PREFIX.length());
        int pipe = body.indexOf('|');
        String key = pipe >= 0 ? body.substring(0, pipe) : body;
        String fallback = pipe >= 0 ? body.substring(pipe + 1) : "";
        if (hasKey.test(key)) {
            return new HudTextResolution(true, key);
        }
        if (!fallback.isEmpty()) {
            return new HudTextResolution(false, fallback);
        }
        return new HudTextResolution(true, key);
    }
}
