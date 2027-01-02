package ict.minesunshineone.kaleido.enhanced;

import net.minecraft.client.Minecraft;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderOwner;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.npc.VillagerData;
import net.minecraft.world.entity.npc.VillagerProfession;

public final class ChefAppearanceClient {
    private static final ResourceKey<VillagerProfession> KEY = ResourceKey.create(Registries.VILLAGER_PROFESSION,
            ResourceLocation.fromNamespaceAndPath("kaleidoscope_cookery", "chef"));
    private final ResourceLocation texture;
    private AppearanceHolder skin;

    public ChefAppearanceClient(boolean zombie) {
        this.texture = texture(zombie ? "zombie_villager" : "villager");
    }

    public VillagerData skin(Entity actor, VillagerData nativeData) {
        if (nativeData == null || !UnifiedTrackedEffect.CHEF_APPEARANCE.active(actor)
                || !nativeData.profession().is(VillagerProfession.BUTCHER)) {
            return nativeData;
        }
        if (!HudTextures.present(Minecraft.getInstance(), this.texture)) {
            return nativeData;
        }
        VillagerProfession fallback = nativeData.profession().value();
        if (this.skin == null || this.skin.value() != fallback) {
            this.skin = new AppearanceHolder(fallback);
        }
        return nativeData.withProfession(this.skin);
    }

    private static ResourceLocation texture(String type) {
        return ResourceLocation.fromNamespaceAndPath("kaleidoscope_cookery", "textures/entity/" + type + "/profession/chef.png");
    }

    private static final class AppearanceHolder extends Holder.Reference<VillagerProfession> {
        AppearanceHolder(VillagerProfession fallback) {
            super(Type.STAND_ALONE, new HolderOwner<>() { }, KEY, fallback);
        }
    }
}
