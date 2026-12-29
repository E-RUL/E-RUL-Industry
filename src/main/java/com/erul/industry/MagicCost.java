package com.erul.industry;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Per-operation prices, kept separate from GT inputs. A builder is never retained by a recipe. */
final class MagicCost {
    static final String LP = "lp", MANA = "mana", ALTAR = "altar", PSI = "psi";
    static final String ESSENCE = "e.", VIS = "v.";
    private final Map<String, Integer> amounts = new LinkedHashMap<>();
    private final List<String> notes = new ArrayList<>();
    private int tier;

    MagicCost essentia(String tag, int amount) { return add(ESSENCE + tag(tag), amount); }
    MagicCost vis(String tag, int amount) { return visCenti(tag, Math.multiplyExact(amount, 100)); }
    MagicCost visCenti(String tag, int amount) { return add(VIS + tag(tag), amount); }
    MagicCost lp(int amount) { return add(LP, amount); }
    MagicCost lp(int amount, int level) {
        if (level < 1 || level > 6) throw new IllegalArgumentException("blood orb tier " + level);
        lp(amount);
        tier = Math.max(tier, level);
        return this;
    }
    MagicCost mana(int amount) { return add(MANA, amount); }
    MagicCost altar(int amount) { return add(ALTAR, amount); }
    MagicCost note(String text) {
        if (text != null && !text.trim().isEmpty()) notes.add(text.trim());
        return this;
    }

    private static String tag(String tag) {
        if (tag == null || tag.trim().isEmpty()) throw new IllegalArgumentException("Aspect tag");
        return tag;
    }
    private MagicCost add(String key, int n) {
        if (n < 0) throw new IllegalArgumentException(key);
        if (n > 0) amounts.put(key, Math.addExact(amounts.getOrDefault(key, 0), n));
        return this;
    }

    Price freeze() { return new Price(this); }

    static String unit(String kind) {
        if (kind.startsWith(ESSENCE)) return "源质 " + kind.substring(2);
        if (kind.startsWith(VIS)) return "厘Vis " + kind.substring(2);
        if (LP.equals(kind)) return "LP";
        if (MANA.equals(kind)) return "Mana";
        if (ALTAR.equals(kind)) return "祭坛能量";
        return "虚能 Ψ";
    }

    /** Round up once per resource family and operation. No free fractional runs at high parallel. */
    static final class Price {
        final Map<String, Integer> normal, replacement;
        final List<String> notes;
        final int tier;

        private Price(MagicCost source) {
            normal = Collections.unmodifiableMap(new LinkedHashMap<>(source.amounts));
            tier = source.tier;
            notes = Collections.unmodifiableList(new ArrayList<>(source.notes));
            replacement = substitute(normal);
        }

        Map<String, Integer> fees(int mask, boolean psi) {
            if (mask == 0) return psi ? replacement : normal;
            Map<String, Integer> due = new LinkedHashMap<>(normal);
            due.keySet().removeIf(key -> (mask & 1) != 0 && key.startsWith(ESSENCE)
                || (mask & 2) != 0 && key.equals(LP)
                || (mask & 4) != 0 && key.equals(MANA)
                || (mask & 8) != 0 && key.equals(ALTAR));
            return psi ? substitute(due) : due;
        }

        private static Map<String, Integer> substitute(Map<String, Integer> normal) {
            long essentia = 0, vis = 0;
            for (Map.Entry<String, Integer> entry : normal.entrySet()) {
                if (entry.getKey().startsWith(ESSENCE)) essentia += entry.getValue();
                if (entry.getKey().startsWith(VIS)) vis += entry.getValue();
            }
            int psi = Math.toIntExact(ceil(essentia, 8) + ceil(vis, 1000)
                + ceil(normal.getOrDefault(LP, 0), 10000)
                + ceil(normal.getOrDefault(MANA, 0), 50000)
                + ceil(normal.getOrDefault(ALTAR, 0), 1000));
            return psi > 0 ? Collections.singletonMap(PSI, psi) : Collections.emptyMap();
        }
        private static long ceil(long value, int divisor) {
            return (value + divisor - 1) / divisor;
        }
    }
}
