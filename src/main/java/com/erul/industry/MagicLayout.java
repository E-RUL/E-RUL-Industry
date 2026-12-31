package com.erul.industry;

import java.math.BigDecimal;
import java.util.Locale;

/** NEI coordinates, in GUI pixels. Consecutive slots are the real GT items followed by the fluids. */
final class MagicLayout {
    static final int WIDTH = 186, LIMIT = 198;
    final Side inputs, outputs;
    final int height, arrow;

    MagicLayout(int itemsIn, int fluidsIn, int itemsOut, int fluidsOut) {
        inputs = new Side(itemsIn, fluidsIn);
        outputs = new Side(itemsOut, fluidsOut);
        height = 12 + Math.max(inputs.rows, outputs.rows) * 18;
        int start = (WIDTH - 32 - inputs.width - outputs.width) / 2;
        arrow = start + inputs.width + 6;
        inputs.place(start, height);
        outputs.place(arrow + 26, height);
    }

    static final class Side {
        final int items, fluids, columns, rows, width;
        private int left, top;

        Side(int items, int fluids) {
            this.items = items;
            this.fluids = fluids;
            columns = items == 9 ? 3 : Math.min(4, items);
            rows = (items == 0 ? 0 : (items + columns - 1) / columns) + (fluids == 0 ? 0 : 1);
            width = 18 * Math.max(columns, fluids);
        }

        void place(int x, int height) {
            left = x;
            top = (height - rows * 18) / 2;
        }

        int x(int i) {
            int col = i < items ? i % columns : i - items;
            int count = i < items ? Math.min(columns, items - i + col) : fluids;
            return left + width / 2 - count * 9 + col * 18;
        }

        int y(int i) { return top + (i < items ? i / columns : rows - 1) * 18; }
    }

    static String quantity(int amount, boolean vis) {
        return vis ? BigDecimal.valueOf(amount, 2).stripTrailingZeros().toPlainString()
            : String.format(Locale.ROOT, "%,d", amount);
    }

    /** Pack each group independently. The reserved margin also keeps the NEI overlay button clear. */
    static final class Charges {
        final int[] x, y;
        final float scale;
        final int rows;

        Charges(int[] widths, int firstVis, int available) {
            x = new int[widths.length];
            y = new int[widths.length];
            int count = 0;
            float factor = 1;
            for (;;) {
                int cursor = 0;
                count = 0;
                for (int i = 0; i < widths.length; i++) {
                    if (i == 0 || i == firstVis || (cursor + widths[i]) * factor > WIDTH - 22) {
                        count++;
                        cursor = 28;
                    }
                    x[i] = cursor;
                    y[i] = (count - 1) * 19;
                    cursor += widths[i] + 5;
                }
                if (count * 19 * factor <= available || factor <= .5f) break;
                factor -= .125f;
            }
            rows = count;
            scale = count == 0 ? 1 : Math.min(factor, Math.max(1, available) / (19f * count));
        }
    }
}
