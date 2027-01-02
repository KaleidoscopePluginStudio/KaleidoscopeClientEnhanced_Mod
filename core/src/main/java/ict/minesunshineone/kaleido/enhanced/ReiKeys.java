package ict.minesunshineone.kaleido.enhanced;

import me.shedaniel.rei.api.common.entry.comparison.ItemComparatorRegistry;

/** Add a comparator instead of replacing the carrier's existing item comparator. */
final class ReiKeys {
    private ReiKeys() { }
    static void register(ItemComparatorRegistry registry) {
        registry.registerGlobal((context, stack) -> {
            String id = ClientGuide.customId(stack);
            if (id.isEmpty()) return 0L;
            long hash = 1;
            for (int i = 0; i < id.length(); i++) hash = 131 * hash + id.charAt(i);
            return hash;
        });
    }
}
