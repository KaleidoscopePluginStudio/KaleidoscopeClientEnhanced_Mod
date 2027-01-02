package ict.minesunshineone.kaleido.enhanced;

import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.npc.VillagerData;
import net.minecraft.world.entity.npc.VillagerProfession;

/** Chef appearance texture override for Villager & ZombieVillager in MC 1.21.2-1.21.3. */
public final class ChefAppearanceClient {
    private static final ResourceLocation VILLAGER_CHEF = ResourceLocation.fromNamespaceAndPath(
            "kaleidoscope_cookery", "textures/entity/villager/profession/chef.png");
    private static final ResourceLocation ZOMBIE_CHEF = ResourceLocation.fromNamespaceAndPath(
            "kaleidoscope_cookery", "textures/entity/zombie_villager/profession/chef.png");

    private ChefAppearanceClient() { }

    public static boolean isChef(Entity entity, VillagerData data) {
        return data != null && data.getProfession() == VillagerProfession.BUTCHER
                && UnifiedTrackedEffect.CHEF_APPEARANCE.active(entity);
    }

    public static ResourceLocation overrideProfessionTexture(boolean isChef, String layerPath, ResourceLocation fallback) {
        if (!isChef) {
            return fallback;
        }
        ResourceLocation target = "zombie_villager".equals(layerPath) ? ZOMBIE_CHEF : VILLAGER_CHEF;
        return HudTextures.present(Minecraft.getInstance(), target) ? target : fallback;
    }
}
