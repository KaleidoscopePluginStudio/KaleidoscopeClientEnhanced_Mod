package ict.minesunshineone.kaleido.enhanced;

import java.util.Optional;
import me.shedaniel.rei.api.common.display.Display;
import net.minecraft.resources.Identifier;

interface ReiLocation extends Display {
    @Override default Optional<Identifier> getDisplayLocation() { return Optional.empty(); }
}
