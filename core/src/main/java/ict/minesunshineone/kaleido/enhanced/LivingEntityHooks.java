package ict.minesunshineone.kaleido.enhanced;

import ict.minesunshineone.kaleido.enhanced.wire.AlternateSkewerClock;
import net.minecraft.client.Minecraft;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.phys.Vec3;

/** Shared body logic for per-version LivingEntityEnhancedMixin stubs (keeps Loom refmaps untouched). */
public final class LivingEntityHooks {
    private LivingEntityHooks() { }

    public static boolean fluidTravel(Object self) {
        return self instanceof Player actor && (OilClientPrediction.travel(actor)
                || DreamClientPrediction.fluid(actor, actor.level().getFluidState(actor.blockPosition())));
    }

    public static boolean modernFluidTravel(Object self) {
        return self instanceof Player actor && (OilClientPrediction.travel(actor)
                || (DreamClientPrediction.predicts(actor)
                && DreamClientPrediction.fluid(actor, actor.level().getFluidState(actor.blockPosition()))));
    }

    public static void reverseAir(Object self) {
        if (self instanceof Player player && InvertedGravity.active(player)
                && !player.getAbilities().flying && !player.isInWater() && !player.isInLava()
                && !player.hasEffect(MobEffects.LEVITATION)) {
            double boost = player.hasEffect(MobEffects.SLOW_FALLING) ? 0.09 : 0.16;
            player.setDeltaMovement(player.getDeltaMovement().add(0.0, boost, 0.0));
        }
    }

    public static void ceilingGround(Object self) {
        if (self instanceof Player player && InvertedGravity.active(player)) {
            player.setOnGround(!player.level().noCollision(player.getBoundingBox().move(0.0, 0.1, 0.0)));
        }
    }

    public static void reverseLevitation(Object self) {
        if (self instanceof Player player && InvertedGravity.active(player)
                && !player.getAbilities().flying && !player.isInWater() && !player.isInLava()) {
            MobEffectInstance levitation = player.getEffect(MobEffects.LEVITATION);
            if (levitation != null) {
                Vec3 motion = player.getDeltaMovement();
                player.setDeltaMovement(motion.x, -0.05 * (levitation.getAmplifier() + 1), motion.z);
            }
        }
    }

    public static final class SkewerClockTracker {
        private AlternateSkewerClock clock;
        private CustomData checkedData;
        private String marker;

        public int reconcile(Object self, ItemStack useItem, int currentRemaining) {
            var local = Minecraft.getInstance().player;
            if (local != self) {
                return currentRemaining;
            }
            var data = useItem.get(DataComponents.CUSTOM_DATA);
            if (data != this.checkedData) {
                this.checkedData = data;
                this.marker = SkewerClockMarker.alternate(data);
            }
            if (this.clock == null) {
                if (this.marker == null) {
                    return currentRemaining;
                }
                this.clock = new AlternateSkewerClock();
            }
            if (this.marker == null && !this.clock.adjusted()) {
                return currentRemaining;
            }
            int vanilla = useItem.getItem().getUseDuration(useItem, local);
            return this.clock.reconcile(this.marker, vanilla, currentRemaining);
        }

        public void stopped() {
            if (this.clock != null) {
                this.clock.stopped();
            }
        }

        public void onSyncedData(ItemStack useItem) {
            if (this.clock != null && useItem.isEmpty()) {
                this.clock.stopped();
            }
        }

        public boolean isAlternate(ItemStack useItem, ItemStack stack) {
            return this.clock != null && this.clock.adjusted() && useItem == stack;
        }
    }
}
