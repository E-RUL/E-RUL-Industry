package com.erul.industry;

import gregtech.api.metatileentity.implementations.MTEMultiBlockBase;
import gregtech.api.recipe.RecipeMap;
import java.util.*;

/** Server-thread leases. A hatch may serve more than one controller. A mirror is not a second ledger. */
final class JingweiNetwork {
    private static final RecipeMap<?>[] NONE = new RecipeMap<?>[0];
    private static final class Link {
        final JingweiHatch port;
        final Object source;
        RecipeMap<?>[] maps;
        long last;
        Link(JingweiHatch port, Object source) { this.port = port; this.source = source; }
        boolean live(Jingwei owner, long now) {
            if (now < last || now - last >= 60 || !port.live() || port != owner && !owner.mirrors.contains(port)) return false;
            if (!(source instanceof MTEMultiBlockBase)) return true;
            MTEMultiBlockBase machine = (MTEMultiBlockBase) source;
            return machine.mMachine && machine.isValid() && machine.mDualInputHatches.contains(port);
        }
    }
    private final Jingwei owner;
    private final List<Link> links = new ArrayList<>();
    private RecipeMap<?>[] maps = NONE;
    private long recipes, settleUntil, budgetTick = Long.MIN_VALUE, observed = Long.MIN_VALUE;
    private int cursor = -1, budget;
    private boolean factories;
    long generation;

    JingweiNetwork(Jingwei owner) { this.owner = owner; }
    RecipeMap<?>[] maps() { return maps; }
    boolean factories() { return factories; }
    void reset() {
        links.clear();
        factories = false;
        owner.known.clear();
        maps = NONE;
        settleUntil = 0;
        budgetTick = observed = Long.MIN_VALUE;
        rescan();
    }
    void rescan() {
        generation++;
        recipes = Jingwei.recipeEpoch;
        cursor = 0;
        owner.refreshPlans();
        owner.version++;
    }
    void changed(JingweiPattern pattern) {
        if (pattern.current(owner)) return;
        if (maps.length == 0 || prepared(pattern)) return;
        cursor = cursor < 0 ? pattern.slot : Math.min(cursor, pattern.slot);
    }
    void disconnect(JingweiHatch port) {
        if (links.removeIf(link -> link.port == port) && owner.live()) rebuild(owner.tick());
    }
    void heartbeat(JingweiHatch port, Object source, RecipeMap<?>[] supported) {
        if (source == null) return;
        long now = owner.tick();
        Link found = null;
        for (Link link : links) if (link.port == port && link.source == source) { found = link; break; }
        if (supported == null || supported.length == 0) {
            if (found != null) { links.remove(found); rebuild(now); }
            return;
        }
        if (found == null) {
            found = new Link(port, source);
            links.add(found);
        }
        found.last = now;
        if (Arrays.equals(found.maps, supported)) return;
        found.maps = supported.clone();
        // Let peers report their full table set before the first caller can take an ambiguous order.
        if (source instanceof MegaIndustry) settleUntil = now + 20;
        rebuild(now);
    }
    // Some native processing logic supplies a map only during a recipe check, not via a watcher.
    void observe(JingweiHatch port, RecipeMap<?> map) {
        scanNative(owner.tick());
        for (Link link : links) {
            if (link.port != port) continue;
            if (link.source == map) { link.last = owner.tick(); return; }
            for (RecipeMap<?> offered : link.maps) if (offered == map) return;
        }
        heartbeat(port, map, new RecipeMap<?>[]{map});
    }
    private void rebuild(long now) {
        boolean active = false;
        for (Link link : links) if (link.source instanceof MegaIndustry) { active = true; break; }
        if (active != factories) {
            factories = active;
            owner.refreshPlans();
        }
        SortedMap<String, RecipeMap<?>> available = new TreeMap<>();
        for (Link link : links) for (RecipeMap<?> map : link.maps)
            if (map != null) available.put(map.unlocalizedName, map);
        RecipeMap<?>[] next = available.values().toArray(NONE);
        if (Arrays.equals(next, maps)) return;
        maps = next;
        owner.known.clear();
        Collections.addAll(owner.known, maps);
        rescan();
        if (!owner.mirrors.isEmpty()) settleUntil = Math.max(settleUntil, now + 20);
        owner.schedule();
    }
    JingweiHatch endpoint(RecipeMap<?> map) {
        long now = owner.tick();
        if (now < settleUntil) return null;
        for (Link link : links) for (RecipeMap<?> offered : link.maps)
            if (offered == map && link.live(owner, now)) return link.port;
        return null;
    }
    boolean serves(JingweiHatch port, RecipeMap<?> map) {
        long now = owner.tick();
        if (now < settleUntil) return false;
        for (Link link : links) {
            if (link.port != port) continue;
            for (RecipeMap<?> offered : link.maps) if (offered == map && link.live(owner, now)) return true;
        }
        return false;
    }
    private void scanNative(long now) {
        if (observed == now) return;
        observed = now;
        owner.watchNative(this);
        for (JingweiMirror mirror : new ArrayList<>(owner.mirrors))
            if (mirror != null && mirror.master() == owner) mirror.watchNative(this);
    }
    void update(long now) {
        if (recipes != Jingwei.recipeEpoch) rescan();
        if (now % 10 == 0) {
            scanNative(now);
            if (links.removeIf(link -> !link.live(owner, now))) rebuild(now);
        }
        if (now == settleUntil && !owner.pending.isEmpty()) owner.schedule();
        // A changed machine, old save or shared marker must not search 4096 patterns at once.
        boolean wake = false;
        for (int i = 0; cursor >= 0 && i < 6; i++) {
            Map.Entry<Integer, JingweiPattern> next = owner.slots.ceilingEntry(cursor);
            if (next == null) { cursor = -1; break; }
            cursor = next.getKey() + 1;
            JingweiPattern pattern = next.getValue();
            if (!pattern.current(owner)) {
                pattern.classify(owner);
                owner.version++;
                if (!pattern.stock.empty() && now >= settleUntil) wake = true;
            }
        }
        if (wake) owner.schedule();
    }
    boolean prepared(JingweiPattern pattern) {
        long now = owner.tick();
        if (now < settleUntil || pattern.slot >= owner.capacity) return false;
        if (pattern.current(owner)) return true;
        if (budgetTick != now) { budgetTick = now; budget = 8; }
        if (budget == 0) return false;
        budget--;
        pattern.classify(owner);
        return true;
    }
}
