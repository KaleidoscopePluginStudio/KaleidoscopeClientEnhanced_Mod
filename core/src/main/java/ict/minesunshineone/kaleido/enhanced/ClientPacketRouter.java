package ict.minesunshineone.kaleido.enhanced;

import ict.minesunshineone.kaleido.enhanced.wire.EnhancedWire;
import ict.minesunshineone.kaleido.enhanced.wire.CapabilityBindings;
import it.unimi.dsi.fastutil.ints.IntList;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.protocol.common.ClientboundUpdateTagsPacket;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.network.protocol.game.ClientboundRemoveEntitiesPacket;
import net.minecraft.network.protocol.game.ClientboundSetActionBarTextPacket;

/** One router per play listener. Shape negotiation survives respawn but not disconnect. */
public final class ClientPacketRouter {
    private final ClientPacketListener listener;
    private final CapabilityBindings bindings = EnhancedPayloads.newBindings();
    private final OilClientPrediction oil = new OilClientPrediction();
    private final SectionShapeClient shapes = new SectionShapeClient();
    private int paintingMask;
    private boolean hasPaintingMask;
    private int glasswareCarrierId;

    public ClientPacketRouter(ClientPacketListener listener) {
        this.listener = listener;
    }

    public OilClientPrediction oilMotion() {
        return this.oil;
    }

    public SectionShapeClient sectionShapes() {
        return shapes;
    }

    public int paintingShapeMask() {
        return this.paintingMask;
    }

    public int glasswareCarrier() {
        return this.glasswareCarrierId;
    }

    public void receiveTags(ClientboundUpdateTagsPacket packet) {
        TundraClientPrediction.receive(listener, packet);
    }

    public boolean receivePayload(CustomPacketPayload payload) {
        if (!(payload instanceof EnhancedPayloads pkt)) {
            return false;
        }
        if (Minecraft.getInstance().getConnection() != listener) {
            return true;
        }
        var type = EnhancedPayloads.route(bindings, pkt);
        if (type == null) {
            return true;
        }
        byte[] data = pkt.data();

        if (type == EnhancedPayloads.NO_HUD) {
            EnhancedHandshake.receiveOptions(listener, data);
        } else if (type == EnhancedPayloads.CLIENT_ENHANCED) {
            EnhancedHandshake.receiveOffer(listener, data);
        } else if (type == EnhancedPayloads.SHAPE_OFFER) {
            shapes.offer(listener, data);
        } else if (type == EnhancedPayloads.SHAPE_SECTION) {
            shapes.receive(listener, data);
        } else if (type == EnhancedPayloads.EFFECT_SYNC) {
            CustomEffectState.receiveSync(listener, data);
        } else if (type == EnhancedPayloads.CATALOG_OFFER) {
            ClientGuide.offer(listener, data);
        } else if (type == EnhancedPayloads.CATALOG) {
            ClientGuide.receive(listener, data);
        } else if (type == EnhancedPayloads.INSPECT_OFFER) {
            InspectionState.offer(listener, data);
        } else if (type == EnhancedPayloads.INSPECT) {
            InspectionState.receive(listener, data);
        } else if (type == EnhancedPayloads.BLOCK_HUD) {
            BlockHudState.receive(listener, data);
        } else if (type == EnhancedPayloads.SHAKER_USE) {
            ShakerUseState.receive(listener, data);
        } else if (type == EnhancedPayloads.FLATULENCE_SELF) {
            UnifiedTrackedEffect.FLATULENCE_SELF.receive(listener, data);
        } else if (type == EnhancedPayloads.TRASH_CAN_SEAT) {
            UnifiedTrackedEffect.TRASH_CAN_SEAT.receive(listener, data);
        } else if (type == EnhancedPayloads.NUMB_TRACKED) {
            UnifiedTrackedEffect.NUMB_TRACKED.receive(listener, data);
        } else if (type == EnhancedPayloads.OHH_YE_YE) {
            UnifiedTrackedEffect.OHH_YE_YE.receive(listener, data);
        } else if (type == EnhancedPayloads.TREASURE_SENSE) {
            TreasureSenseState.receive(listener, data);
        } else if (type == EnhancedPayloads.HOSTILE_DETECTION) {
            UnifiedTrackedEffect.HOSTILE_DETECTION.receive(listener, data);
        } else if (type == EnhancedPayloads.BOATING_MASTER) {
            BoatingMasterClientEffect.receive(listener, data);
        } else if (type == EnhancedPayloads.GHOST_SELF) {
            UnifiedTrackedEffect.GHOST_SELF.receive(listener, data);
        } else if (type == EnhancedPayloads.TUNDRA_TRACKED) {
            TundraClientPrediction.receiveTracked(listener, data);
        } else if (type == EnhancedPayloads.GRASS_STEALTH) {
            UnifiedTrackedEffect.GRASS_STEALTH.receive(listener, data);
        } else if (type == EnhancedPayloads.NUMB_SELF) {
            NumbClientPrediction.receiveSelf(listener, data);
        } else if (type == EnhancedPayloads.TIPSY_TRACKED) {
            UnifiedTrackedEffect.TIPSY.receive(listener, data);
        } else if (type == EnhancedPayloads.OIL_OFFER) {
            this.oil.offer(listener, data);
        } else if (type == EnhancedPayloads.OIL_SELF) {
            this.oil.receive(listener, data);
        } else if (type == EnhancedPayloads.OIL_PRESS) {
            OilPressClient.receive(listener, data);
        } else if (type == EnhancedPayloads.PAINTING_SHAPES) {
            this.hasPaintingMask = true;
            this.paintingMask = data != null && data.length == 1 && (data[0] & ~0x3f) == 0 ? data[0] : 0;
            BlockShapeGate.update(this.paintingMask, this.glasswareCarrierId);
        } else if (type == EnhancedPayloads.WET_FLOOR_PAINTING) {
            if (!this.hasPaintingMask) {
                this.paintingMask = data != null && data.length == 1 && data[0] == 1 ? 1 : 0;
                BlockShapeGate.update(this.paintingMask, this.glasswareCarrierId);
            }
        } else if (type == EnhancedPayloads.TROPICAL) {
            UnifiedTrackedEffect.TROPICAL.receive(listener, data);
        } else if (type == EnhancedPayloads.LAVA_SWIM) {
            UnifiedTrackedEffect.LAVA_SWIM.receive(listener, data);
        } else if (type == EnhancedPayloads.DREAM) {
            UnifiedTrackedEffect.DREAM.receive(listener, data);
        } else if (type == EnhancedPayloads.CAPTAIN) {
            UnifiedTrackedEffect.CAPTAIN.receive(listener, data);
        } else if (type == EnhancedPayloads.CAPTAIN_OFFER) {
            WaterSurfaceMotion.offer(listener, pkt);
        } else if (type == EnhancedPayloads.REVERSE_GRAVITY) {
            UnifiedTrackedEffect.REVERSE_GRAVITY.receive(listener, data);
        } else if (type == EnhancedPayloads.MOTION_OFFER) {
            AirJumpMotion.offer(listener, pkt);
        } else if (type == EnhancedPayloads.MULTI_JUMP) {
            AirJumpMotion.receive(listener, data);
        } else if (type == EnhancedPayloads.CHEF_APPEARANCE) {
            UnifiedTrackedEffect.CHEF_APPEARANCE.receive(listener, data);
        } else if (type == EnhancedPayloads.GLASSWARE_SHAPE) {
            this.glasswareCarrierId = EnhancedWire.glasswareCarrier(data);
            BlockShapeGate.update(this.paintingMask, this.glasswareCarrierId);
        }
        return true;
    }

    public boolean receiveActionBar(ClientboundSetActionBarTextPacket packet) {
        return BinderHud.receive(listener, packet.text()) || SkewerHudState.receive(listener, packet.text());
    }

    public void forgetEntities(ClientboundRemoveEntitiesPacket packet) {
        if (Minecraft.getInstance().getConnection() != listener) {
            return;
        }
        IntList ids = McCompat.removedEntityIds(packet);
        UnifiedTrackedEffect.forget(listener, ids);
        TreasureSenseState.forget(listener, ids);
        for (int i = 0; i < ids.size(); i++) {
            TundraClientPrediction.forget(listener, ids.getInt(i));
        }
        SkewerLocalAudio.remove(ids);
    }

    public void levelChanged() {
        shapes.reset(listener.getLevel() == null);
        if (Minecraft.getInstance().getConnection() == listener) BlockShapeGate.setSectionsActive(false);
        this.oil.reset(listener.getLevel() == null);
        UnifiedTrackedEffect.levelChanged(listener);
        TundraClientPrediction.levelChanged(listener);
        AirJumpMotion.levelChanged(listener);
        InspectionState.clear(listener);
        BlockHudState.clear(listener);
        ShakerUseState.clear(listener);
        TreasureSenseState.clear(listener);
        if (listener.getLevel() != null) {
            return;
        }
        this.glasswareCarrierId = 0;
        this.paintingMask = 0;
        this.hasPaintingMask = false;
        EnhancedHandshake.clear(listener);
        CustomEffectState.clear(listener);
        BoatingMasterClientEffect.clear(listener);
        WaterSurfaceMotion.clear(listener);

        // A late clearLevel from a previous listener must not reset the new session's globals.
        Minecraft mc = Minecraft.getInstance();
        ClientPacketListener current = mc.getConnection();
        if (current != null && current != listener) {
            return;
        }
        BlockShapeGate.reset();
        TundraClientPrediction.clear();
        NumbClientPrediction.clear();
        TipsyState.reset();
        FlatulenceClientEffect.reset();
        OhhYeYeClientEffect.clear();
        BinderHud.clear();
        SkewerHudState.clear();
        SkewerLocalAudio.clear(mc.getSoundManager());
        HotFoodGuiBadgeCache.clear();
    }
}
