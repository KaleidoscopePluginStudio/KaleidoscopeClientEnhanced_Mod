package ict.minesunshineone.kaleido.enhanced;

import java.lang.reflect.Method;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import org.slf4j.LoggerFactory;

/** Optional interoperability with the public CE Bridge catalog. No dependency, registry mutation or polling. */
final class BridgeCatalog {
    static final BridgeCatalog EMPTY = new BridgeCatalog(Map.of(), Map.of(), Set.of());
    static final boolean INSTALLED = FabricLoader.getInstance().isModLoaded("cebridge");
    private static boolean warned;
    private final Map<String, ItemStack> items;
    private final Map<Item, String> registered;
    private final Set<RecipeKey> recipes;

    private record RecipeKey(String type, String id, String output) { }

    private BridgeCatalog(Map<String, ItemStack> items, Map<Item, String> registered, Set<RecipeKey> recipes) {
        this.items = items;
        this.registered = registered;
        this.recipes = recipes;
    }

    Set<String> claims() { return items.keySet(); }
    String registeredId(Item item) { return registered.getOrDefault(item, ""); }
    ItemStack representation(String id, ItemStack local) { return items.getOrDefault(id, local); }

    boolean covers(ClientGuide.Display display) {
        // Never hide a business station simply because a generic CE recipe has the same ID.
        String station = display.station().id();
        if (recipes.isEmpty() || !station.startsWith("ce/")) return false;
        String type = station.equals("ce/campfire_cooking") ? "campfire" : station.substring(3);
        for (var slot : display.recipe().slots()) {
            if (slot.role() == ict.minesunshineone.kaleido.enhanced.wire.GuideWire.OUTPUT) {
                return slot.choices().size() == 1 && recipes.contains(new RecipeKey(type, display.recipe().id(), slot.choices().getFirst()));
            }
        }
        return false;
    }

    // Access only public members and only on a completed catalog/event. Other versions fall back to our own guide.
    static BridgeCatalog read() {
        if (!INSTALLED) return EMPTY;
        try {
            Class<?> catalog = Class.forName("cc.cebridge.client.ClientCatalog");
            Object snapshot = catalog.getMethod("current").invoke(null);
            var raw = (Map<?, ?>) snapshot.getClass().getMethod("items").invoke(snapshot);
            var entries = (List<?>) snapshot.getClass().getMethod("recipes").invoke(snapshot);
            if (raw.isEmpty() && entries.isEmpty()) return EMPTY;
            Map<String, ItemStack> items = new HashMap<>();
            Map<Item, String> registered = new IdentityHashMap<>();
            for (var pair : raw.entrySet()) {
                if (!(pair.getKey() instanceof String key) || !(pair.getValue() instanceof ItemStack stack)
                        || stack.isEmpty() || key.startsWith("minecraft:")) continue;
                String nativeId = BuiltInRegistries.ITEM.getKey(stack.getItem()).toString();
                if (key.equals(nativeId)) registered.put(stack.getItem(), key);
                else if (!key.equals(ClientGuide.tagId(stack))) continue;
                items.put(key, stack);
            }
            Set<RecipeKey> recipes = new HashSet<>();
            if (!entries.isEmpty()) {
                Class<?> recipe = entries.getFirst().getClass();
                Method id = recipe.getMethod("id"), type = recipe.getMethod("type"), output = recipe.getMethod("output");
                for (Object entry : entries) {
                    if (!(output.invoke(entry) instanceof ItemStack stack) || stack.isEmpty()) continue;
                    String result = registered.getOrDefault(stack.getItem(), "");
                    if (result.isEmpty()) result = ClientGuide.tagId(stack);
                    if (result.isEmpty()) result = BuiltInRegistries.ITEM.getKey(stack.getItem()).toString();
                    recipes.add(new RecipeKey(type.invoke(entry).toString(), id.invoke(entry).toString(), result));
                }
            }
            return new BridgeCatalog(Map.copyOf(items), registered, Set.copyOf(recipes));
        } catch (ReflectiveOperationException | LinkageError | RuntimeException incompatible) {
            if (!warned) LoggerFactory.getLogger("KaleidoscopeClientEnhanced/Guide").warn(
                    "CE Bridge does not expose a compatible catalog; keeping local entries", incompatible);
            warned = true;
            return EMPTY;
        }
    }
}
