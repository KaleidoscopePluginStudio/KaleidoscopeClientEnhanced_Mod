package ict.minesunshineone.kaleido.enhanced;

import ict.minesunshineone.kaleido.enhanced.wire.GuideWire;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.lang.ref.WeakReference;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.NbtOps;
import net.minecraft.network.protocol.common.ServerboundCustomPayloadPacket;
import net.minecraft.network.protocol.common.custom.DiscardedPayload;
import net.minecraft.world.item.ItemStack;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Client-only catalog. No registry writes. A commit becomes visible to all viewers at once. */
public final class ClientGuide {
    private static final Logger LOG = LoggerFactory.getLogger("KaleidoscopeClientEnhanced/Guide");
    private static final List<Runnable> LISTENERS = new CopyOnWriteArrayList<>();
    private static final List<ViewerItems<?>> VIEWERS = new CopyOnWriteArrayList<>();
    private static final Snapshot EMPTY = new Snapshot(Map.of(), Map.of(), List.of(), BridgeCatalog.EMPTY);
    private static volatile Snapshot current = EMPTY;
    private static ClientGuide session;
    private final WeakReference<ClientPacketListener> owner;
    private final GuideWire.Receiver receiver = new GuideWire.Receiver();
    private Map<String, Part> ready = Map.of();
    private Map<String, GuideWire.Blob> pending;
    private boolean decoding;
    private Assembly assembly;
    private boolean warned;
    private BridgeCatalog incomingBridge;

    public record Display(String namespace, GuideWire.Group station, GuideWire.Recipe recipe) {
        // A station contains every recipe in it. Viewer hash tables must not walk the entire station per entry.
        @Override public int hashCode() {
            return (namespace.hashCode() * 31 + station.id().hashCode()) * 31 + recipe.id().hashCode();
        }
    }

    /** Shared recipe/usage index. Built once per atomic commit, independent of installed viewers. */
    public static final class Snapshot {
        private final Map<String, ItemStack> items;
        private final Map<String, String> sources;
        private final Map<String, ItemStack> vanilla = new ConcurrentHashMap<>();
        private final List<Display> allRecipes;
        private final List<Display> recipes;
        private final BridgeCatalog bridge;
        private final Map<String, List<Display>> inputs = new HashMap<>(), outputs = new HashMap<>();

        private Snapshot(Map<String, ItemStack> items, Map<String, String> sources, List<Display> allRecipes, BridgeCatalog bridge) {
            this.items = items;
            this.sources = sources;
            this.allRecipes = allRecipes;
            this.bridge = bridge;
            this.recipes = bridge == BridgeCatalog.EMPTY ? allRecipes : allRecipes.stream().filter(d -> !bridge.covers(d)).toList();
            for (var entry : recipes) {
                put(inputs, entry.station().icon(), entry);
                for (var slot : entry.recipe().slots()) for (String key : slot.choices()) {
                    put(slot.output() ? outputs : inputs, key, entry);
                }
            }
            inputs.replaceAll((id, list) -> List.copyOf(list));
            outputs.replaceAll((id, list) -> List.copyOf(list));
        }

        private static void put(Map<String, List<Display>> map, String id, Display entry) {
            var list = map.computeIfAbsent(id, k -> new ArrayList<>());
            if (list.isEmpty() || list.getLast() != entry) list.add(entry);
        }

        public Map<String, ItemStack> items() { return items; }
        public Map<String, String> sources() { return sources; }
        public List<Display> recipes() { return recipes; }
        boolean delegated(String id) { return bridge.claims().contains(id); }

        public List<Display> lookup(Object value, boolean result) {
            if (!(value instanceof ItemStack stack) || stack.isEmpty()) return List.of();
            String id = customId(stack);
            if (id.isEmpty()) id = net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(stack.getItem()).toString();
            return (result ? outputs : inputs).getOrDefault(id, List.of());
        }

        public ItemStack stack(String id) {
            ItemStack item = items.get(id);
            if (item != null) return bridge.representation(id, item);
            if (!id.startsWith("minecraft:")) return ItemStack.EMPTY;
            // The returned stack is a template. Only place a copy into a mutable slot.
            return vanilla.computeIfAbsent(id, ClientIds::vanillaItem);
        }

        public String source(String id) {
            int separator = id.indexOf(':');
            return separator < 0 ? null : sources.get(id.substring(0, separator));
        }
    }

    public static Snapshot current() { return current; }
    public static void subscribe(Runnable update) { LISTENERS.add(update); }
    public static void unsubscribe(Runnable update) { LISTENERS.remove(update); }

    static void attach(ViewerItems<?> viewer) { VIEWERS.add(viewer); }
    static void detach(ViewerItems<?> viewer) { VIEWERS.remove(viewer); }

    public static String customId(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return "";
        if (BridgeCatalog.INSTALLED) {
            String id = current.bridge.registeredId(stack.getItem());
            if (!id.isEmpty()) return id;
        }
        return tagId(stack);
    }

    static String tagId(ItemStack stack) {
        var data = stack.get(DataComponents.CUSTOM_DATA);
        if (data == null) return "";
        var tag = McCompat.customDataTag(data);
        if (BridgeCatalog.INSTALLED) {
            String peer = McCompat.getString(tag, "cebridge:id");
            if (peer != null && !peer.isBlank()) return peer;
        }
        String id = McCompat.getString(tag, "craftengine:id");
        return id == null ? "" : id;
    }

    public static void beforeBridgeUpdate() {
        ClientGuide active = session;
        if (active == null || !BridgeCatalog.INSTALLED || !Minecraft.getInstance().isSameThread()) return;
        active.incomingBridge = BridgeCatalog.read();
        for (var viewer : VIEWERS) {
            try { viewer.release(active.incomingBridge.claims()); }
            catch (RuntimeException | LinkageError failure) { LOG.warn("Viewer handoff failed", failure); }
        }
    }

    public static void afterBridgeUpdate() {
        ClientGuide active = session;
        if (active == null || active.incomingBridge == null || !Minecraft.getInstance().isSameThread()) return;
        var bridge = active.incomingBridge;
        active.incomingBridge = null;
        if (current != EMPTY && (bridge != BridgeCatalog.EMPTY || current.bridge != BridgeCatalog.EMPTY)) {
            publish(new Snapshot(current.items, current.sources, current.allRecipes, bridge));
        }
    }

    public static String itemSource(ItemStack stack) {
        String id = customId(stack);
        return id.isEmpty() ? null : current.source(id);
    }

    private ClientGuide(ClientPacketListener listener) { owner = new WeakReference<>(listener); }

    static void offer(ClientPacketListener listener, byte[] bytes) {
        if (!EnhancedHandshake.isConnected(listener) || bytes == null || bytes.length != 0 || !EnhancedConfig.get().catalogEnabled) return;
        if (session != null && session.owner.get() == listener) return;
        session = new ClientGuide(listener);
        listener.send(new ServerboundCustomPayloadPacket(new DiscardedPayload(EnhancedPayloads.CATALOG_OFFER.id())));
    }

    static void clear(ClientPacketListener listener) {
        if (session == null || listener != null && session.owner.get() != listener) return;
        session = null;
        if (current != EMPTY) publish(EMPTY);
    }

    static void receive(ClientPacketListener listener, byte[] data) {
        ClientGuide active = session;
        if (active == null || listener != active.owner.get() || !EnhancedHandshake.isConnected(listener)) return;
        try {
            var next = active.receiver.receive(data);
            if (next != null) {
                active.pending = next;
                active.assembly = null;
                active.start();
            }
        } catch (IOException failure) {
            active.warn(failure);
        }
    }

    private void warn(Throwable failure) {
        if (!warned) LOG.warn("Rejected invalid guide data", failure);
        warned = true;
    }

    // Keep one worker and only the latest pending commit. Never inflate or read registry data on Netty.
    private void start() {
        if (decoding || pending == null) return;
        decoding = true;
        var input = pending;
        pending = null;
        var previous = ready;
        CompletableFuture.supplyAsync(() -> {
            var parts = new TreeMap<String, Part>();
            try {
                int items = 0, recipes = 0;
                for (var entry : input.entrySet()) {
                    Part part = previous.get(entry.getKey());
                    if (part == null || part.blob != entry.getValue()) {
                        part = new Part(entry.getValue(), GuideWire.decode(entry.getKey(), entry.getValue()));
                    }
                    items += part.data.icons().size();
                    for (var group : part.data.groups()) recipes += group.recipes().size();
                    if (items > 32_768 || recipes > 65_536) throw new IOException("Guide too large");
                    parts.put(entry.getKey(), part);
                }
            } catch (IOException failure) {
                throw new java.util.concurrent.CompletionException(failure);
            }
            return parts;
        }).whenComplete((parts, failure) -> Minecraft.getInstance().execute(() -> {
            if (session != this) return;
            decoding = false;
            if (failure != null) warn(failure);
            else if (pending == null) assembly = new Assembly(parts);
            start();
        }));
    }

    static void tick(ClientPacketListener listener) {
        ClientGuide active = session;
        if (active == null || active.owner.get() != listener) return;
        if (!EnhancedConfig.get().catalogEnabled) { clear(listener); return; }
        if (active.assembly == null || Minecraft.getInstance().level == null) return;
        Assembly build = active.assembly;
        if (!build.step(listener)) return;
        active.assembly = null;
        active.ready = build.parts;
        publish(build.snapshot());
    }

    private static void publish(Snapshot next) {
        current = next;
        LOG.info("Guide ready: {} items, {} recipes, {} sources", next.items.size(), next.recipes.size(), next.sources.size());
        for (Runnable update : LISTENERS) {
            try { update.run(); }
            catch (RuntimeException | LinkageError failure) { LOG.warn("Viewer refresh failed", failure); }
        }
    }

    private static final class Part {
        final GuideWire.Blob blob;
        final GuideWire.Section data;
        final Map<String, ItemStack> items = new LinkedHashMap<>();
        Part(GuideWire.Blob blob, GuideWire.Section data) { this.blob = blob; this.data = data; }
    }

    private static final class Assembly {
        final Map<String, Part> parts;
        final ArrayDeque<Part> queued = new ArrayDeque<>();
        int index;
        int fallbacks;

        Assembly(Map<String, Part> parts) {
            this.parts = parts;
            for (Part part : parts.values()) if (part.items.isEmpty() && !part.data.icons().isEmpty()) queued.add(part);
        }

        boolean step(ClientPacketListener listener) {
            long start = System.nanoTime();
            for (int i = 0; i < 64 && !queued.isEmpty(); i++) {
                Part part = queued.getFirst();
                var item = part.data.icons().get(index++);
                ItemStack stack = decode(listener, item);
                if (stack.isEmpty()) {
                    stack = McCompat.buildBlockHudItemStack(item.view());
                    if (!item.view().label().isEmpty()) stack.set(DataComponents.ITEM_NAME, HudTextResolver.resolve(item.view().label()));
                    fallbacks++;
                }
                part.items.put(item.id(), stack);
                if (index == part.data.icons().size()) { queued.removeFirst(); index = 0; }
                if (System.nanoTime() - start > 2_000_000L) break;
            }
            return queued.isEmpty();
        }

        Snapshot snapshot() {
            Map<String, ItemStack> items = new LinkedHashMap<>();
            Map<String, String> sources = new HashMap<>();
            List<Display> recipes = new ArrayList<>();
            for (Part part : parts.values()) {
                items.putAll(part.items);
                var section = part.data;
                sources.put(section.namespace(), section.title());
                for (var group : section.groups()) for (var recipe : group.recipes()) {
                    recipes.add(new Display(section.namespace(), group, recipe));
                }
            }
            if (fallbacks > 0) LOG.info("Using portable guide models for {} incompatible stacks", fallbacks);
            return new Snapshot(java.util.Collections.unmodifiableMap(items), Map.copyOf(sources), List.copyOf(recipes), BridgeCatalog.read());
        }

        private static ItemStack decode(ClientPacketListener listener, GuideWire.Icon icon) {
            if (icon.stack().length == 0) return ItemStack.EMPTY;
            try {
                var nbt = NbtIo.readCompressed(new ByteArrayInputStream(icon.stack()), NbtAccounter.create(512 * 1024));
                var ops = listener.registryAccess().createSerializationContext(NbtOps.INSTANCE);
                return ItemStack.CODEC.parse(ops, nbt).result().orElse(ItemStack.EMPTY);
            } catch (IOException | RuntimeException incompatible) {
                return ItemStack.EMPTY;
            }
        }
    }
}
