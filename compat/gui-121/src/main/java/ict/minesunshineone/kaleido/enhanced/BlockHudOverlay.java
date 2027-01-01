package ict.minesunshineone.kaleido.enhanced;

import ict.minesunshineone.kaleido.enhanced.wire.EnhancedConfigData;
import ict.minesunshineone.kaleido.enhanced.wire.EnhancedMath;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.util.Mth;

import static ict.minesunshineone.kaleido.enhanced.BlockHudState.*;

/** Unified Look-At Block HUD renderer for MC 1.21.1-1.21.11 (GuiGraphics). */
public final class BlockHudOverlay {
    private BlockHudOverlay() { }

    public static void receive(ClientPacketListener listener, byte[] data) {
        BlockHudState.receive(listener, data);
    }

    static void expire(ClientPacketListener listener) {
        BlockHudState.expire(listener);
    }

    public static void clear(ClientPacketListener listener) {
        BlockHudState.clear(listener);
    }

    public static void render(GuiGraphics graphics) {
        EnhancedConfigData config = EnhancedConfig.get();
        if (!config.blockHudEnabled || isHandledByJade()) {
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
        int screenW = graphics.guiWidth();
        int screenH = graphics.guiHeight();
        int cardW = card.cardW();
        int cardH = card.cardH();

        int cardX = Mth.clamp(screenW / 2 + 16 + config.blockHudOffsetX, 8, Math.max(8, screenW - cardW - 8));
        int cardY = Mth.clamp((screenH - cardH) / 2 + config.blockHudOffsetY, 8, Math.max(8, screenH - cardH - 8));

        GuiCompat.nextStratum(graphics);

        graphics.fill(cardX + 2, cardY + 2, cardX + cardW + 2, cardY + cardH + 2, scaleAlpha(0x45000000, alpha));
        graphics.fill(cardX, cardY, cardX + cardW, cardY + cardH, scaleAlpha(CARD_BG, alpha));
        drawOutline(graphics, cardX, cardY, cardW, cardH, scaleAlpha(CARD_BORDER, alpha));
        graphics.fill(cardX + 1, cardY + 1, cardX + cardW - 1, cardY + 3, scaleAlpha(card.accentColor, alpha));

        int curY = cardY + PAD_Y;
        int innerX = cardX + PAD_X;
        int innerRight = cardX + cardW - PAD_X;

        graphics.drawString(font, card.displayTitle(), innerX, curY, scaleAlpha(TITLE_COLOR, alpha));
        if (card.subtitle != null) {
            graphics.drawString(font, card.subtitle, innerRight - card.subtitleWidth(), curY, scaleAlpha(SUBTITLE_COLOR, alpha));
        }
        curY += HEADER_HEIGHT;

        if (card.hasBody()) {
            graphics.fill(innerX, curY, innerRight, curY + 1, scaleAlpha(DIVIDER_COLOR, alpha));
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
                    graphics.drawString(font, card.itemTrimmedName(itemIndex), innerX + 20, textY, scaleAlpha(ITEM_NAME_COLOR, alpha));
                    if (!item.countText().isEmpty()) {
                        graphics.drawString(font, item.countText(), innerRight - card.itemCountWidth(itemIndex), textY,
                                scaleAlpha(ITEM_COUNT_COLOR, alpha));
                    }
                    curY += ROW_HEIGHT + 2;
                }
            }

            int barW = innerRight - innerX;
            for (int i = 0; i < card.bars.size(); i++) {
                PreparedBar bar = card.bars.get(i);
                graphics.drawString(font, card.barDisplayLabel(i), innerX, curY, scaleAlpha(ITEM_NAME_COLOR, alpha));
                if (bar.hasValue()) {
                    graphics.drawString(font, bar.valueText(), innerRight - card.barValueWidth(i), curY,
                            scaleAlpha(SUBTITLE_COLOR, alpha));
                }
                int barY = curY + 10;
                graphics.fill(innerX, barY, innerX + barW, barY + 5, scaleAlpha(BAR_BG, alpha));
                drawOutline(graphics, innerX, barY, barW, 5, scaleAlpha(BAR_BORDER, alpha));
                int fillW = Math.round((barW - 2) * bar.progress());
                if (fillW > 0) {
                    graphics.fill(innerX + 1, barY + 1, innerX + 1 + fillW, barY + 4, scaleAlpha(bar.fillColor(), alpha));
                }
                curY += 18;
            }

            for (int i = 0; i < card.lines.size(); i++) {
                PreparedLine line = card.lines.get(i);
                graphics.drawString(font, card.lineDisplayText(i), innerX, curY, scaleAlpha(line.color(), alpha));
                curY += 11;
            }
        }

        if (config.blockHudBottomCounter && card.bottomCounter != null) {
            int counterW = card.bottomCounterWidth();
            int counterX = (screenW - counterW) / 2;
            int counterY = screenH - 52;
            graphics.fill(counterX - 6, counterY - 3, counterX + counterW + 6, counterY + 11, scaleAlpha(0xB8141418, alpha));
            drawOutline(graphics, counterX - 6, counterY - 3, counterW + 12, 14, scaleAlpha(0x703A3A44, alpha));
            graphics.drawString(font, card.bottomCounter, counterX, counterY, scaleAlpha(BOTTOM_COUNTER_COLOR, alpha));
        }
    }

    private static void renderItemIcon(GuiGraphics graphics, Font font, PreparedItem item,
                                       int x, int y, boolean drawGridCount, float alpha) {
        if (item.spriteTexture() != null) {
            int tint = item.tintColor() != -1 ? (0xFF000000 | (item.tintColor() & 0x00FFFFFF)) : 0xFFFFFFFF;
            GuiCompat.blitTinted(graphics, item.spriteTexture(), x, y, 0.0f, 0.0f, 16, 16, 16, 16, scaleAlpha(tint, alpha));
            if (drawGridCount && !item.gridCountText().isEmpty()) {
                String c = item.gridCountText();
                graphics.drawString(font, c, x + 17 - font.width(c), y + 9, scaleAlpha(0xFFFFFFFF, alpha));
            }
            return;
        }
        if (!item.stack().isEmpty()) {
            graphics.renderFakeItem(item.stack(), x, y);
            if (drawGridCount && !item.gridCountText().isEmpty()) {
                graphics.renderItemDecorations(font, item.stack(), x, y, item.gridCountText());
            }
        }
    }

    private static void drawOutline(GuiGraphics graphics, int x, int y, int w, int h, int color) {
        graphics.fill(x, y, x + w, y + 1, color);
        graphics.fill(x, y + h - 1, x + w, y + h, color);
        graphics.fill(x, y + 1, x + 1, y + h - 1, color);
        graphics.fill(x + w - 1, y + 1, x + w, y + h - 1, color);
    }

    private static int scaleAlpha(int argb, float factor) {
        return EnhancedMath.scaleArgbAlpha(argb, factor);
    }
}
