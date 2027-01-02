package ict.minesunshineone.kaleido.enhanced;

import ict.minesunshineone.kaleido.enhanced.wire.GuideWire;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

/** One station layout and set of ingredient semantics for both viewers. */
final class GuideLayout {
    static final int WIDTH = 170, HEIGHT = 96;
    record Cell(int x, int y, boolean output, boolean catalyst, List<ItemStack> choices, List<Component> hints) { }
    private static final Pattern ITEM_REF = Pattern.compile("\\{item:([a-z0-9_.-]+:[a-z0-9_./-]+)}");
    private GuideLayout() { }

    /** Resolve the same inline references as the server guide, using the active resource pack. */
    private static Component text(ClientGuide.Snapshot snapshot, String value) {
        if (!value.contains("{item:")) return HudTextResolver.resolve(value);
        var result = Component.empty();
        var refs = ITEM_REF.matcher(value);
        int from = 0;
        while (refs.find()) {
            if (refs.start() > from) result.append(value.substring(from, refs.start()));
            var item = snapshot.stack(refs.group(1));
            result.append(item.isEmpty() ? Component.literal(refs.group(1)) : item.getHoverName());
            from = refs.end();
        }
        if (from < value.length()) result.append(value.substring(from));
        return result;
    }

    static Component label() { return Component.translatable("kaleidoscope.guide.title"); }

    static String heading(ClientGuide.Display display) {
        String name = HudTextResolver.resolve(display.station().name()).getString();
        String pack = ClientGuide.current().sources().get(display.namespace());
        if (pack != null && !pack.equals(display.namespace()) && !name.contains(pack)) {
            String full = name + " · " + pack;
            if (Minecraft.getInstance().font.width(full) <= WIDTH - 25) return full;
        }
        return trim(name, WIDTH - 25);
    }

    static String footer(ClientGuide.Display display) {
        var notes = display.recipe().notes();
        String text = notes.isEmpty() ? "" : text(ClientGuide.current(), notes.getFirst()).getString();
        if (display.station().id().equals("ce/shapeless")) text = Component.translatable("kaleidoscope.guide.shapeless").getString();
        else if (display.recipe().ordered() && !display.station().id().equals("ce/shaped")) {
            text = Component.translatable("kaleidoscope.guide.ordered").getString() + (text.isEmpty() ? "" : " · " + text);
        }
        return trim(text, WIDTH - 6);
    }

    private static String trim(String text, int width) {
        var font = Minecraft.getInstance().font;
        return font.width(text) <= width ? text : font.plainSubstrByWidth(text, width - font.width("…")) + "…";
    }

    static List<Cell> cells(ClientGuide.Snapshot snapshot, ClientGuide.Display display) {
        List<Cell> cells = new ArrayList<>();
        ItemStack station = snapshot.stack(display.station().icon());
        if (!station.isEmpty()) cells.add(new Cell(2, 2, false, true, List.of(station.copy()), List.of(HudTextResolver.resolve(display.station().name()))));
        // Center the actual occupied rows/columns without collapsing holes in shaped patterns.
        // Catalysts, fluids and containers occupy a separate column, outside the crafting grid.
        int inputColumns = 0, inputRows = 0, auxiliaries = 0, outputs = 0;
        for (var slot : display.recipe().slots()) {
            if (slot.output()) outputs = Math.max(outputs, slot.position() + 1);
            else if (slot.role() != GuideWire.INPUT || slot.position() >= 9) auxiliaries++;
            else {
                inputColumns = Math.max(inputColumns, slot.position() % 3 + 1);
                inputRows = Math.max(inputRows, slot.position() / 3 + 1);
            }
        }
        int aux = 0;
        for (var slot : display.recipe().slots()) {
            var choices = new ArrayList<ItemStack>();
            for (String id : slot.choices()) {
                var item = snapshot.stack(id);
                if (!item.isEmpty()) choices.add(item.copyWithCount(slot.role() == GuideWire.LIQUID ? 1 : Math.clamp(slot.count(), 1, 99)));
            }
            if (choices.isEmpty()) continue;
            int pos = slot.position(), x, y;
            if (slot.output()) {
                x = 132 - (Math.min(3, outputs) - 1) * 9 + pos % 3 * 18;
                y = 43 - ((outputs - 1) / 3) * 9 + pos / 3 * 18;
            } else if (slot.role() == GuideWire.INPUT && pos < 9) {
                x = (auxiliaries == 0 ? 32 : 21) - (inputColumns - 1) * 9 + pos % 3 * 18;
                y = 43 - (inputRows - 1) * 9 + pos / 3 * 18;
            } else {
                x = 62 + aux / 3 * 18;
                y = 43 - (Math.min(3, auxiliaries) - 1) * 9 + aux % 3 * 18;
                aux++;
            }
            List<Component> hints = new ArrayList<>();
            if (!slot.label().isBlank()) hints.add(text(snapshot, slot.label()));
            if (slot.role() == GuideWire.TOOL) hints.add(Component.translatable("kaleidoscope.guide.tool"));
            if (slot.role() == GuideWire.CONTAINER) hints.add(Component.translatable("kaleidoscope.guide.container"));
            if (slot.role() == GuideWire.LIQUID && slot.count() > 0) hints.add(Component.literal(slot.count() + " mB"));
            if (slot.chance() != 1) hints.add(Component.translatable("kaleidoscope.guide.chance", Math.round(slot.chance() * 100)));
            if (slot.role() == GuideWire.OUTPUT) for (String note : display.recipe().notes()) hints.add(text(snapshot, note));
            if (slot.role() == GuideWire.INPUT && display.recipe().ordered() && !display.station().id().equals("ce/shaped")) {
                hints.add(Component.translatable("kaleidoscope.guide.step", pos + 1));
            }
            cells.add(new Cell(x, y, slot.output(), slot.role() == GuideWire.TOOL, choices, hints));
        }
        return cells;
    }
}
