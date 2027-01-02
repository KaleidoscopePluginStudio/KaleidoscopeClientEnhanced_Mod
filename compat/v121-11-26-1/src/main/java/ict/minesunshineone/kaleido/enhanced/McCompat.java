package ict.minesunshineone.kaleido.enhanced;

import ict.minesunshineone.kaleido.enhanced.mixin.CustomDataAccessor;
import ict.minesunshineone.kaleido.enhanced.mixin.TagNetworkPayloadAccessor;
import ict.minesunshineone.kaleido.enhanced.wire.EnhancedWire;
import it.unimi.dsi.fastutil.ints.IntList;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FontDescription;
import net.minecraft.network.chat.Style;
import net.minecraft.network.protocol.common.ClientboundUpdateTagsPacket;
import net.minecraft.network.protocol.game.ClientboundRemoveEntitiesPacket;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.CustomModelData;
import net.minecraft.world.item.component.DyedItemColor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.SlabType;

import java.util.List;
import java.util.Map;
import java.util.Optional;

/** MC 1.21.11 / 26.1 version compatibility shim (Identifier + mc.screen + EntityType). */
public final class McCompat {
    private static final Identifier DEFAULT_FONT = Identifier.withDefaultNamespace("default");
    private static final FontDescription SKEWER_FONT = new FontDescription.Resource(
            Identifier.fromNamespaceAndPath(SkewerHudState.NS, "skewer_eating_hud"));

    private McCompat() { }

    public static boolean hasOpenScreen(Minecraft mc) { return mc.screen != null; }
    public static boolean currentScreenShowsEffects(Minecraft mc) { return mc.screen != null && mc.screen.showsActiveEffects(); }
    public static boolean isJumping(LocalPlayer player) { return player.isJumping(); }
    public static boolean isJumpingLiving(Player player) { return player.isJumping(); }
    public static int selectedSlot(Player player) { return player.getInventory().getSelectedSlot(); }
    public static boolean isPlayerType(Entity entity) { return entity.getType() == EntityType.PLAYER; }
    public static boolean isItemDisplayType(Entity entity) { return entity.getType() == EntityType.ITEM_DISPLAY; }
    public static int playerEntityTypeId() { return BuiltInRegistries.ENTITY_TYPE.getId(EntityType.PLAYER); }
    public static String soundNamespace(SoundInstance sound) { return sound.getIdentifier().getNamespace(); }
    public static String soundPath(SoundInstance sound) { return sound.getIdentifier().getPath(); }
    public static IntList removedEntityIds(ClientboundRemoveEntitiesPacket packet) { return packet.getEntityIds(); }

    public static Map<Identifier, IntList> entityTypeTags(ClientboundUpdateTagsPacket packet) {
        var entityTypes = packet.getTags().get(Registries.ENTITY_TYPE);
        return entityTypes == null ? null : ((TagNetworkPayloadAccessor) (Object) entityTypes).kaleido$tags();
    }

    public static int glasswareCarrierType(BlockState state) {
        Block block = state.getBlock();
        if (block == Blocks.OXIDIZED_COPPER_GRATE) return 2;
        if (block == Blocks.OXIDIZED_CUT_COPPER_SLAB && state.getValue(SlabBlock.TYPE) == SlabType.DOUBLE) return 1;
        return 0;
    }

    public static CompoundTag customDataTag(CustomData data) {
        return data == null ? null : ((CustomDataAccessor) (Object) data).kaleido$tag();
    }

    public static CompoundTag getCompound(CompoundTag tag, String key) {
        return tag == null ? null : tag.getCompound(key).orElse(null);
    }

    public static String getString(CompoundTag tag, String key) { return tag == null ? "" : tag.getStringOr(key, ""); }
    public static byte getByte(CompoundTag tag, String key) { return tag == null ? 0 : tag.getByteOr(key, (byte) 0); }
    public static long getLong(CompoundTag tag, String key) { return tag == null ? 0L : tag.getLongOr(key, 0L); }

    public static boolean hasCustomGlyphFont(Component component) {
        return component.getStyle().getFont() instanceof FontDescription.Resource glyphFont
                && !DEFAULT_FONT.equals(glyphFont.id());
    }

    public static boolean isSkewerHudFont(Style style) { return SKEWER_FONT.equals(style.getFont()); }

    public static float ticksUsingItem(LocalPlayer player, DeltaTracker delta) {
        return player.getTicksUsingItem(delta.getGameTimeDeltaPartialTick(true));
    }

    public static int[] atlasDimensions(Minecraft mc, String ns, String path) {
        var atlas = mc.getTextureManager().getTexture(HudTextures.of(ns, path)).getTexture();
        return new int[]{atlas.getWidth(0), atlas.getHeight(0)};
    }

    public static ItemStack buildBlockHudItemStack(EnhancedWire.BlockHudItem raw) {
        Item item = Items.PAPER;
        if (raw.baseItemId() != null && !raw.baseItemId().isEmpty()) {
            Identifier itemId = Identifier.tryParse(raw.baseItemId());
            if (itemId != null && BuiltInRegistries.ITEM.containsKey(itemId)) {
                item = BuiltInRegistries.ITEM.getValue(itemId);
            }
        }
        ItemStack stack = new ItemStack(item, 1);
        if (raw.itemModelId() != null && !raw.itemModelId().isEmpty()) {
            Identifier modelId = Identifier.tryParse(raw.itemModelId());
            if (modelId != null) {
                stack.set(DataComponents.ITEM_MODEL, modelId);
            }
        } else if (raw.customModelData() != 0) {
            stack.set(DataComponents.CUSTOM_MODEL_DATA, new CustomModelData(
                    List.of((float) raw.customModelData()), List.of(), List.of(), List.of()));
        }
        if (raw.glint()) {
            stack.set(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, Boolean.TRUE);
        }
        if (raw.tintColor() != -1) {
            int rgb = raw.tintColor() & 0x00FFFFFF;
            stack.set(DataComponents.DYED_COLOR, new DyedItemColor(rgb));
            if (item == Items.POTION || item == Items.SPLASH_POTION || item == Items.LINGERING_POTION || item == Items.TIPPED_ARROW) {
                stack.set(DataComponents.POTION_CONTENTS, new PotionContents(Optional.empty(), Optional.of(rgb), List.of(), Optional.empty()));
            }
        }
        return stack;
    }
}
