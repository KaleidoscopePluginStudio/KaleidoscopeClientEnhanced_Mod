package ict.minesunshineone.kaleido.enhanced;

import mezz.jei.api.gui.ingredient.IRecipeSlotsView;
import mezz.jei.api.gui.drawable.IDrawable;
import mezz.jei.api.recipe.category.IRecipeCategory;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;

interface JeiDrawing extends IRecipeCategory<ClientGuide.Display> {
    IDrawable arrow();

    @Override default void draw(ClientGuide.Display entry, IRecipeSlotsView slots, GuiGraphicsExtractor graphics, double mouseX, double mouseY) {
        var font = Minecraft.getInstance().font;
        graphics.text(font, GuideLayout.heading(entry), 23, 6, 0xff333333, false);
        arrow().draw(graphics, 86, 51 - arrow().getHeight() / 2);
        graphics.text(font, GuideLayout.footer(entry), 3, 84, 0xff444444, false);
    }
}
