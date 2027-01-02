package ict.minesunshineone.kaleido.enhanced;

import mezz.jei.api.IModPlugin;
import net.minecraft.resources.Identifier;

interface JeiEntry extends IModPlugin {
    @Override default Identifier getPluginUid() { return ClientIds.of("ict_kaleidoscope", "guide"); }
}
