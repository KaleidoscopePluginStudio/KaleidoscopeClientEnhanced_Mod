package ict.minesunshineone.kaleido.enhanced;

import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;

/** Shared state for Cookery Trash Can seat effect (ict_kaleidoscope:trash_can_seat/v1). */
public final class TrashCanState {
    private static final String PATH = "textures/gui/trash_can_overlay.png";
    private static final Object PRIMARY_TEXTURE = HudTextures.of("kaleidoscope_cookery", PATH);
    private static final Object ALIAS_TEXTURE = HudTextures.of("kaleidoscopecookery", PATH);

    private TrashCanState() { }

    public static boolean isSeatedInTrashCan(Entity entity) {
        return entity != null && UnifiedTrackedEffect.TRASH_CAN_SEAT.active(entity);
    }

    public static boolean isLocalFirstPersonSeated() {
        Minecraft mc = Minecraft.getInstance();
        return mc.player != null
                && mc.options.getCameraType().isFirstPerson()
                && UnifiedTrackedEffect.TRASH_CAN_SEAT.active(mc.player);
    }

    public static Object activeTexture(Minecraft mc) {
        if (!isLocalFirstPersonSeated()) {
            return null;
        }
        if (HudTextures.presentTexture(mc, PRIMARY_TEXTURE)) {
            return PRIMARY_TEXTURE;
        }
        if (HudTextures.presentTexture(mc, ALIAS_TEXTURE)) {
            return ALIAS_TEXTURE;
        }
        return null;
    }
}
