package ict.minesunshineone.kaleido.enhanced.jade;

import ict.minesunshineone.kaleido.enhanced.BlockHudState;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.Block;
import snownee.jade.api.IWailaClientRegistration;
import snownee.jade.api.IWailaPlugin;
import snownee.jade.api.WailaPlugin;

/** Jade plugin entrypoint for MC 1.21.1-1.21.5 (IElementHelper + ResourceLocation). */
@WailaPlugin
public final class JadeBlockHudPlugin implements IWailaPlugin {
    static final ResourceLocation BLOCK_HUD = ResourceLocation.fromNamespaceAndPath("ict_kaleidoscope", "block_hud");

    @Override
    public void registerClient(IWailaClientRegistration registration) {
        registration.registerBlockComponent(BlockHudComponentProvider.INSTANCE, Block.class);
        registration.registerEntityComponent(BlockHudEntityComponentProvider.INSTANCE, Entity.class);
        registration.addAfterRenderCallback((box, bounds, graphics, accessor) -> BlockHudState.jadeRendered(box.getTooltip()));
    }
}
