package ict.minesunshineone.kaleido.enhanced;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;

/** The server owns the selected page. This is a visual replacement for its marked action bar only. */
public final class BinderHud {
    public static final Component CONTROLS = Component.translatableWithFallback(
            "tooltip.kaleidoscopecookery.recipe_binder.controls", "Scroll: Page   ·   Left: Select   ·   Right: Cancel");
    private static Component line;
    private static Layout cached;
    public record Layout(Component source, net.minecraft.client.gui.Font font, String language, int width,
                         String title, String controls, int titleWidth, int controlsWidth) {
        public int halfWidth() { return (Math.max(titleWidth, controlsWidth) + 1) / 2 + 10; }
    }

    public static Layout layout(Component recipe, int screenWidth) {
        var mc = Minecraft.getInstance();
        var font = mc.font;
        String language = mc.getLanguageManager().getSelected();
        int width = Math.max(1, screenWidth - 38);
        if (cached != null && cached.source == recipe && cached.font == font && cached.width == width
                && cached.language.equals(language)) return cached;
        String title = font.substrByWidth(recipe, width).getString();
        String controls = font.substrByWidth(CONTROLS, width).getString();
        return cached = new Layout(recipe, font, language, width, title, controls, font.width(title), font.width(controls));
    }
    private static net.minecraft.world.item.ItemStack checkedStack;
    private static int checkedTick;
    private static boolean checkedBinder;
    private static long expires;
    private BinderHud() { }
    public static void clear() { line = null; cached = null; checkedStack = null; }
    private static boolean holding(Minecraft mc) {
        if (mc.player == null || McCompat.hasOpenScreen(mc)) return false;
        var held = mc.player.getMainHandItem();
        if (checkedStack == held && checkedTick == mc.player.tickCount) return checkedBinder;
        checkedStack = held;
        checkedTick = mc.player.tickCount;
        var data = held.get(DataComponents.CUSTOM_DATA);
        return checkedBinder = data != null && "kaleidoscopecookery:recipe_binder".equals(McCompat.getString(McCompat.customDataTag(data), "craftengine:id"));
    }
    static boolean receive(ClientPacketListener listener, Component text) {
        String marker = text.getStyle().getInsertion();
        if (!"kc:binder/preview".equals(marker) && !"kc:binder/close".equals(marker)) return false;
        var mc = Minecraft.getInstance();
        if (mc.getConnection() != listener) return false;
        if (marker.endsWith("close")) {
            clear();
            return true;
        }
        if (!holding(mc)) return false;
        line = text;
        expires = System.nanoTime() + 15_000_000_000L;
        return true;
    }
    public static Component current() {
        if (line != null && (System.nanoTime() >= expires || !holding(Minecraft.getInstance()))) clear();
        return line;
    }
}
