package ict.minesunshineone.kaleido.enhanced;

import mezz.jei.api.recipe.RecipeIngredientRole;
import mezz.jei.api.recipe.RecipeType;

interface JeiCategoryBase extends JeiDrawing {
    RecipeIngredientRole STATION = RecipeIngredientRole.CATALYST;
    RecipeType<ClientGuide.Display> TYPE = RecipeType.create("ict_kaleidoscope", "station", ClientGuide.Display.class);
    @Override default RecipeType<ClientGuide.Display> getRecipeType() { return TYPE; }
}
