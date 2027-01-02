package ict.minesunshineone.kaleido.enhanced;

import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.world.entity.Entity;

/** Uses the owning server region's CE-aware plant match and Trash Can seat visibility. */
public final class GrassClientPrediction {
    private GrassClientPrediction() { }

    public static boolean hidden(Entity actor) {
        if (TrashCanState.isSeatedInTrashCan(actor)) {
            return true;
        }
        return actor instanceof AbstractClientPlayer player && player.isAlive() && player.isShiftKeyDown()
                && UnifiedTrackedEffect.GRASS_STEALTH.active(actor, true);
    }
}
