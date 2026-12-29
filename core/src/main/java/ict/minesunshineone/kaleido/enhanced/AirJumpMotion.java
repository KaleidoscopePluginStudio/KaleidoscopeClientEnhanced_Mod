package ict.minesunshineone.kaleido.enhanced;

import ict.minesunshineone.kaleido.enhanced.wire.EnhancedWire;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.protocol.common.ServerboundCustomPayloadPacket;
import net.minecraft.network.protocol.common.custom.DiscardedPayload;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.Items;

import java.lang.ref.WeakReference;
import java.util.UUID;

public final class AirJumpMotion {
    private static final EnhancedWire.MultiJump JUMPS = new EnhancedWire.MultiJump();
    private static WeakReference<ClientPacketListener> owner = new WeakReference<>(null);
    private static UUID identity;
    private static int amplifier = -1;

    private AirJumpMotion() { }

    public static void offer(ClientPacketListener listener, EnhancedPayloads packet) {
        byte[] data = packet.data();
        if (data == null || data.length != 0 || Minecraft.getInstance().getConnection() != listener) {
            return;
        }
        listener.send(new ServerboundCustomPayloadPacket(new DiscardedPayload(packet.type().id())));
    }

    public static void receive(ClientPacketListener listener, byte[] data) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.getConnection() != listener || mc.player == null || mc.level == null || listener.getLevel() != mc.level) {
            return;
        }
        Integer n = EnhancedWire.readAmplifier(data);
        if (n == null) {
            return;
        }
        if (n < 0) {
            clear();
            return;
        }
        UUID player = mc.player.getUUID();
        if (owner.get() != listener || !player.equals(identity)) {
            JUMPS.reset();
            owner = new WeakReference<>(listener);
            identity = player;
        }
        amplifier = n;
    }

    public static void levelChanged(ClientPacketListener listener) {
        if (owner.get() != listener) {
            return;
        }
        if (listener.getLevel() == null) {
            clear();
        } else {
            JUMPS.reset();
        }
    }

    private static void clear() {
        JUMPS.reset();
        amplifier = -1;
        identity = null;
        owner.clear();
    }

    public static int amplifier(LocalPlayer actor) {
        if (amplifier < 0 || actor == null) {
            return -1;
        }
        Minecraft mc = Minecraft.getInstance();
        return mc.player == actor && actor.level() == mc.level && actor.connection == owner.get()
                && actor.getUUID().equals(identity) ? amplifier : -1;
    }

    private static boolean usableElytra(LocalPlayer self) {
        var chest = self.getItemBySlot(EquipmentSlot.CHEST);
        return chest.is(Items.ELYTRA) && (!chest.isDamageableItem() || chest.getDamageValue() < chest.getMaxDamage() - 1);
    }

    public static boolean tryJump(LocalPlayer self, boolean reversed) {
        int level = amplifier(self);
        if (level < 0) {
            return false;
        }
        boolean grounded = self.onGround();
        boolean climbable = self.onClimbable();
        boolean jumping = McCompat.isJumping(self);
        boolean falling = false;
        if (JUMPS.candidate(grounded, climbable, jumping)) {
            double y = self.getDeltaMovement().y;
            falling = reversed ? y > 0 : y < 0;
        }
        boolean allowed = falling && !self.getAbilities().flying && !self.isFallFlying() && !self.isPassenger()
                && !self.isInWater() && !usableElytra(self)
                && !self.hasEffect(MobEffects.LEVITATION);
        return JUMPS.step(level, grounded, climbable, allowed, falling, jumping);
    }
}
