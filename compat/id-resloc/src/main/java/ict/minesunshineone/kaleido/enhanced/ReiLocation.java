package ict.minesunshineone.kaleido.enhanced;

import java.util.Optional;
import me.shedaniel.rei.api.common.display.Display;
import net.minecraft.resources.ResourceLocation;

interface ReiLocation extends Display {
    @Override default Optional<ResourceLocation> getDisplayLocation() { return Optional.empty(); }
}
