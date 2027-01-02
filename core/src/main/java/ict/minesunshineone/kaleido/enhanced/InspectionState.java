package ict.minesunshineone.kaleido.enhanced;

import ict.minesunshineone.kaleido.enhanced.wire.Inspection;
import java.lang.ref.WeakReference;
import java.util.Arrays;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.core.BlockPos;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.protocol.common.ServerboundCustomPayloadPacket;
import net.minecraft.network.protocol.common.custom.DiscardedPayload;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;

/** One lease per connection, shared by optional viewers. No scans or network traffic from render callbacks. */
public final class InspectionState {
    private static final String[] TOOLS = {"pickaxe", "axe", "shovel", "hoe", "shears", "sword"};
    private static final String[] TIERS = {"", "stone", "iron", "diamond"};
    private static WeakReference<ClientPacketListener> owner = new WeakReference<>(null);
    private static long receivedAt;
    private static byte[] last;
    private static Inspection target;
    private static View prepared;

    public record View(Inspection data, Component title, Component source, Component tools, ItemStack icon, Language language) { }

    private InspectionState() { }

    static void offer(ClientPacketListener listener, byte[] bytes) {
        if (!EnhancedHandshake.isConnected(listener) || bytes == null || bytes.length != 0 || listener == owner.get()) return;
        FabricLoader loader = FabricLoader.getInstance();
        if (!loader.isModLoaded("jade") && !loader.isModLoaded("wthit")) return;
        owner = new WeakReference<>(listener);
        listener.send(new ServerboundCustomPayloadPacket(new DiscardedPayload(EnhancedPayloads.INSPECT_OFFER.id())));
    }

    static void receive(ClientPacketListener listener, byte[] bytes) {
        if (listener != owner.get() || !EnhancedHandshake.isConnected(listener)) return;
        if (!Arrays.equals(last, bytes)) {
            target = Inspection.decode(bytes);
            prepared = null;
            last = target == null ? null : bytes;
        }
        receivedAt = System.nanoTime();
    }

    static void clear(ClientPacketListener listener) {
        if (listener != null && owner.get() != listener) return;
        target = null;
        prepared = null;
        last = null;
        if (listener == null || !EnhancedHandshake.isConnected(listener)) owner.clear();
    }

    public static boolean negotiated() {
        return owner.get() != null && owner.get() == Minecraft.getInstance().getConnection();
    }

    public static View block(BlockPos pos) {
        if (target == null || target.entity() != 0 || pos == null || pos.getX() != target.x()
                || pos.getY() != target.y() || pos.getZ() != target.z()) return null;
        return view();
    }

    /**
     * A viewer may raycast through a blacklisted vanilla barrier and label the stone behind it.
     * Only bridge that projection when both the game crosshair and server agree on the exact CE block.
     * Never substitute an adjacent block, an arbitrary previous target, or an actual vanilla barrier.
     */
    public static View viewerBlock(BlockPos pos) {
        View direct = block(pos);
        if (direct != null || target == null || target.id().isEmpty()) return direct;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || !(mc.hitResult instanceof BlockHitResult hit) || hit.getType() != HitResult.Type.BLOCK) return null;
        View atCrosshair = block(hit.getBlockPos());
        return atCrosshair != null && mc.level.getBlockState(hit.getBlockPos()).is(Blocks.BARRIER) ? atCrosshair : null;
    }

    public static View entity(int id) {
        return target != null && id != 0 && target.entity() == id ? view() : null;
    }

    private static View view() {
        if (!negotiated() || !EnhancedConfig.get().blockHudEnabled || System.nanoTime() - receivedAt >= 6_000_000_000L) return null;
        if (prepared == null || prepared.language() != Language.getInstance()) {
            prepared = new View(target, HudTextResolver.resolve(target.title()),
                    Component.literal(target.source()).withStyle(ChatFormatting.BLUE, ChatFormatting.ITALIC),
                    toolLine(target), target.icon() == null ? ItemStack.EMPTY : McCompat.buildBlockHudItemStack(target.icon()),
                    Language.getInstance());
        }
        return prepared;
    }

    private static Component toolLine(Inspection data) {
        if (data.tools() == 0 && !data.required() && data.tier() == 0 && data.power() == 0) return null;
        MutableComponent line = Component.empty();
        for (int i = 0; i < TOOLS.length; i++) {
            if ((data.tools() & (1 << i)) == 0) continue;
            if (!line.getSiblings().isEmpty()) line.append(" / ");
            line.append(Component.translatable("kaleidoscope.tool." + TOOLS[i]));
        }
        if (data.tier() > 0) line.append(Component.translatable("kaleidoscope.tier." + TIERS[data.tier()]));
        if (data.power() > 0) line.append(Component.translatable("kaleidoscope.tool.power", data.power()));
        if (data.required() && line.getSiblings().isEmpty()) return Component.translatable("kaleidoscope.tool.specific");
        return Component.translatable(data.required() ? "kaleidoscope.tool.required" : "kaleidoscope.tool.effective", line);
    }
}
