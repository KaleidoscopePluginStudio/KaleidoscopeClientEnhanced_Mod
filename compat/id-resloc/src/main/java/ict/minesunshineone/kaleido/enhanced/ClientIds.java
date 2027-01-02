package ict.minesunshineone.kaleido.enhanced;

import ict.minesunshineone.kaleido.enhanced.mixin.TagNetworkPayloadAccessor;
import it.unimi.dsi.fastutil.ints.IntList;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.protocol.common.ClientboundUpdateTagsPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

import java.util.Map;

/** Construct immutable protocol IDs without touching the render-thread texture caches. */
final class ClientIds {
    static final ResourceLocation HARVEST_TOOL = ResourceLocation.fromNamespaceAndPath("harvest", "classic.effective_tool");
    static final ResourceLocation CROP_PROGRESS = ResourceLocation.fromNamespaceAndPath("minecraft", "plant.crop_progress");

    private ClientIds() { }

    static ItemStack vanillaItem(String id) {
        var key = ResourceLocation.tryParse(id);
        if (key == null || !BuiltInRegistries.ITEM.containsKey(key)) return ItemStack.EMPTY;
        return new ItemStack(BuiltInRegistries.ITEM.getOptional(key).orElseThrow());
    }

    static ResourceLocation of(String namespace, String path) {
        return ResourceLocation.fromNamespaceAndPath(namespace, path);
    }

    static Map<?, IntList> entityTypeTags(ClientboundUpdateTagsPacket packet) {
        var entityTypes = packet.getTags().get(Registries.ENTITY_TYPE);
        return entityTypes == null ? null : ((TagNetworkPayloadAccessor) (Object) entityTypes).kaleido$tags();
    }
}
