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
        for (String key : prices.keySet()) assets.put(key, new LinkedHashMap<>());
    }

    void offer(String key, Object identity, Account account) {
        Map<Object, Account> pool = assets.get(key);
        if (pool != null) pool.putIfAbsent(identity, account);
    }

    @Override public int available(int limit) {
        if (sealed || limit <= 0) return 0;
        try {
            for (Map<Object, Account> pool : assets.values()) pool.clear();
            String error = source.collect(this);
            if (error != null) {
                failure = error;
                return 0;
            }
            int possible = limit;
            for (Map.Entry<String, Integer> fee : prices.entrySet()) {
                long need = (long) possible * fee.getValue();
                long total = 0;
                for (Account account : assets.get(fee.getKey()).values()) {
                    total += Math.max(0, account.balance());
                    if (total >= need) break;
                }
                if (total < need) {
                    possible = (int) (total / fee.getValue());
                    failure = MagicCost.unit(fee.getKey()) + "不足";
                    if (possible == 0) break;
                }
            }
            return possible;
        } catch (RuntimeException | LinkageError unavailable) {
            failure = "魔法资源离线";
            return 0;
        }
    }

    @Override public boolean commit(int count) {
        if (sealed || count <= 0 || available(count) != count) return false;
        sealed = true;
        try {
            for (Map.Entry<String, Integer> fee : prices.entrySet()) {
                long due = (long) count * fee.getValue();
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
