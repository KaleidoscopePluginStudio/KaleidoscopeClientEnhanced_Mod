package ict.minesunshineone.kaleido.enhanced;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import me.shedaniel.math.Point;
import me.shedaniel.math.Rectangle;
import me.shedaniel.rei.api.client.gui.Renderer;
import me.shedaniel.rei.api.client.gui.widgets.Widget;
import me.shedaniel.rei.api.client.gui.widgets.Widgets;
import me.shedaniel.rei.api.client.registry.category.CategoryRegistry;
import me.shedaniel.rei.api.client.registry.display.DisplayCategory;
import me.shedaniel.rei.api.client.registry.display.DisplayRegistry;
import me.shedaniel.rei.api.client.registry.display.DynamicDisplayGenerator;
import me.shedaniel.rei.api.client.registry.entry.EntryRegistry;
import me.shedaniel.rei.api.client.view.ViewSearchBuilder;
import me.shedaniel.rei.api.common.category.CategoryIdentifier;
import me.shedaniel.rei.api.common.entry.EntryIngredient;
import me.shedaniel.rei.api.common.entry.EntryStack;
import me.shedaniel.rei.api.common.util.EntryIngredients;
import me.shedaniel.rei.api.common.entry.type.VanillaEntryTypes;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** Dynamic REI searches reference the current publication, not a duplicate registry of stale recipes. */
public final class ReiIntegration implements ReiClientBase {
    private static final CategoryIdentifier<Page> TYPE = CategoryIdentifier.of("ict_kaleidoscope", "station");
    private static volatile ViewerItems<EntryStack<?>> inventory;

    static { ClientGuide.subscribe(ReiIntegration::changed); }

    @Override public void registerCategories(CategoryRegistry categories) { categories.add(new Category()); }
    @Override public void registerDisplays(DisplayRegistry displays) { displays.registerDisplayGenerator(TYPE, new Search()); }
    @Override public void registerEntries(EntryRegistry entries) {
        if (inventory != null) ClientGuide.detach(inventory);
        var next = new ViewerItems<EntryStack<?>>(stack -> EntryStack.of(VanillaEntryTypes.ITEM, stack), () -> {
            var present = new HashSet<String>();
            entries.getEntryStacks().forEach(entry -> {
                if (entry.getValue() instanceof ItemStack stack) present.add(ClientGuide.customId(stack));
            });
            return present;
        }, entries::addEntries, removed -> {
            Set<EntryStack<?>> ours = Collections.newSetFromMap(new IdentityHashMap<>());
            ours.addAll(removed);
            entries.removeEntryIf(ours::contains);
        });
        inventory = next;
        ClientGuide.attach(next);
        next.reconcile(ClientGuide.current());
    }

    private static void changed() {
        if (!Minecraft.getInstance().isSameThread()) { Minecraft.getInstance().execute(ReiIntegration::changed); return; }
        var entries = inventory;
        if (entries != null) entries.reconcile(ClientGuide.current());
    }

    private static final class Search implements DynamicDisplayGenerator<Page> {
        @Override public Optional<List<Page>> getRecipeFor(EntryStack<?> stack) { return lookup(stack, true); }
        @Override public Optional<List<Page>> getUsageFor(EntryStack<?> stack) { return lookup(stack, false); }
        @Override public Optional<List<Page>> generate(ViewSearchBuilder builder) {
            if (!builder.getRecipesFor().isEmpty() || !builder.getUsagesFor().isEmpty() || !builder.getCategories().contains(TYPE)) return Optional.empty();
            var current = ClientGuide.current();
            return pages(current, current.recipes());
        }
        private static Optional<List<Page>> lookup(EntryStack<?> stack, boolean output) {
            var current = ClientGuide.current();
            return pages(current, current.lookup(stack.getValue(), output));
        }
        private static Optional<List<Page>> pages(ClientGuide.Snapshot current, List<ClientGuide.Display> matches) {
            return matches.isEmpty() ? Optional.empty() : Optional.of(matches.stream().map(d -> new Page(current, d)).toList());
        }
    }

    private static final class Page implements ReiDisplayBase {
        private final ClientGuide.Snapshot guide;
        private final ClientGuide.Display display;
        private volatile List<GuideLayout.Cell> layout;

        Page(ClientGuide.Snapshot guide, ClientGuide.Display display) {
            this.guide = guide;
            this.display = display;
        }

        private List<GuideLayout.Cell> cells() {
            var cached = layout;
            if (cached == null) layout = cached = List.copyOf(GuideLayout.cells(guide, display));
            return cached;
        }
        // Page identity is scoped to one publication. Never recursively hash all items and recipes.
        @Override public int hashCode() { return 31 * System.identityHashCode(guide) + display.hashCode(); }
        @Override public boolean equals(Object other) {
            return other instanceof Page page && page.guide == guide && page.display == display;
        }
        @Override public CategoryIdentifier<Page> getCategoryIdentifier() { return TYPE; }
        @Override public List<EntryIngredient> getInputEntries() { return slots(false); }
        @Override public List<EntryIngredient> getOutputEntries() { return slots(true); }
        private List<EntryIngredient> slots(boolean outputs) {
            return cells().stream().filter(c -> c.output() == outputs)
                    .map(cell -> EntryIngredients.ofItemStacks(cell.choices())).toList();
        }
    }

    private static final class Category implements DisplayCategory<Page> {
        @Override public CategoryIdentifier<Page> getCategoryIdentifier() { return TYPE; }
        @Override public Component getTitle() { return GuideLayout.label(); }
        @Override public Renderer getIcon() { return EntryStack.of(VanillaEntryTypes.ITEM, new ItemStack(Items.KNOWLEDGE_BOOK)); }
        @Override public int getDisplayHeight() { return GuideLayout.HEIGHT + 8; }
        @Override public int getDisplayWidth(Page page) { return GuideLayout.WIDTH + 8; }
        @Override public List<Widget> setupDisplay(Page page, Rectangle bounds) {
            int x = (int) bounds.getCenterX() - GuideLayout.WIDTH / 2, y = (int) bounds.getY() + 4;
            List<Widget> result = new ArrayList<>();
            result.add(Widgets.createRecipeBase(bounds));
            result.add(Widgets.createLabel(new Point(x + 23, y + 6), Component.literal(GuideLayout.heading(page.display))).noShadow().leftAligned().color(0xff333333, 0xffdddddd));
            result.add(Widgets.createArrow(new Point(x + 87, y + 42)));
            result.add(Widgets.createLabel(new Point(x + 3, y + 84), Component.literal(GuideLayout.footer(page.display))).noShadow().leftAligned().color(0xff444444, 0xffdddddd));
            for (var cell : page.cells()) {
                var slot = Widgets.createSlot(new Point(x + cell.x(), y + cell.y()));
                for (var stack : cell.choices()) {
                    var entry = EntryStack.of(VanillaEntryTypes.ITEM, stack);
                    if (!cell.hints().isEmpty()) entry.tooltip(cell.hints());
                    slot.entry(entry);
                }
                result.add(cell.output() ? slot.markOutput() : slot.markInput());
            }
            return result;
        }
    }
}
