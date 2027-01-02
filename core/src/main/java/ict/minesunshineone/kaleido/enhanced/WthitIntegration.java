package ict.minesunshineone.kaleido.enhanced;

import mcp.mobius.waila.api.IBlockAccessor;
import mcp.mobius.waila.api.IBlockComponentProvider;
import mcp.mobius.waila.api.IClientRegistrar;
import mcp.mobius.waila.api.ICommonAccessor;
import mcp.mobius.waila.api.IEntityAccessor;
import mcp.mobius.waila.api.IEntityComponentProvider;
import mcp.mobius.waila.api.IPluginConfig;
import mcp.mobius.waila.api.ITargetRedirector;
import mcp.mobius.waila.api.ITooltip;
import mcp.mobius.waila.api.ITooltipComponent;
import mcp.mobius.waila.api.IWailaClientPlugin;
import mcp.mobius.waila.api.WailaConstants;
import mcp.mobius.waila.api.component.ItemComponent;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;

/** Loaded only through WTHIT's client plugin descriptor. Jade wins when both viewers are installed. */
public final class WthitIntegration implements IWailaClientPlugin, WthitRender {
    private static final boolean JADE = FabricLoader.getInstance().isModLoaded("jade");
    private int contributed = -1;
    private InspectionState.View renderedTarget;

    @Override
    public void register(IClientRegistrar registrar) {
        registrar.eventListener(this, 11000);
        // The vanilla barrier redirect normally skips the projection and reports the floor behind
        // the appliance. Keep only confirmed CE targets; never change global WTHIT settings.
        registrar.redirect(new IBlockComponentProvider() {
            @Override public ITargetRedirector.Result redirect(ITargetRedirector redirect, IBlockAccessor accessor, IPluginConfig config) {
                if (!enabled() || accessor.getBlock() != Blocks.BARRIER
                        || !(Minecraft.getInstance().hitResult instanceof BlockHitResult hit)
                        || hit.getType() != HitResult.Type.BLOCK || !hit.getBlockPos().equals(accessor.getPosition())) return null;
                var view = InspectionState.block(hit.getBlockPos());
                return view != null && !view.data().id().isEmpty() ? redirect.toSelf() : null;
            }
        }, Block.class, 50);
        // WTHIT would otherwise label every barrier-backed appliance as unbreakable. This override
        // is local to its accessor. It never edits the level, block interaction or the server's drops.
        registrar.override(new IBlockComponentProvider() {
            @Override public BlockState getOverride(IBlockAccessor accessor, IPluginConfig config) {
                if (!enabled() || accessor.getBlock() != Blocks.BARRIER) return null;
                var view = InspectionState.block(accessor.getPosition());
                if (view == null || view.data().tools() == 0) return null;
                var data = view.data();
                Block representative = switch (Integer.lowestOneBit(data.tools())) {
                    case 1 -> switch (data.tier()) {
                        case 3 -> Blocks.OBSIDIAN;
                        case 2 -> Blocks.GOLD_ORE;
                        case 1 -> Blocks.IRON_ORE;
                        default -> data.required() ? Blocks.STONE : Blocks.ICE;
                    };
                    case 2 -> Blocks.OAK_PLANKS;
                    case 4 -> Blocks.DIRT;
                    case 8 -> Blocks.HAY_BLOCK;
                    default -> Blocks.COBWEB;
                };
                return representative.defaultBlockState();
            }
        }, Block.class, 50);
        registrar.icon(new IBlockComponentProvider() {
            @Override public ITooltipComponent getIcon(IBlockAccessor accessor, IPluginConfig config) {
                return icon(InspectionState.viewerBlock(accessor.getPosition()));
            }
        }, Block.class, 50);
        registrar.icon(new IEntityComponentProvider() {
            @Override public ITooltipComponent getIcon(IEntityAccessor accessor, IPluginConfig config) {
                Entity entity = accessor.getEntity();
                return entity == null ? null : icon(InspectionState.entity(entity.getId()));
            }
        }, Entity.class, 50);
    }

    private static boolean enabled() {
        var c = EnhancedConfig.get();
        return c.blockHudEnabled && c.blockHudUseWthit && !(JADE && c.blockHudUseJade);
    }

    private static ITooltipComponent icon(InspectionState.View view) {
        return !enabled() || view == null || view.icon().isEmpty() ? null : new ItemComponent(view.icon().copy());
    }

    private static InspectionState.View target(ICommonAccessor accessor) {
        Entity entity = accessor.getEntity();
        return entity == null ? InspectionState.viewerBlock(accessor.getPosition()) : InspectionState.entity(entity.getId());
    }

    @Override public String getHoveredItemModName(net.minecraft.world.item.ItemStack stack, IPluginConfig config) {
        return enabled() ? ClientGuide.itemSource(stack) : null;
    }

    @Override
    public void onHandleTooltip(ITooltip tooltip, ICommonAccessor accessor, IPluginConfig config) {
        renderedTarget = null;
        if (!enabled()) return;
        var view = target(accessor);
        if (view == null) return;
        if (!view.data().title().isEmpty()) tooltip.setLine(WailaConstants.OBJECT_NAME_TAG, view.title());
        if (config.getBoolean(WailaConstants.CONFIG_SHOW_MOD_NAME) && !view.data().source().isEmpty()) {
            tooltip.setLine(WailaConstants.MOD_NAME_TAG, view.source());
        }
        if (view.tools() != null) tooltip.setLine(ClientIds.HARVEST_TOOL, view.tools());
        var card = BlockHudState.jadeCard(Minecraft.getInstance());
        if (card == null) return;
        boolean crop = view.data().crop() && card.bars.size() == 1;
        for (var row : BlockHudJadeContent.rows(card, EnhancedConfig.get().blockHudBottomCounter, "")) {
            var line = crop && row.hasText() ? tooltip.setLine(ClientIds.CROP_PROGRESS) : tooltip.addLine();
            if (row.hasText()) crop = false;
            for (var item : row.icons()) line.with(new ItemComponent(item.copy()));
            if (row.hasText()) line.with(row.text());
        }
        contributed = accessor.getUpdateId();
        renderedTarget = view;
    }

    @Override
    public void rendered(ICommonAccessor accessor) {
        if (renderedTarget != null && contributed == accessor.getUpdateId() && enabled() && target(accessor) == renderedTarget) {
            BlockHudState.wthitRendered();
        }
    }
}
