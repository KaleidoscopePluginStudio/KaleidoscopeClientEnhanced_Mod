package ict.minesunshineone.kaleido.enhanced;

import java.util.HashSet;
import java.util.List;
import mezz.jei.api.JeiPlugin;
import mezz.jei.api.ingredients.ITypedIngredient;
import mezz.jei.api.recipe.advanced.ISimpleRecipeManagerPlugin;
import mezz.jei.api.registration.IAdvancedRegistration;
import mezz.jei.api.constants.VanillaTypes;
import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.gui.drawable.IDrawable;
import mezz.jei.api.recipe.IFocusGroup;
import mezz.jei.api.recipe.RecipeIngredientRole;
import mezz.jei.api.registration.IRecipeCategoryRegistration;
import mezz.jei.api.runtime.IJeiRuntime;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** Optional JEI client entry. Never hide or unregister another plugin's ingredients or recipes. */
@JeiPlugin
public final class JeiIntegration implements JeiEntry {
    private final Runnable listener = this::refresh;
    private IJeiRuntime runtime;
    private ClientGuide.Snapshot indexed;
    private ViewerItems<ItemStack> inventory;

    @Override public void registerAdvanced(IAdvancedRegistration registration) {
        // JEI retains hidden recipes for the entire runtime. A live source lets permission changes,
        // server switches and edited stations take effect without accumulating hidden recipe objects.
        registration.addTypedRecipeManagerPlugin(JeiCategoryBase.TYPE, new Search());
    }

    private static final class Search implements ISimpleRecipeManagerPlugin<ClientGuide.Display> {
        @Override public boolean isHandledInput(ITypedIngredient<?> item) { return !getRecipesForInput(item).isEmpty(); }
        @Override public boolean isHandledOutput(ITypedIngredient<?> item) { return !getRecipesForOutput(item).isEmpty(); }
        @Override public List<ClientGuide.Display> getRecipesForInput(ITypedIngredient<?> item) {
            return ClientGuide.current().lookup(item.getIngredient(), false);
        }
        @Override public List<ClientGuide.Display> getRecipesForOutput(ITypedIngredient<?> item) {
            return ClientGuide.current().lookup(item.getIngredient(), true);
        }
        @Override public List<ClientGuide.Display> getAllRecipes() { return ClientGuide.current().recipes(); }
    }

    @Override public void registerCategories(IRecipeCategoryRegistration registrar) {
        var gui = registrar.getJeiHelpers().getGuiHelper();
        registrar.addRecipeCategories(new Category(gui.createDrawableItemLike(Items.KNOWLEDGE_BOOK), gui.getRecipeArrow()));
    }

    @Override public void onRuntimeAvailable(IJeiRuntime runtime) {
        onRuntimeUnavailable();
        this.runtime = runtime;
        var manager = runtime.getIngredientManager();
        inventory = new ViewerItems<>(stack -> stack, () -> {
            var ids = new HashSet<String>();
            for (var item : manager.getAllIngredients(VanillaTypes.ITEM_STACK)) {
                String id = ClientGuide.customId(item);
                if (!id.isEmpty()) ids.add(id);
            }
            return ids;
        }, items -> manager.addIngredientsAtRuntime(VanillaTypes.ITEM_STACK, items),
                items -> manager.removeIngredientsAtRuntime(VanillaTypes.ITEM_STACK, items));
        ClientGuide.attach(inventory);
        ClientGuide.subscribe(listener);
        refresh();
    }

    @Override public void onRuntimeUnavailable() {
        ClientGuide.unsubscribe(listener);
        runtime = null;
        indexed = null;
        if (inventory != null) ClientGuide.detach(inventory);
        inventory = null;
    }

    private void refresh() {
        if (!Minecraft.getInstance().isSameThread()) { Minecraft.getInstance().execute(listener); return; }
        var guide = ClientGuide.current();
        if (runtime == null || guide == indexed) return;
        inventory.reconcile(guide);
        var book = runtime.getRecipeManager();
        if (guide.recipes().isEmpty()) book.hideRecipeCategory(JeiCategoryBase.TYPE);
        else book.unhideRecipeCategory(JeiCategoryBase.TYPE);
        indexed = guide;
    }

    private record Category(IDrawable icon, IDrawable arrow) implements JeiCategoryBase {
        @Override public Component getTitle() { return GuideLayout.label(); }
        @Override public IDrawable getIcon() { return icon; }
        @Override public int getWidth() { return GuideLayout.WIDTH; }
        @Override public int getHeight() { return GuideLayout.HEIGHT; }

        @Override public void setRecipe(IRecipeLayoutBuilder layout, ClientGuide.Display entry, IFocusGroup focuses) {
            var cells = GuideLayout.cells(ClientGuide.current(), entry);
            boolean single = cells.stream().filter(GuideLayout.Cell::output).count() == 1;
            for (var cell : cells) {
                var role = cell.output() ? RecipeIngredientRole.OUTPUT : cell.catalyst() ? JeiCategoryBase.STATION : RecipeIngredientRole.INPUT;
                var slot = layout.addSlot(role, cell.x(), cell.y());
                if (cell.output() && single) slot.setOutputSlotBackground();
                else slot.setStandardSlotBackground();
                slot.addItemStacks(cell.choices());
                if (!cell.hints().isEmpty()) slot.addRichTooltipCallback((view, tooltip) -> cell.hints().forEach(tooltip::add));
            }
            if (entry.station().id().equals("ce/shapeless")) layout.setShapeless(89, 22);
        }
    }
}
