package ict.minesunshineone.kaleido.enhanced;

import it.unimi.dsi.fastutil.ints.IntList;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.protocol.common.ClientboundUpdateTagsPacket;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;

import java.util.Map;

/** Construct immutable protocol IDs without touching the render-thread texture caches. */
final class ClientIds {
    static final Identifier HARVEST_TOOL = Identifier.fromNamespaceAndPath("harvest", "classic.effective_tool");
    static final Identifier CROP_PROGRESS = Identifier.fromNamespaceAndPath("minecraft", "plant.crop_progress");

    private ClientIds() { }

    static ItemStack vanillaItem(String id) {
        var key = Identifier.tryParse(id);
        if (key == null || !BuiltInRegistries.ITEM.containsKey(key)) return ItemStack.EMPTY;
        return new ItemStack(BuiltInRegistries.ITEM.getOptional(key).orElseThrow());
    }

    static Identifier of(String namespace, String path) {
        return Identifier.fromNamespaceAndPath(namespace, path);
    }

    static Map<?, IntList> entityTypeTags(ClientboundUpdateTagsPacket packet) {
        return McCompat.entityTypeTags(packet);
    }
}
