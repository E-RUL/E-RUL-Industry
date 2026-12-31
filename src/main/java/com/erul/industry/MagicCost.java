package com.erul.industry;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Per-operation prices, kept separate from GT inputs. A builder is never retained by a recipe. */
final class MagicCost {
    static final String LP = "lp", MANA = "mana", ALTAR = "altar";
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

    Price freeze() { return freeze(0); }
    Price freeze(int ticks) { return new Price(this, ticks); }

    static String aspectName(String tag) {
        if (MagicWorks.loaded(0)) {
            thaumcraft.api.aspects.Aspect aspect = thaumcraft.api.aspects.Aspect.getAspect(tag);
            if (aspect != null) return aspect.getLocalizedDescription();
        }
        return tag;
    }

    static String unit(String kind) {
        if (kind.startsWith(ESSENCE)) return "源质 " + aspectName(kind.substring(2));
        if (kind.startsWith(VIS)) return "厘Vis " + aspectName(kind.substring(2));
        if (LP.equals(kind)) return "LP";
        if (MANA.equals(kind)) return "Mana";
        if (ALTAR.equals(kind)) return "祭坛能量";
        return "资源";
    }

    static final class Price {
        final Map<String, Integer> normal;
        final List<String> notes;
        final int tier;

        final int registeredTicks;

        private Price(MagicCost source, int ticks) {
            registeredTicks = ticks;
            normal = Collections.unmodifiableMap(new LinkedHashMap<>(source.amounts));
            tier = source.tier;
            notes = Collections.unmodifiableList(new ArrayList<>(source.notes));
        }

        Map<String, Integer> fees(int mask) {
            if (mask == 0) return normal;
            Map<String, Integer> due = new LinkedHashMap<>(normal);
            due.keySet().removeIf(key -> (mask & 1) != 0 && key.startsWith(ESSENCE)
                || (mask & 2) != 0 && key.equals(LP)
                || (mask & 4) != 0 && key.equals(MANA)
                || (mask & 8) != 0 && key.equals(ALTAR));
            return due;
        }
    }
}
