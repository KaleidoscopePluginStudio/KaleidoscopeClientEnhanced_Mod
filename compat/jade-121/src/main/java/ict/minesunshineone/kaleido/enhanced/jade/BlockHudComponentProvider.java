package ict.minesunshineone.kaleido.enhanced.jade;

import ict.minesunshineone.kaleido.enhanced.BlockHudJadeContent;
import ict.minesunshineone.kaleido.enhanced.BlockHudState;
import ict.minesunshineone.kaleido.enhanced.EnhancedConfig;
import ict.minesunshineone.kaleido.enhanced.wire.EnhancedConfigData;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import snownee.jade.api.BlockAccessor;
import snownee.jade.api.IBlockComponentProvider;
import snownee.jade.api.ITooltip;
import snownee.jade.api.config.IPluginConfig;
import snownee.jade.api.ui.IElement;
import snownee.jade.api.ui.IElementHelper;

/** Appends the server-driven Kaleidoscope block HUD card to Jade's tooltip (MC 1.21.1-1.21.5). */
public enum BlockHudComponentProvider implements IBlockComponentProvider {
    INSTANCE;

    @Override
    public void appendTooltip(ITooltip tooltip, BlockAccessor accessor, IPluginConfig config) {
        appendCard(tooltip);
    }

    static void appendCard(ITooltip tooltip) {
        EnhancedConfigData clientConfig = EnhancedConfig.get();
        if (!clientConfig.blockHudEnabled || !clientConfig.blockHudUseJade) {
            return;
        }
        BlockHudState.PreparedCard card = BlockHudState.jadeCard(Minecraft.getInstance());
        if (card == null) {
            return;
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
        BlockHudState.markJadeSupplied();
    }

    @Override
    public ResourceLocation getUid() {
        return JadeBlockHudPlugin.BLOCK_HUD;
    }

    @Override
    public int getDefaultPriority() {
        // Render below the built-in block information (priority 1000) so duplicate lines can be folded away.
        return 4000;
    }
}
