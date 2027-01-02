package ict.minesunshineone.kaleido.enhanced;

import java.awt.Rectangle;
import mcp.mobius.waila.api.ICommonAccessor;
import mcp.mobius.waila.api.IEventListener;
import mcp.mobius.waila.api.IPluginConfig;
import net.minecraft.client.gui.GuiGraphics;

interface WthitRender extends IEventListener {
    void rendered(ICommonAccessor accessor);

    @Override
    default void onAfterTooltipRender(GuiGraphics graphics, Rectangle bounds, ICommonAccessor accessor, IPluginConfig config) {
        rendered(accessor);
    }
}
