package ict.minesunshineone.kaleido.enhanced;

import me.shedaniel.rei.api.common.display.Display;
import me.shedaniel.rei.api.common.display.DisplaySerializer;

interface ReiDisplayBase extends ReiLocation {
    // This display is generated locally from a live session, never serialized to an REI server.
    @Override default DisplaySerializer<? extends Display> getSerializer() { return null; }
}
