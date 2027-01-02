package ict.minesunshineone.kaleido.enhanced;

import mezz.jei.api.IModPlugin;
import net.minecraft.resources.ResourceLocation;

interface JeiEntry extends IModPlugin {
    @Override default ResourceLocation getPluginUid() { return ClientIds.of("ict_kaleidoscope", "guide"); }
}
