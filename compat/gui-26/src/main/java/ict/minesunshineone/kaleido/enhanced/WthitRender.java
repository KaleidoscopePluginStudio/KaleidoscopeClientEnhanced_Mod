package ict.minesunshineone.kaleido.enhanced;

import java.awt.Rectangle;
import mcp.mobius.waila.api.ICommonAccessor;
import mcp.mobius.waila.api.IEventListener;
import mcp.mobius.waila.api.IPluginConfig;
import net.minecraft.client.gui.GuiGraphicsExtractor;

interface WthitRender extends IEventListener {
    void rendered(ICommonAccessor accessor);

    @Override
    default void onAfterTooltipRender(GuiGraphicsExtractor graphics, Rectangle bounds, ICommonAccessor accessor, IPluginConfig config) {
        rendered(accessor);
    }
}
