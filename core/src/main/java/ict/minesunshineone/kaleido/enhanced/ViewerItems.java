package ict.minesunshineone.kaleido.enhanced;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Supplier;
import net.minecraft.world.item.ItemStack;

/** Per-viewer ledger. Recipe-only deltas and identical item sections cause no ingredient re-registration. */
final class ViewerItems<T> {
    private record Binding<T>(ItemStack source, T entry) { }
    private final Map<String, Binding<T>> owned = new HashMap<>();
    private final Function<ItemStack, T> create;
    private final Supplier<Set<String>> existing;
    private final Consumer<List<T>> add;
    private final Consumer<List<T>> remove;

    ViewerItems(Function<ItemStack, T> create, Supplier<Set<String>> existing, Consumer<List<T>> add, Consumer<List<T>> remove) {
        this.create = create;
        this.existing = existing;
        this.add = add;
        this.remove = remove;
    }

    synchronized void release(Set<String> ids) {
        if (owned.isEmpty() || ids.isEmpty()) return;
        List<T> old = new ArrayList<>();
        for (String id : ids) {
            var binding = owned.get(id);
            if (binding != null) old.add(binding.entry());
        }
        if (old.isEmpty()) return;
        remove.accept(old);
        ids.forEach(owned::remove);
    }

    synchronized void reconcile(ClientGuide.Snapshot guide) {
        Set<String> stale = new HashSet<>();
        owned.forEach((id, binding) -> {
            var next = guide.items().get(id);
            if (next == null || guide.delegated(id) || (next != binding.source() && !ItemStack.matches(next, binding.source()))) stale.add(id);
        });
        release(stale);
        if (guide.items().isEmpty()) return;
        Set<String> present = null;
        Map<String, Binding<T>> fresh = new HashMap<>();
        List<T> additions = new ArrayList<>();
        for (var pair : guide.items().entrySet()) {
            String id = pair.getKey();
            if (owned.containsKey(id) || guide.delegated(id) || !id.equals(ClientGuide.customId(pair.getValue()))) continue;
            if (present == null) present = existing.get();
            if (present.contains(id)) continue;
            T entry = create.apply(pair.getValue().copy());
            fresh.put(id, new Binding<>(pair.getValue(), entry));
            additions.add(entry);
        }
        if (!additions.isEmpty()) {
            add.accept(additions);
            owned.putAll(fresh);
        }
    }
}
