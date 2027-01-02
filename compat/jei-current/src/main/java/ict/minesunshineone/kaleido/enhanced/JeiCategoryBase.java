package ict.minesunshineone.kaleido.enhanced;

import mezz.jei.api.recipe.RecipeIngredientRole;
import mezz.jei.api.recipe.types.IRecipeType;

interface JeiCategoryBase extends JeiDrawing {
    RecipeIngredientRole STATION = RecipeIngredientRole.CRAFTING_STATION;
    IRecipeType<ClientGuide.Display> TYPE = IRecipeType.create("ict_kaleidoscope", "station", ClientGuide.Display.class);
    @Override default IRecipeType<ClientGuide.Display> getRecipeType() { return TYPE; }
}
