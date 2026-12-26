package ict.minesunshineone.kaleido.enhanced;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;

/** The server owns the selected page. This is a visual replacement for its marked action bar only. */
public final class BinderHud {
    private static Component line;
    private static long expires;
    private BinderHud() { }
    public static void clear() { line = null; }
    private static boolean holding(Minecraft mc) {
        if (mc.player == null || McCompat.hasOpenScreen(mc)) return false;
        var data = mc.player.getMainHandItem().get(DataComponents.CUSTOM_DATA);
        return data != null && "kaleidoscopecookery:recipe_binder".equals(McCompat.getString(McCompat.customDataTag(data), "craftengine:id"));
    }
    static boolean receive(ClientPacketListener listener, Component text) {
        String marker = text.getStyle().getInsertion();
        if (!"kc:binder/preview".equals(marker) && !"kc:binder/close".equals(marker)) return false;
        var mc = Minecraft.getInstance();
        if (mc.getConnection() != listener || !holding(mc)) return false;
        line = marker.endsWith("close") ? null : text;
        expires = System.nanoTime() + 15_000_000_000L;
        return true;
    }
    public static Component current() {
        if (line != null && (System.nanoTime() >= expires || !holding(Minecraft.getInstance()))) clear();
        return line;
    }
}
