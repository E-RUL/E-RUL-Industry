package com.erul.industry;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** One server-thread ticket. Each debit is bound to the actual account, even after a hatch disconnect. */
final class MagicLedger implements FactoryCharge {
    interface Account {
        int balance();
        boolean take(int amount);
        void refund(int amount);
        default void finish(int amount) {}
    }

    interface Source {
        /** Re-enumerate live, authorized accounts on both preview and commit. */
        String collect(MagicLedger ticket);
    }

    private static final class Debit {
        final Account account;
        final int amount;
        Debit(Account account, int amount) { this.account = account; this.amount = amount; }
    }

    private final Map<String, Integer> prices;
    private final Map<String, Map<Object, Account>> assets = new LinkedHashMap<>();
    private final List<Debit> taken = new ArrayList<>();
    private final Source source;
    private String failure = "魔法资源不足";
    private boolean sealed;

    MagicLedger(Map<String, Integer> prices, Source source) {
        this.prices = prices;
        this.source = source;
        for (String key : prices.keySet()) {
            assets.computeIfAbsent(key, ignored -> new LinkedHashMap<>());
            if (primalVis(key)) assets.computeIfAbsent(essence(key), ignored -> new LinkedHashMap<>());
        }
    }

    void offer(String key, Object identity, Account account) {
        Map<Object, Account> pool = assets.get(key);
        if (pool != null) pool.putIfAbsent(identity, account);
    }

    java.util.Set<String> keys() { return assets.keySet(); }
    private static boolean primalVis(String key) {
        if (!key.startsWith(MagicCost.VIS)) return false;
        switch (key.substring(2)) {
            case "aer": case "terra": case "ignis": case "aqua": case "ordo": case "perditio": return true;
            default: return false;
        }
    }
    private static String essence(String vis) { return MagicCost.ESSENCE + vis.substring(2); }

    // Prices have already had relic waivers applied. Only a batch's remaining centi-Vis is rounded.
    private final Map<String, Long> bill = new LinkedHashMap<>();
    private boolean plan(int count, Map<String, Long> balances) {
        bill.clear();
        for (Map.Entry<String, Integer> fee : prices.entrySet()) {
            String key = fee.getKey();
            long due = (long) count * fee.getValue();
            if (primalVis(key)) {
                long paid = Math.min(due, balances.get(key));
                if (paid < due) bill.merge(essence(key), (due - paid + 99) / 100, Math::addExact);
                due = paid;
            }
            if (due > 0) bill.merge(key, due, Math::addExact);
        }
        for (Map.Entry<String, Long> line : bill.entrySet()) {
            long missing = line.getValue() - balances.get(line.getKey());
            if (missing > 0) {
                failure = MagicCost.unit(line.getKey()) + " 缺 " + missing;
                return false;
            }
        }
        return true;
    }

    @Override public int available(int limit) {
        if (sealed || limit <= 0) return 0;
        try {
            for (Map<Object, Account> pool : assets.values()) pool.clear();
            String error = source.collect(this);
            if (error != null) { failure = error; return 0; }
            Map<String, Long> balances = new LinkedHashMap<>();
            for (String key : keys()) {
                long total = 0;
                for (Account account : assets.get(key).values()) total += Math.max(0, account.balance());
                balances.put(key, total);
            }
            if (plan(limit, balances)) return limit;
            int lo = 0, hi = limit;
            while (hi - lo > 1) {
                int mid = lo + (hi - lo) / 2;
                if (plan(mid, balances)) lo = mid;
                else hi = mid;
            }
            return lo;
        } catch (RuntimeException | LinkageError unavailable) {
            failure = "魔法资源离线";
            return 0;
        }
    }

    @Override public boolean commit(int count) {
        if (sealed || count <= 0 || available(count) != count) return false;
        sealed = true;
        try {
            for (Map.Entry<String, Long> fee : bill.entrySet()) {
                long due = fee.getValue();
                for (Account account : assets.get(fee.getKey()).values()) {
                    int part = (int) Math.min(due, Math.max(0, account.balance()));
                    if (part == 0) continue;
                    if (!account.take(part)) break;
                    taken.add(new Debit(account, part));
                    due -= part;
                    if (due == 0) break;
                }
                if (due != 0) {
                    failure = MagicCost.unit(fee.getKey()) + "扣款失败";
                    rollback();
                    return false;
                }
            }
            return true;
        } catch (RuntimeException | LinkageError unavailable) {
            failure = "魔法结算失败";
            rollback();
            return false;
        }
    }

    @Override public void rollback() {
        sealed = true;
        for (int i = taken.size() - 1; i >= 0; --i) {
            Debit debit = taken.get(i);
            try {
                debit.account.refund(debit.amount);
                taken.remove(i);
            } catch (RuntimeException | LinkageError unavailable) {
                // Continue restoring the other resources. A subsequent rollback retries only this one.
                failure = "魔法资源返还异常";
            }
        }
    }

    @Override public void finish() {
        sealed = true;
        for (Debit debit : taken) debit.account.finish(debit.amount);
        taken.clear();
        assets.clear();
    }

    @Override public String reason() { return failure; }
}
