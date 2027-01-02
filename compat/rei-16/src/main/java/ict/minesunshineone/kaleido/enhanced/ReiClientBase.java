package ict.minesunshineone.kaleido.enhanced;

import me.shedaniel.rei.api.client.plugins.REIClientPlugin;
import me.shedaniel.rei.api.common.entry.comparison.ItemComparatorRegistry;

interface ReiClientBase extends REIClientPlugin {
    @Override default void registerItemComparators(ItemComparatorRegistry registry) { ReiKeys.register(registry); }
}
