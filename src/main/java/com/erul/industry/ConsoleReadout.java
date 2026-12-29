package com.erul.industry;

import java.util.Arrays;
import java.util.regex.Pattern;

/** One viewer's GT window properties. A changed line costs one short per changed
 * UTF-16 code unit and a length commit. The fault revision always arrives last. */
final class ConsoleReadout {
    static final int FLAGS = 0, ELAPSED = 1, DURATION = 2, POWER = 3, POWER_HIGH = 4;
    static final int ENERGY = 5, TIER = 6, ITEM_IN = 7, ITEM_OUT = 8, FLUID_IN = 9, FLUID_OUT = 10;
    static final int PORT = 11, BEAM_OUT = 12, COMBS = 13, CORE = 14, COIL = 15, RECOVERY = 16, LOAD = 17;
    static final int FIELD = 18, FAULT = FIELD + 9;
    static final int FORMED = 1, ENABLED = 2, ACTIVE = 4, MOVING = 8;
    static final int STATUS = 0, ALERT = 1, FIRST_LINE = 2, FIRST_ERROR = FIRST_LINE + 18;
    private static final int TEXT_BASE = 256, STRIDE = 256, LIMIT = STRIDE - 1;
    private static final Pattern COLOR = Pattern.compile("§.");

    final int[] values = new int[FAULT + FaultList.SIZE];
    final String[] text = new String[FIRST_ERROR + 6];
    private char[][] pending;

    ConsoleReadout() { Arrays.fill(text, ""); }

    boolean has(int flag) { return (values[FLAGS] & flag) != 0; }
    long power() { return ((long)values[POWER_HIGH] << 32) | (values[POWER] & 0xffffffffL); }
    double fraction() {
        if (values[DURATION] <= 0) return 0;
        return Math.max(0, Math.min(1, (double)values[ELAPSED] / values[DURATION]));
    }

    void line(int row, String value) {
        if (value == null) return;
        String clean = COLOR.matcher(value).replaceAll("").replace('\n', ' ').replace('\r', ' ').trim();
        text[row] = clean.length() > LIMIT ? clean.substring(0, LIMIT - 1) + "…" : clean;
    }

    interface Sink { void send(int id, int value); }

    void changes(ConsoleReadout before, Sink sink) {
        for (int row = 0; row < text.length; row++) {
            String next = text[row], old = before == null ? "" : before.text[row];
            if (old.equals(next)) continue;
            int start = TEXT_BASE + row * STRIDE;
            for (int i = 0; i < next.length(); i++) {
                if (i >= old.length() || old.charAt(i) != next.charAt(i)) sink.send(start + i, next.charAt(i));
            }
            sink.send(start + LIMIT, next.length());
        }
        for (int i = 0; i < values.length; i++) {
            int value = values[i];
            if (before != null && value == before.values[i]) continue;
            sink.send(2 * i, value & 65535);
            sink.send(2 * i + 1, value >>> 16);
        }
    }

    boolean receive(int id, int value) {
        if (id < 0) return false;
        if (id >= TEXT_BASE) {
            int row = (id - TEXT_BASE) / STRIDE, offset = (id - TEXT_BASE) % STRIDE;
            if (row >= text.length) return false;
            if (pending == null) pending = new char[text.length][LIMIT];
            if (offset < LIMIT) pending[row][offset] = (char)value;
            else if (value >= 0 && value <= LIMIT) text[row] = new String(pending[row], 0, value);
            return false;
        }
        int i = id / 2;
        if (i >= values.length) return false;
        if ((id & 1) == 0) {
            values[i] = value & 65535;
            return false;
        }
        values[i] |= value << 16;
        return i == values.length - 1 && values[i] != 0;
    }
}
