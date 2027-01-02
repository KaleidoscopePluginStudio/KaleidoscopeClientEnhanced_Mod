package ict.minesunshineone.kaleido.enhanced;

import ict.minesunshineone.kaleido.enhanced.wire.EnhancedConfigData;
import ict.minesunshineone.kaleido.enhanced.wire.EnhancedMath;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.util.Mth;

import static ict.minesunshineone.kaleido.enhanced.BlockHudState.*;

/** Unified Look-At Block HUD renderer across MC 1.21-26.3. */
public final class BlockHudOverlay {
    private BlockHudOverlay() { }

    public static void render(Object graphics) {
        EnhancedConfigData config = EnhancedConfig.get();
        if (!config.blockHudEnabled || isHandledByViewer()) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        PreparedCard card = BlockHudState.currentCard(mc);
        if (card == null) {
            return;
        }
        float alpha = BlockHudState.advanceAlpha();
        if (alpha <= 0.02f) {
            return;
        }

        Font font = mc.font;
        card.ensureLayout(font);
        int screenW = GuiDraw.width(graphics);
        int screenH = GuiDraw.height(graphics);
        int cardW = card.cardW();
        int cardH = card.cardH();

        int cardX = Mth.clamp(screenW / 2 + 16 + config.blockHudOffsetX, 8, Math.max(8, screenW - cardW - 8));
        int cardY = Mth.clamp((screenH - cardH) / 2 + config.blockHudOffsetY, 8, Math.max(8, screenH - cardH - 8));

        GuiDraw.nextStratum(graphics);

        GuiDraw.fill(graphics, cardX + 2, cardY + 2, cardX + cardW + 2, cardY + cardH + 2, scaleAlpha(0x45000000, alpha));
        GuiDraw.fill(graphics, cardX, cardY, cardX + cardW, cardY + cardH, scaleAlpha(CARD_BG, alpha));
        GuiDraw.outline(graphics, cardX, cardY, cardW, cardH, scaleAlpha(CARD_BORDER, alpha));
        GuiDraw.fill(graphics, cardX + 1, cardY + 1, cardX + cardW - 1, cardY + 3, scaleAlpha(card.accentColor, alpha));

        int curY = cardY + PAD_Y;
        int innerX = cardX + PAD_X;
        int innerRight = cardX + cardW - PAD_X;

        GuiDraw.text(graphics, font, card.displayTitle(), innerX, curY, scaleAlpha(TITLE_COLOR, alpha));
        if (card.subtitle != null) {
            GuiDraw.text(graphics, font, card.subtitle, innerRight - card.subtitleWidth(), curY, scaleAlpha(SUBTITLE_COLOR, alpha));
        }
        curY += HEADER_HEIGHT;

        if (card.hasBody()) {
            GuiDraw.fill(graphics, innerX, curY, innerRight, curY + 1, scaleAlpha(DIVIDER_COLOR, alpha));
            curY += 5;

            int idx = 0;
            int itemCount = card.items.size();
            while (idx < itemCount) {
                if (card.items.get(idx).compactGrid()) {
                    int start = idx;
                    while (idx < itemCount && card.items.get(idx).compactGrid()) {
                        idx++;
                    }
                    int count = idx - start;
                    for (int k = 0; k < count; k++) {
                        int col = k % GRID_COLS;
                        int row = k / GRID_COLS;
                        renderItemIcon(graphics, font, card.items.get(start + k),
                                innerX + col * GRID_CELL, curY + row * GRID_CELL, true, alpha);
                    }
                    int rows = (count + GRID_COLS - 1) / GRID_COLS;
                    curY += rows * GRID_CELL + 2;
                } else {
                    int itemIndex = idx++;
                    PreparedItem item = card.items.get(itemIndex);
                    renderItemIcon(graphics, font, item, innerX, curY, false, alpha);
                    int textY = curY + 4;
                    GuiDraw.text(graphics, font, card.itemTrimmedName(itemIndex), innerX + 20, textY, scaleAlpha(ITEM_NAME_COLOR, alpha));
                    if (!item.countText().isEmpty()) {
                        GuiDraw.text(graphics, font, item.countText(), innerRight - card.itemCountWidth(itemIndex), textY,
                                scaleAlpha(ITEM_COUNT_COLOR, alpha));
                    }
                    curY += ROW_HEIGHT + 2;
                }
            }

            int barW = innerRight - innerX;
            for (int i = 0; i < card.bars.size(); i++) {
                PreparedBar bar = card.bars.get(i);
                GuiDraw.text(graphics, font, card.barDisplayLabel(i), innerX, curY, scaleAlpha(ITEM_NAME_COLOR, alpha));
                if (bar.hasValue()) {
                    GuiDraw.text(graphics, font, bar.valueText(), innerRight - card.barValueWidth(i), curY,
                            scaleAlpha(SUBTITLE_COLOR, alpha));
                }
                int barY = curY + 10;
                GuiDraw.fill(graphics, innerX, barY, innerX + barW, barY + 5, scaleAlpha(BAR_BG, alpha));
                GuiDraw.outline(graphics, innerX, barY, barW, 5, scaleAlpha(BAR_BORDER, alpha));
                int fillW = Math.round((barW - 2) * bar.progress());
                if (fillW > 0) {
                    GuiDraw.fill(graphics, innerX + 1, barY + 1, innerX + 1 + fillW, barY + 4, scaleAlpha(bar.fillColor(), alpha));
                }
                curY += 18;
            }

            for (int i = 0; i < card.lines.size(); i++) {
                PreparedLine line = card.lines.get(i);
                GuiDraw.text(graphics, font, card.lineDisplayText(i), innerX, curY, scaleAlpha(line.color(), alpha));
                curY += 11;
            }
        }

        if (config.blockHudBottomCounter && card.bottomCounter != null) {
            int counterW = card.bottomCounterWidth();
            int counterX = (screenW - counterW) / 2;
            int counterY = screenH - 52;
            GuiDraw.fill(graphics, counterX - 6, counterY - 3, counterX + counterW + 6, counterY + 11, scaleAlpha(0xB8141418, alpha));
            GuiDraw.outline(graphics, counterX - 6, counterY - 3, counterW + 12, 14, scaleAlpha(0x703A3A44, alpha));
            GuiDraw.text(graphics, font, card.bottomCounter, counterX, counterY, scaleAlpha(BOTTOM_COUNTER_COLOR, alpha));
        }
    }

    private static void renderItemIcon(Object graphics, Font font, PreparedItem item,
                                       int x, int y, boolean drawGridCount, float alpha) {
        if (item.spriteTexture() != null) {
            int tint = item.tintColor() != -1 ? (0xFF000000 | (item.tintColor() & 0x00FFFFFF)) : 0xFFFFFFFF;
            GuiDraw.blitTinted(graphics, item.spriteTexture(), x, y, 0.0f, 0.0f, 16, 16, 16, 16, scaleAlpha(tint, alpha));
            if (drawGridCount && !item.gridCountText().isEmpty()) {
                String c = item.gridCountText();
                GuiDraw.text(graphics, font, c, x + 17 - font.width(c), y + 9, scaleAlpha(0xFFFFFFFF, alpha));
            }
            return;
        }
        if (!item.stack().isEmpty()) {
            GuiDraw.fakeItem(graphics, item.stack(), x, y);
            if (drawGridCount && !item.gridCountText().isEmpty()) {
                GuiDraw.itemDecorations(graphics, font, item.stack(), x, y, item.gridCountText());
            }
        }
    }

    private static int scaleAlpha(int argb, float factor) {
        return EnhancedMath.scaleArgbAlpha(argb, factor);
    }
}
