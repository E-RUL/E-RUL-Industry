package com.erul.industry;

import java.util.Map;
import java.util.TreeMap;

/** A pending payment keeps its refund space until GT accepts the whole batch. */
final class MagicReserve {
    interface Supply {
        /** Both operations return the actual number of units. Simulation cannot mutate the source. */
        int extract(int wanted, boolean simulate);
    }

    private final Map<String, Integer> stock = new TreeMap<>();
    private final Map<String, Integer> pending = new TreeMap<>();
    private final Runnable dirty;
    MagicReserve(Runnable dirty) { this.dirty = dirty; }

    Map<String, Integer> entries() { return stock; }
    int room(String key, int capacity) {
        return capacity - stock.getOrDefault(key, 0) - pending.getOrDefault(key, 0);
    }
    private static void adjust(Map<String, Integer> map, String key, int delta) {
        int after = Math.addExact(map.getOrDefault(key, 0), delta);
        if (after == 0) map.remove(key);
        else map.put(key, after);
    }
    void deposit(String key, int amount, int capacity) {
        if (amount <= 0 || amount > room(key, capacity)) return;
        adjust(stock, key, amount);
        dirty.run();
    }

    MagicLedger.Account account(String key, int capacity, Supply supply) {
        return new MagicLedger.Account() {
            @Override public int balance() {
                if (supply == null) return stock.getOrDefault(key, 0);
                int space = room(key, capacity);
                return space > 0 ? Math.min(space, supply.extract(space, true)) : 0;
            }
            @Override public boolean take(int amount) {
                if (amount <= 0) return false;
                if (supply != null) {
                    if (room(key, capacity) < amount) return false;
                    int paid = supply.extract(amount, false);
                    // A partial AE extraction is still real material. Keep it locally, fail this ticket.
                    deposit(key, paid, capacity);
                    if (paid != amount) return false;
                }
                if (stock.getOrDefault(key, 0) < amount) return false;
                adjust(stock, key, -amount);
                adjust(pending, key, amount);
                dirty.run();
                return true;
            }
            @Override public void refund(int amount) {
                adjust(pending, key, -amount);
                adjust(stock, key, amount);
                dirty.run();
            }
            @Override public void finish(int amount) { adjust(pending, key, -amount); }
        };
    }
}
