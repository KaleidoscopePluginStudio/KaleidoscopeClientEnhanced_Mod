package ict.minesunshineone.kaleido.enhanced;

import ict.minesunshineone.kaleido.enhanced.wire.EnhancedEffectNames;
import ict.minesunshineone.kaleido.enhanced.wire.HudLookupCache;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.ResourceManager;

/** Client-thread only resource probe cache (MC 1.21.11-26.3). */
public final class HudTextures {
    private static final HudLookupCache<Identifier, Boolean> PRESENT = new HudLookupCache<>(64);
    private static final HudLookupCache<String, Identifier> EFFECTS = new HudLookupCache<>(512);
    private static final HudLookupCache<String, Identifier> NAMED = new HudLookupCache<>(64);
    private static ResourceManager manager;

    private HudTextures() { }

    public static void invalidate() {
        manager = null;
        PRESENT.clear();
        EFFECTS.clear();
    }

    private static void use(Minecraft mc) {
        ResourceManager current = mc.getResourceManager();
        if (manager != current) {
            invalidate();
            manager = current;
        }
    }

    public static Identifier of(String namespace, String path) {
        String key = namespace + ":" + path;
        return NAMED.get(key, ignored -> Identifier.fromNamespaceAndPath(namespace, path));
    }

    public static boolean present(Minecraft mc, Identifier texture) {
        use(mc);
        return Boolean.TRUE.equals(PRESENT.get(texture, HudTextures::exists));
    }

    public static boolean presentTexture(Minecraft mc, Object texture) {
        return texture instanceof Identifier id && present(mc, id);
    }

    public static boolean present(Minecraft mc, String namespace, String path) {
        return present(mc, of(namespace, path));
    }

    public static Identifier effect(Minecraft mc, Identifier id) {
        return effect(mc, id.getNamespace(), id.getPath());
    }

    public static Identifier effect(Minecraft mc, String namespace, String path) {
        return effect(mc, namespace + ":" + path, namespace, path);
    }

    public static Identifier effect(Minecraft mc, String key, String namespace, String path) {
        use(mc);
        return EFFECTS.get(key, ignored -> findEffect(namespace, path));
    }

    public static Identifier parseSpriteTexture(String spriteId) {
        Identifier parsed = Identifier.tryParse(spriteId);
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
        return Identifier.fromNamespaceAndPath(parsed.getNamespace(), path);
    }

    private static boolean exists(Identifier texture) {
        return manager.getResource(texture).isPresent();
    }

    private static Identifier findEffect(String namespace, String effectPath) {
        String path = "textures/mob_effect/" + effectPath + ".png";
        Identifier primary = Identifier.fromNamespaceAndPath(namespace, path);
        if (exists(primary)) {
            return primary;
        }
        String alias = EnhancedEffectNames.aliasNamespace(namespace);
        if (alias == null) {
            return null;
        }
        Identifier alternate = Identifier.fromNamespaceAndPath(alias, path);
        return exists(alternate) ? alternate : null;
    }
}
