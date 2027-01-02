package ict.minesunshineone.kaleido.enhanced;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

/** Per-open-screen search index; never inserts server entries into a global registry or saved hotbar. */
public final class CreativeGuide {
    private record Entry(String id, String namespace, String source, String text, ItemStack stack) { }
    private final List<Entry> entries = new ArrayList<>();
    private final List<String> groups = new ArrayList<>();
    private ClientGuide.Snapshot indexed;
    private Language language;

    public boolean refresh() {
        var catalog = EnhancedConfig.get().creativeCatalogEnabled ? ClientGuide.current() : null;
        if (catalog == indexed && language == Language.getInstance()) return false;
        indexed = catalog;
        language = Language.getInstance();
        entries.clear();
        groups.clear();
        if (catalog == null) return true;
        Set<String> names = new LinkedHashSet<>();
        catalog.items().forEach((id, stack) -> {
            // Never hand a display-only fallback (or a spoofed carrier) to creative click handling.
            if (!id.equals(ClientGuide.customId(stack))) return;
            String namespace = id.substring(0, id.indexOf(':'));
            String source = catalog.sources().getOrDefault(namespace, namespace).strip();
            if (source.isBlank() || source.contains(" ") || source.length() > 40) source = namespace;
            names.add(source);
            String text = (id + " " + source + " " + stack.getHoverName().getString()).toLowerCase(Locale.ROOT);
            entries.add(new Entry(id, namespace, source.toLowerCase(Locale.ROOT), text, stack));
        });
        groups.addAll(names);
        return true;
    }

    public boolean available() { return !entries.isEmpty(); }

    public String next(String query) {
        String group = query.startsWith("@") ? query.substring(1).split(" ", 2)[0] : "";
        int idx = groups.indexOf(group) + 1;
        return idx >= groups.size() ? "" : "@" + groups.get(idx) + " ";
    }

    public Component nextLabel(String query) {
        String next = next(query);
        return Component.translatable("kaleidoscope.guide.next", next.isEmpty()
                ? Component.translatable("kaleidoscope.guide.all") : Component.literal(next.substring(1).strip()));
    }

    public void append(List<ItemStack> results, String query) {
        if (entries.isEmpty() || query.startsWith("#")) return;
        String filter = query.strip().toLowerCase(Locale.ROOT), group = "";
        if (filter.startsWith("@")) {
            String[] parts = filter.substring(1).split(" ", 2);
            group = parts[0];
            filter = parts.length == 1 ? "" : parts[1].strip();
        }
        Set<String> seen = new HashSet<>();
        for (var result : results) {
            String id = ClientGuide.customId(result);
            if (!id.isEmpty()) seen.add(id);
        }
        for (var entry : entries) {
            if (!group.isEmpty() && !entry.namespace.equals(group) && !entry.source.equals(group)) continue;
            if (entry.text.contains(filter) && seen.add(entry.id)) results.add(entry.stack.copy());
        }
    }
}
