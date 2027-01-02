package ict.minesunshineone.kaleido.enhanced.jade;

import ict.minesunshineone.kaleido.enhanced.InspectionState;
import snownee.jade.api.ui.IElement;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import snownee.jade.api.EntityAccessor;
import snownee.jade.api.IEntityComponentProvider;
import snownee.jade.api.ITooltip;
import snownee.jade.api.config.IPluginConfig;

/** Lets Jade show the card on furniture interaction entities (MC 1.21.1-1.21.5). */
public enum BlockHudEntityComponentProvider implements IEntityComponentProvider {
    INSTANCE;

    @Override
    public void appendTooltip(ITooltip tooltip, EntityAccessor accessor, IPluginConfig config) {
        Entity entity = accessor.getEntity();
        if (entity == null || !"entity.minecraft.interaction".equals(entity.getType().getDescriptionId())) {
            return;
        }
        BlockHudComponentProvider.appendCard(tooltip, InspectionState.entity(entity.getId()), config);
    }

    @Override
    public IElement getIcon(EntityAccessor accessor, IPluginConfig config, IElement current) {
        Entity entity = accessor.getEntity();
        return entity == null ? null : BlockHudComponentProvider.icon(InspectionState.entity(entity.getId()));
    }

    @Override
    public ResourceLocation getUid() {
        return JadeBlockHudPlugin.BLOCK_HUD;
    }

    @Override
    public int getDefaultPriority() {
        return 11000;
    }
}
