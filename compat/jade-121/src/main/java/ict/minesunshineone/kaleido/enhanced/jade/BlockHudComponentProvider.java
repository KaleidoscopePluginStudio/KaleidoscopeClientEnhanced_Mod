package ict.minesunshineone.kaleido.enhanced.jade;

import ict.minesunshineone.kaleido.enhanced.BlockHudJadeContent;
import ict.minesunshineone.kaleido.enhanced.BlockHudState;
import ict.minesunshineone.kaleido.enhanced.InspectionState;
import snownee.jade.api.theme.IThemeHelper;
import ict.minesunshineone.kaleido.enhanced.EnhancedConfig;
import ict.minesunshineone.kaleido.enhanced.wire.EnhancedConfigData;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import snownee.jade.api.BlockAccessor;
import snownee.jade.api.IBlockComponentProvider;
import snownee.jade.api.ITooltip;
import snownee.jade.api.JadeIds;
import snownee.jade.api.config.IPluginConfig;
import snownee.jade.api.ui.IElement;
import snownee.jade.api.ui.IElementHelper;

/** Appends the server-driven Kaleidoscope block HUD card to Jade's tooltip (MC 1.21.1-1.21.5). */
public enum BlockHudComponentProvider implements IBlockComponentProvider {
    INSTANCE;

    @Override
    public void appendTooltip(ITooltip tooltip, BlockAccessor accessor, IPluginConfig config) {
        appendCard(tooltip, InspectionState.viewerBlock(accessor.getPosition()), config);
    }

    @Override
    public IElement getIcon(BlockAccessor accessor, IPluginConfig config, IElement current) {
        return icon(InspectionState.viewerBlock(accessor.getPosition()));
    }

    static IElement icon(InspectionState.View view) {
        return view == null || !EnhancedConfig.get().blockHudUseJade || view.icon().isEmpty()
                ? null : IElementHelper.get().item(view.icon().copy());
    }

    static void appendCard(ITooltip tooltip, InspectionState.View view, IPluginConfig config) {
        EnhancedConfigData clientConfig = EnhancedConfig.get();
        if (!clientConfig.blockHudEnabled || !clientConfig.blockHudUseJade) {
            return;
        }
        // Do not attach a previous target's inventory while the player is moving the crosshair.
        if (view == null && InspectionState.negotiated()) return;
        if (view != null) {
            if (!view.data().title().isEmpty()) tooltip.replace(JadeIds.CORE_OBJECT_NAME, IThemeHelper.get().title(view.title()));
            if (view.tools() != null && config.get(JadeIds.MC_HARVEST_TOOL)) {
                tooltip.remove(JadeIds.MC_HARVEST_TOOL);
                tooltip.add(view.tools(), JadeIds.MC_HARVEST_TOOL);
            }
        }
        BlockHudState.PreparedCard card = BlockHudState.jadeCard(Minecraft.getInstance());
        if (card == null) {
            source(tooltip, view);
            return;
        }
        // A projected crop can look like a vanilla potato at age 6 even when it is ripe.
        // Replace only Jade's vanilla estimate, and only when the server supplies a value.
        if ((view == null || view.data().crop()) && card.bars.size() == 1 && card.bars.getFirst().hasValue()) {
            tooltip.remove(JadeIds.MC_CROP_PROGRESS);
        }
        var rows = BlockHudJadeContent.rows(card, clientConfig.blockHudBottomCounter, tooltip.getMessage());
        for (BlockHudJadeContent.Row row : rows) {
            if (row.icons().isEmpty()) {
                if (row.hasText()) {
                    tooltip.add(row.text());
                }
                continue;
            }
            boolean first = true;
            for (ItemStack stack : row.icons()) {
                IElement icon = IElementHelper.get().smallItem(stack);
                if (first) {
                    tooltip.add(icon);
                } else {
                    tooltip.append(icon);
                }
                first = false;
            }
            if (row.hasText()) {
                tooltip.append(row.text());
            }
        }
        source(tooltip, view);
        if (view != null || !rows.isEmpty()) BlockHudState.trackJadeTooltip(tooltip);
    }

    private static void source(ITooltip tooltip, InspectionState.View view) {
        // Move the existing source tag to the footer. Never add it if the user has hidden it.
        if (view != null && !view.data().source().isEmpty() && tooltip.remove(JadeIds.CORE_MOD_NAME)) {
            tooltip.add(view.source(), JadeIds.CORE_MOD_NAME);
        }
    }

    @Override
    public ResourceLocation getUid() {
        return JadeBlockHudPlugin.BLOCK_HUD;
    }

    @Override
    public int getDefaultPriority() {
        // Run after the core source row and third-party CE providers. Replace tagged fields in place.
        return 11000;
    }
}
