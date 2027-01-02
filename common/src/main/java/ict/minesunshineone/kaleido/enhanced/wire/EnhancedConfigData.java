package ict.minesunshineone.kaleido.enhanced.wire;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.HashMap;
import java.util.Map;
import java.util.function.BiConsumer;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Pure Java 21 configuration model & flat JSON persistence for config/kaleidoscope_client_enhanced.json.
 * Zero Minecraft/Fabric/Gson dependencies so :common stays 100% standalone.
 */
public final class EnhancedConfigData {
    public static final String FILE_NAME = "kaleidoscope_client_enhanced.json";

    private static final int MAX_BYTES = 64 * 1024;
    private static final String WS = "[ \\t\\r\\n]*+";
    private static final Pattern OBJECT = Pattern.compile(WS + "\\{" + WS + "(.*)\\}" + WS, Pattern.DOTALL);
    // Flat schema: simple option names and JSON booleans/numbers only.
    private static final Pattern ENTRY = Pattern.compile(WS + "\"([A-Za-z0-9_]+)\"" + WS + ":" + WS
            + "(true|false|-?(?:0|[1-9][0-9]*)(?:\\.[0-9]+)?(?:[eE][+-]?[0-9]+)?)" + WS);

    public boolean vanillaTopRightEffectHud = true;
    public boolean inventoryEffectPanelEnabled = true;
    public boolean blockHudEnabled = true;
    public boolean blockHudUseJade = true;
    public boolean blockHudUseWthit = true;
    public boolean catalogEnabled = true;
    public boolean creativeCatalogEnabled = true;
    public boolean blockHudBottomCounter = true;
    public int blockHudOffsetX = 0;
    public int blockHudOffsetY = 0;
    public float tipsyRollMultiplier = 1.0f;
    public boolean tipsyVignetteEnabled = true;
    public float tipsyVignetteStrength = 1.0f;
    public boolean hotFoodBadgeEnabled = true;
    public boolean ohhYeYeMusicEnabled = true;
    public boolean treasureSenseXrayEnabled = true;

    public EnhancedConfigData() { }

    public void sanitize() {
        this.blockHudOffsetX = offsetX();
        this.blockHudOffsetY = offsetY();
        this.tipsyRollMultiplier = rollMultiplier();
        this.tipsyVignetteStrength = vignetteStrength();
    }

    private int offsetX() {
        return Math.clamp(blockHudOffsetX, -400, 400);
    }

    private int offsetY() {
        return Math.clamp(blockHudOffsetY, -300, 300);
    }

    private float rollMultiplier() {
        return boundedStrength(tipsyRollMultiplier, 3.0f);
    }

    private float vignetteStrength() {
        return boundedStrength(tipsyVignetteStrength, 2.0f);
    }

    private static float boundedStrength(float value, float max) {
        return Float.isFinite(value) && value >= 0.0f ? Math.min(value, max) : 1.0f;
    }

    public String toJson() {
        StringBuilder sb = new StringBuilder(512);
        sb.append("{\n");
        sb.append("  \"vanillaTopRightEffectHud\": ").append(this.vanillaTopRightEffectHud).append(",\n");
        sb.append("  \"inventoryEffectPanelEnabled\": ").append(this.inventoryEffectPanelEnabled).append(",\n");
        sb.append("  \"blockHudEnabled\": ").append(this.blockHudEnabled).append(",\n");
        sb.append("  \"blockHudUseJade\": ").append(this.blockHudUseJade).append(",\n");
        sb.append("  \"blockHudUseWthit\": ").append(this.blockHudUseWthit).append(",\n");
        sb.append("  \"catalogEnabled\": ").append(this.catalogEnabled).append(",\n");
        sb.append("  \"creativeCatalogEnabled\": ").append(this.creativeCatalogEnabled).append(",\n");
        sb.append("  \"blockHudBottomCounter\": ").append(this.blockHudBottomCounter).append(",\n");
        sb.append("  \"blockHudOffsetX\": ").append(offsetX()).append(",\n");
        sb.append("  \"blockHudOffsetY\": ").append(offsetY()).append(",\n");
        sb.append("  \"tipsyRollMultiplier\": ").append(rollMultiplier()).append(",\n");
        sb.append("  \"tipsyVignetteEnabled\": ").append(this.tipsyVignetteEnabled).append(",\n");
        sb.append("  \"tipsyVignetteStrength\": ").append(vignetteStrength()).append(",\n");
        sb.append("  \"hotFoodBadgeEnabled\": ").append(this.hotFoodBadgeEnabled).append(",\n");
        sb.append("  \"ohhYeYeMusicEnabled\": ").append(this.ohhYeYeMusicEnabled).append(",\n");
        sb.append("  \"treasureSenseXrayEnabled\": ").append(this.treasureSenseXrayEnabled).append('\n');
        sb.append("}\n");
        return sb.toString();
    }

    public static EnhancedConfigData fromJson(String json) {
        if (json == null || json.length() > MAX_BYTES) {
            throw new IllegalArgumentException("Missing or oversized config JSON");
        }
        Matcher object = OBJECT.matcher(json);
        if (!object.matches()) {
            throw new IllegalArgumentException("Config JSON must be a single object");
        }
        String body = object.group(1);
        Matcher entry = ENTRY.matcher(body);
        Map<String, String> values = new HashMap<>();
        int pos = 0;
        while (pos < body.length()) {
            if (pos != 0 && body.charAt(pos++) != ',') {
                throw new IllegalArgumentException("Expected comma between config entries");
            }
            if (!entry.region(pos, body.length()).lookingAt()) {
                throw new IllegalArgumentException("Invalid config entry at offset " + (object.start(1) + pos));
            }
            String key = entry.group(1);
            if (values.putIfAbsent(key, entry.group(2)) != null) {
                throw new IllegalArgumentException("Duplicate config key: " + key);
            }
            pos = entry.end();
        }
        EnhancedConfigData config = new EnhancedConfigData();
        config.vanillaTopRightEffectHud = parseBool(values, "vanillaTopRightEffectHud", config.vanillaTopRightEffectHud);
        config.inventoryEffectPanelEnabled = parseBool(values, "inventoryEffectPanelEnabled", config.inventoryEffectPanelEnabled);
        config.blockHudEnabled = parseBool(values, "blockHudEnabled", config.blockHudEnabled);
        config.blockHudUseJade = parseBool(values, "blockHudUseJade", config.blockHudUseJade);
        config.blockHudUseWthit = parseBool(values, "blockHudUseWthit", config.blockHudUseWthit);
        config.catalogEnabled = parseBool(values, "catalogEnabled", config.catalogEnabled);
        config.creativeCatalogEnabled = parseBool(values, "creativeCatalogEnabled", config.creativeCatalogEnabled);
        config.blockHudBottomCounter = parseBool(values, "blockHudBottomCounter", config.blockHudBottomCounter);
        config.blockHudOffsetX = parseInt(values, "blockHudOffsetX", config.blockHudOffsetX);
        config.blockHudOffsetY = parseInt(values, "blockHudOffsetY", config.blockHudOffsetY);
        config.tipsyRollMultiplier = parseFloat(values, "tipsyRollMultiplier", config.tipsyRollMultiplier);
        config.tipsyVignetteEnabled = parseBool(values, "tipsyVignetteEnabled", config.tipsyVignetteEnabled);
        config.tipsyVignetteStrength = parseFloat(values, "tipsyVignetteStrength", config.tipsyVignetteStrength);
        config.hotFoodBadgeEnabled = parseBool(values, "hotFoodBadgeEnabled", config.hotFoodBadgeEnabled);
        config.ohhYeYeMusicEnabled = parseBool(values, "ohhYeYeMusicEnabled", config.ohhYeYeMusicEnabled);
        config.treasureSenseXrayEnabled = parseBool(values, "treasureSenseXrayEnabled", config.treasureSenseXrayEnabled);
        config.sanitize();
        return config;
    }

    public static EnhancedConfigData loadOrCreate(Path path, BiConsumer<String, Throwable> warn) {
        EnhancedConfigData defaults = new EnhancedConfigData();
        try {
            if (!Files.notExists(path, LinkOption.NOFOLLOW_LINKS)) {
                return read(path);
            }
            defaults.write(path, false);
        } catch (IOException | IllegalArgumentException | SecurityException | UnsupportedOperationException error) {
            if (warn != null) {
                warn.accept("Failed to load or create " + path + "; using defaults", error);
            }
        }
        return defaults;
    }

    public static EnhancedConfigData reloadIfPresent(Path path, BiConsumer<String, Throwable> warn) {
        try {
            return Files.notExists(path, LinkOption.NOFOLLOW_LINKS) ? null : read(path);
        } catch (IOException | IllegalArgumentException | SecurityException | UnsupportedOperationException error) {
            if (warn != null) {
                warn.accept("Failed to reload " + path + "; retaining current options", error);
            }
            return null;
        }
    }

    private static EnhancedConfigData read(Path path) throws IOException {
        if (!Files.isRegularFile(path, LinkOption.NOFOLLOW_LINKS)) {
            throw new IOException("Not a regular config file: " + path);
        }
        try (var input = Files.newInputStream(path, LinkOption.NOFOLLOW_LINKS)) {
            byte[] bytes = input.readNBytes(MAX_BYTES + 1);
            if (bytes.length > MAX_BYTES) {
                throw new IOException("Config exceeds " + MAX_BYTES + " bytes");
            }
            return fromJson(StandardCharsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(bytes)).toString());
        }
    }

    public void save(Path path, BiConsumer<String, Throwable> warn) {
        try {
            write(path, true);
        } catch (IOException | SecurityException | UnsupportedOperationException error) {
            if (warn != null) {
                warn.accept("Failed to write " + path, error);
            }
        }
    }

    private void write(Path path, boolean replace) throws IOException {
        Path parent = path.toAbsolutePath().getParent();
        if (parent == null || (!Files.notExists(path, LinkOption.NOFOLLOW_LINKS)
                && !Files.isRegularFile(path, LinkOption.NOFOLLOW_LINKS))) {
            throw new IOException("Invalid config destination: " + path);
        }
        Files.createDirectories(parent);
        Path temp = Files.createTempFile(parent, FILE_NAME, ".tmp");
        try {
            Files.writeString(temp, toJson(), StandardCharsets.UTF_8);
            if (!replace) {
                // ATOMIC_MOVE may replace a file created concurrently even without REPLACE_EXISTING.
                Files.move(temp, path);
            } else {
                try {
                    Files.move(temp, path, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
                } catch (AtomicMoveNotSupportedException unsupported) {
                    Files.move(temp, path, StandardCopyOption.REPLACE_EXISTING);
                }
            }
        } finally {
            Files.deleteIfExists(temp);
        }
    }

    private static boolean parseBool(Map<String, String> values, String key, boolean fallback) {
        return switch (values.get(key)) {
            case null -> fallback;
            case "true" -> true;
            case "false" -> false;
            default -> throw new IllegalArgumentException("Expected boolean for " + key);
        };
    }

    private static int parseInt(Map<String, String> values, String key, int fallback) {
        String raw = values.get(key);
        return raw == null ? fallback : Integer.parseInt(raw);
    }

    private static float parseFloat(Map<String, String> values, String key, float fallback) {
        String raw = values.get(key);
        if (raw == null) {
            return fallback;
        }
        float value = Float.parseFloat(raw);
        if (!Float.isFinite(value)) {
            throw new IllegalArgumentException("Expected finite number for " + key);
        }
        return value;
    }
}
