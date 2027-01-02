package ict.minesunshineone.kaleido.enhanced.jade;

import ict.minesunshineone.kaleido.enhanced.BlockHudState;
import ict.minesunshineone.kaleido.enhanced.ClientGuide;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.Block;
import snownee.jade.api.IWailaClientRegistration;
import snownee.jade.api.IWailaPlugin;
import snownee.jade.api.WailaPlugin;

/** Jade plugin entrypoint for MC 1.21.11 and 26.x (JadeUI + Identifier). */
@WailaPlugin
public final class JadeBlockHudPlugin implements IWailaPlugin {
    static final Identifier BLOCK_HUD = Identifier.fromNamespaceAndPath("ict_kaleidoscope", "block_hud");

    @Override
    public void registerClient(IWailaClientRegistration registration) {
        registration.addItemModNameCallback(ClientGuide::itemSource);
        registration.registerBlockIcon(BlockHudComponentProvider.INSTANCE, Block.class);
        registration.registerEntityIcon(BlockHudEntityComponentProvider.INSTANCE, Entity.class);
        registration.registerBlockComponent(BlockHudComponentProvider.INSTANCE, Block.class);
        registration.registerEntityComponent(BlockHudEntityComponentProvider.INSTANCE, Entity.class);
        registration.addAfterRenderCallback((box, bounds, graphics, accessor) -> BlockHudState.jadeRendered(box.getTooltip()));
    }
}
