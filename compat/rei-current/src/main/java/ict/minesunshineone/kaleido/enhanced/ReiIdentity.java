package ict.minesunshineone.kaleido.enhanced;

import me.shedaniel.rei.api.common.entry.comparison.ItemComparatorRegistry;
import me.shedaniel.rei.api.common.plugins.REICommonPlugin;

public final class ReiIdentity implements REICommonPlugin {
    @Override public void registerItemComparators(ItemComparatorRegistry registry) { ReiKeys.register(registry); }
}
