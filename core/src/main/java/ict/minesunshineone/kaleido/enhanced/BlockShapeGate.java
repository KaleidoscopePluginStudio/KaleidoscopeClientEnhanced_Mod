package ict.minesunshineone.kaleido.enhanced;

import net.minecraft.world.level.block.Block;

import java.util.Set;

/** Independent fast paths: a legacy carrier update must never disable leased positions, or vice versa. */
public final class BlockShapeGate {
    private static volatile boolean legacy;
    private static volatile boolean sections;
    private static volatile Set<Block> activeCarriers = Set.of();

    private BlockShapeGate() { }

    public static boolean hasSections() {
        return sections;
    }

    public static boolean hasCarrier(Block block) {
        return sections && activeCarriers.contains(block);
    }

    static void setSectionsActive(boolean active, Set<Block> carriers) {
        activeCarriers = active ? carriers : Set.of();
        sections = active;
    }

    static void setSectionsActive(boolean active) {
        if (!active) activeCarriers = Set.of();
        sections = active;
    }

    public static boolean hasLegacyShapes() {
        return legacy;
    }

    public static void update(int paintingMask, int glasswareCarrier) {
        legacy = paintingMask != 0 || glasswareCarrier != 0;
    }

    public static void reset() {
        legacy = false;
        sections = false;
        activeCarriers = Set.of();
    }
}
