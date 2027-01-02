package ict.minesunshineone.kaleido.enhanced;

import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Converts a server-driven block HUD card into Jade tooltip rows.
 * The card title is intentionally omitted because Jade already shows the looked-at target's name.
 * Colors and progress bar geometry stay overlay-only; Jade applies its own styling.
 * Rows that duplicate text already present in the tooltip (from Jade or our own card fields) are folded away.
 */
public final class BlockHudJadeContent {
    private static final Pattern LINE_SPLIT = Pattern.compile("\\r?\\n");
    private static final Pattern DOT_SPLIT = Pattern.compile("\\.\\s+");
    public record Row(Component text, List<ItemStack> icons) {
        public Row {
            icons = List.copyOf(icons);
        }

        public boolean hasText() {
            return !text.getString().isEmpty();
        }
    }

    private BlockHudJadeContent() { }

    /**
     * @param existingTooltipText text already contributed by other Jade providers for the same target
     */
    public static List<Row> rows(BlockHudState.PreparedCard card, boolean includeBottomCounter,
                                 String existingTooltipText) {
        Set<String> seen = new HashSet<>();
        addExistingLines(seen, existingTooltipText);
        Set<String> barValues = new HashSet<>();
        List<Row> rows = new ArrayList<>();

        if (card.subtitle != null) {
            addText(rows, seen, card.subtitle, List.of());
        }

        int idx = 0;
        int itemCount = card.items.size();
        while (idx < itemCount) {
            if (card.items.get(idx).compactGrid()) {
                List<ItemStack> icons = new ArrayList<>();
                MutableComponent spriteText = Component.empty();
                while (idx < itemCount && card.items.get(idx).compactGrid()) {
                    BlockHudState.PreparedItem item = card.items.get(idx++);
                    if (!item.stack().isEmpty()) {
                        icons.add(item.stack());
                    } else {
                        appendItemText(spriteText, item);
                    }
                }
                if (!icons.isEmpty() || !spriteText.getString().isEmpty()) {
                    addText(rows, seen, spriteText, icons);
                }
            } else {
                BlockHudState.PreparedItem item = card.items.get(idx++);
                MutableComponent text = Component.empty();
                appendItemText(text, item);
                addItemRow(rows, seen, item, text);
            }
        }

        for (BlockHudState.PreparedBar bar : card.bars) {
            String label = bar.label().getString();
            String value = bar.hasValue() ? bar.valueText().getString() : "";
            if (bar.hasValue()) {
                barValues.add(normalize(value));
            }
            if (label.isEmpty() && value.isEmpty()) {
                continue;
            }
            if (bar.hasValue() && !label.isEmpty()) {
                boolean labelShown = represented(seen, label);
                boolean valueShown = represented(seen, value);
                Component composed = Component.translatable("jade.plugin_ict_kaleidoscope.block_hud.label_value",
                        bar.label(), bar.valueText());
                if (represented(seen, composed.getString())) {
                    continue;
                } else if (labelShown && valueShown) {
                    continue;
                } else if (labelShown) {
                    addText(rows, seen, bar.valueText(), List.of());
                } else if (valueShown) {
                    addText(rows, seen, bar.label(), List.of());
                } else {
                    addText(rows, seen, composed, List.of());
                }
            } else if (bar.hasValue()) {
                addText(rows, seen, bar.valueText(), List.of());
            } else {
                addText(rows, seen, bar.label(), List.of());
            }
        }

        for (BlockHudState.PreparedLine line : card.lines) {
            addText(rows, seen, line.text(), List.of());
        }

        if (includeBottomCounter && card.bottomCounter != null) {
            String counter = card.bottomCounter.getString();
            if (!counter.isEmpty() && !barValues.contains(normalize(counter))) {
                addText(rows, seen, card.bottomCounter, List.of());
            }
        }
        return rows;
    }

    private static void addItemRow(List<Row> rows, Set<String> seen,
                                   BlockHudState.PreparedItem item, Component text) {
        boolean hasIcon = !item.stack().isEmpty();
        String plain = text.getString();
        if (plain.isEmpty()) {
            if (hasIcon) {
                rows.add(new Row(Component.empty(), List.of(item.stack())));
            }
            return;
        }
        if (represented(seen, plain) || itemLineRepresented(seen, item)) {
            return;
        }
        seen.add(normalize(plain));
        rows.add(new Row(text, hasIcon ? List.of(item.stack()) : List.of()));
    }

    /** Jade's own item storage narrates an item as "count name", not as our "name x count". */
    private static boolean itemLineRepresented(Set<String> seen, BlockHudState.PreparedItem item) {
        String label = item.label().getString();
        if (label.isEmpty() || item.count() <= 0) {
            return false;
        }
        return represented(seen, item.count() + " " + label);
    }

    private static void addText(List<Row> rows, Set<String> seen, Component text, List<ItemStack> icons) {
        String plain = text.getString();
        if (plain.isEmpty()) {
            if (!icons.isEmpty()) {
                rows.add(new Row(Component.empty(), icons));
            }
            return;
        }
        if (represented(seen, plain)) {
            return;
        }
        seen.add(normalize(plain));
        rows.add(new Row(text, icons));
    }

    /** True when the text, or just its value/label part, is already present in the tooltip. */
    private static boolean represented(Set<String> seen, String raw) {
        String normalized = normalize(raw);
        if (normalized.isEmpty()) {
            return false;
        }
        if (seen.contains(normalized)) {
            return true;
        }
        for (String line : seen) {
            if (line.endsWith(":" + normalized) || line.startsWith(normalized + ":")) {
                return true;
            }
        }
        return false;
    }

    private static void addExistingLines(Set<String> seen, String tooltipText) {
        if (tooltipText == null || tooltipText.isEmpty()) {
            return;
        }
        for (String line : LINE_SPLIT.split(tooltipText)) {
            addNormalized(seen, line);
            // Jade narration separates elements on one line with ". "; keep each element as a candidate too.
            for (String part : DOT_SPLIT.split(line)) {
                addNormalized(seen, part);
            }
        }
    }

    private static void addNormalized(Set<String> seen, String text) {
        String normalized = normalize(text);
        if (!normalized.isEmpty()) {
            seen.add(normalized);
        }
    }

    private static String normalize(String text) {
        if (text == null || text.isEmpty()) {
            return "";
        }
        int len = text.length();
        StringBuilder sb = new StringBuilder(len);
        for (int i = 0; i < len; i++) {
            char c = text.charAt(i);
            if (Character.isWhitespace(c)) continue;
            if (c == '：') c = ':';
            else if (c == '。') c = '.';
            else if (c >= 'A' && c <= 'Z') c = (char) (c + 32);
            else if (c > 0x7F) c = Character.toLowerCase(c);
            sb.append(c);
        }
        int end = sb.length();
        while (end > 0 && sb.charAt(end - 1) == '.') {
            end--;
        }
        return end == sb.length() ? sb.toString() : sb.substring(0, end);
    }

    private static void appendItemText(MutableComponent target, BlockHudState.PreparedItem item) {
        if (!item.label().getString().isEmpty()) {
            if (!target.getString().isEmpty()) {
                target.append(" ");
            }
            target.append(item.label());
        }
        if (!item.countText().isEmpty()) {
            if (!target.getString().isEmpty()) {
                target.append(" ");
            }
            target.append(item.countText());
        }
    }
}
