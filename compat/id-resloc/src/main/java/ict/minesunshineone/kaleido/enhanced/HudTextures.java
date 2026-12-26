package ict.minesunshineone.kaleido.enhanced;

import com.mojang.blaze3d.platform.NativeImage;
import ict.minesunshineone.kaleido.enhanced.wire.EnhancedEffectNames;
import ict.minesunshineone.kaleido.enhanced.wire.HudLookupCache;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;

import java.io.InputStream;
import java.util.Optional;

/** Client-thread only resource probe & dimension cache (MC 1.21.1-1.21.10). */
public final class HudTextures {
    public record Dimensions(int width, int height) { }

    private static final HudLookupCache<ResourceLocation, Boolean> PRESENT = new HudLookupCache<>(64);
    private static final HudLookupCache<String, ResourceLocation> EFFECTS = new HudLookupCache<>(512);
    private static final HudLookupCache<ResourceLocation, Dimensions> SIZES = new HudLookupCache<>(32);
    private static final HudLookupCache<String, ResourceLocation> NAMED = new HudLookupCache<>(64);
    private static ResourceManager manager;

    private HudTextures() { }

    public static void invalidate() {
        manager = null;
        PRESENT.clear();
        EFFECTS.clear();
        SIZES.clear();
    }

    private static void use(Minecraft mc) {
        ResourceManager current = mc.getResourceManager();
        if (manager != current) {
            invalidate();
            manager = current;
        }
    }

    public static ResourceLocation of(String namespace, String path) {
        String key = namespace + ":" + path;
        return NAMED.get(key, ignored -> ResourceLocation.fromNamespaceAndPath(namespace, path));
    }

    public static boolean present(Minecraft mc, ResourceLocation texture) {
        use(mc);
        return Boolean.TRUE.equals(PRESENT.get(texture, HudTextures::exists));
    }

    public static boolean presentTexture(Minecraft mc, Object texture) {
        return texture instanceof ResourceLocation id && present(mc, id);
    }

    public static boolean present(Minecraft mc, String namespace, String path) {
        return present(mc, of(namespace, path));
    }

    public static ResourceLocation effect(Minecraft mc, ResourceLocation id) {
        return effect(mc, id.getNamespace(), id.getPath());
    }

    public static ResourceLocation effect(Minecraft mc, String namespace, String path) {
        return effect(mc, namespace + ":" + path, namespace, path);
    }

    public static ResourceLocation effect(Minecraft mc, String key, String namespace, String path) {
        use(mc);
        return EFFECTS.get(key, ignored -> findEffect(namespace, path));
    }

    public static ResourceLocation parseSpriteTexture(String spriteId) {
        ResourceLocation parsed = ResourceLocation.tryParse(spriteId);
        if (parsed == null) {
            return null;
        }
        String path = parsed.getPath();
        if (!path.startsWith("textures/")) {
            path = "textures/" + path;
        }
        if (!path.endsWith(".png")) {
            path = path + ".png";
        }
        return ResourceLocation.fromNamespaceAndPath(parsed.getNamespace(), path);
    }

    public static Dimensions dimensions(Minecraft mc, ResourceLocation texture) {
        use(mc);
        return SIZES.get(texture, HudTextures::probeDimensions);
    }

    private static boolean exists(ResourceLocation texture) {
        return manager.getResource(texture).isPresent();
    }

    private static ResourceLocation findEffect(String namespace, String effectPath) {
        String path = "textures/mob_effect/" + effectPath + ".png";
        ResourceLocation primary = ResourceLocation.fromNamespaceAndPath(namespace, path);
        if (exists(primary)) {
            return primary;
        }
        String alias = EnhancedEffectNames.aliasNamespace(namespace);
        if (alias == null) {
            return null;
        }
        ResourceLocation alternate = ResourceLocation.fromNamespaceAndPath(alias, path);
        return exists(alternate) ? alternate : null;
    }

    private static Dimensions probeDimensions(ResourceLocation texture) {
        Optional<Resource> res = manager.getResource(texture);
        if (res.isEmpty()) {
            return null;
        }
        try (InputStream in = res.get().open(); NativeImage img = NativeImage.read(in)) {
            return new Dimensions(img.getWidth(), img.getHeight());
        } catch (Exception ignored) {
            return null;
        }
    }
}
