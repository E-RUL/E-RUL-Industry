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
        JingweiPools pools;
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
    private boolean factories, unmapped;
    long generation;

    JingweiNetwork(Jingwei owner) { this.owner = owner; }
    RecipeMap<?>[] maps() { return maps; }
    boolean factories() { return factories; }
    boolean connected() { return !links.isEmpty(); }
    void reset() {
        links.clear();
        factories = unmapped = false;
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
        heartbeat(port, source, supported, null);
    }
    void nativeLink(JingweiHatch port, MTEMultiBlockBase machine) {
        JingweiPools pools = JingweiPools.read(machine);
        heartbeat(port, machine, pools.maps.length == 0 ? null : pools.maps, pools);
    }
    private void heartbeat(JingweiHatch port, Object source, RecipeMap<?>[] supported, JingweiPools pools) {
        if (source == null) return;
        // Keep the physical link when the last license is revoked. An explicit empty
        // heartbeat still detaches it. A grant can restore routes on the very next preview.
        boolean connected = source instanceof MegaIndustry && supported != null && supported.length != 0;
        if (connected) {
            ResearchData.Team team = ResearchHub.team(((MegaIndustry)source).getBaseMetaTileEntity());
            supported = team == null ? NONE : Arrays.stream(supported).filter(team::has).toArray(RecipeMap<?>[]::new);
        }
        long now = owner.tick();
        Link found = null;
        for (Link link : links) if (link.port == port && link.source == source) { found = link; break; }
        if (supported == null && source instanceof MTEMultiBlockBase && !(source instanceof MegaIndustry))
            supported = NONE;
        else if (!connected && (supported == null || supported.length == 0)) {
            if (found != null) { links.remove(found); rebuild(now); }
            return;
        }
        if (found == null) {
            found = new Link(port, source);
            links.add(found);
        }
        found.last = now;
        if (Arrays.equals(found.maps, supported) && (pools == null ? found.pools == null : pools.same(found.pools))) return;
        found.pools = pools;
        found.maps = supported.clone();
        // Let peers report their full table set before the first caller can take an ambiguous order.
        if (source instanceof MegaIndustry) settleUntil = now + 20;
        rebuild(now);
    }
    private void rebuild(long now) {
        boolean active = false, unknown = false;
        for (Link link : links) {
            if (link.source instanceof MegaIndustry) active = true;
            else if (link.source instanceof gregtech.common.tileentities.machines.multi.nanochip.MTENanochipAssemblyComplex)
                unknown = true;
        }
        if (active != factories || unknown != unmapped) {
            unmapped = unknown;
            factories = active;
            owner.refreshPlans();
        }
        SortedMap<String, RecipeMap<?>> available = new TreeMap<>();
        for (Link link : links) for (RecipeMap<?> map : link.maps)
            if (map != null) available.put(map.unlocalizedName, map);
        RecipeMap<?>[] next = available.values().toArray(NONE);
        // Same union, different lease (mode, lock, selector or mirror) also invalidates
        // previews and in-flight claims. Revalidation must not reuse the old source.
        maps = next;
        owner.known.clear();
        Collections.addAll(owner.known, maps);
        rescan();
        if (!owner.mirrors.isEmpty()) settleUntil = Math.max(settleUntil, now + 20);
        owner.schedule();
    }
    boolean nativeOnly() { return unmapped && !factories && maps.length == 0; }

    // Revalidate against the actual controllers before committing a terminal transfer.
    // No neighbourhood scan, synthetic leases or discovery by installed pattern.
    void validate() {
        long now = owner.tick();
        if (recipes != Jingwei.recipeEpoch) rescan();
        scanNative(now);
        if (links.removeIf(link -> !link.live(owner,now))) rebuild(now);
        for (Link link : new ArrayList<>(links)) {
            if (!(link.source instanceof MTEMultiBlockBase)) continue;
            MTEMultiBlockBase machine = (MTEMultiBlockBase)link.source;
            if (machine instanceof MegaIndustry) {
                heartbeat(link.port, machine, ((MegaIndustry)machine).maps);
            } else {
                nativeLink(link.port, machine);
            }
        }
    }

    private static boolean supports(Link link, PatternRoute route) {
        if (link.pools != null) return link.pools.permit(route) != JingweiPools.DENIED;
        if (route.selector >= 0) return false;
        for (RecipeMap<?> map : link.maps) if (map == route.map) return true;
        return false;
    }
    boolean supports(PatternRoute route) {
        for (Link link : links) if (supports(link, route)) return true;
        return false;
    }
    int permit(JingweiHatch port, MTEMultiBlockBase machine, PatternRoute route) {
        if (owner.tick() < settleUntil) return JingweiPools.DENIED;
        for (Link link : links) if (link.port == port && link.source == machine && link.pools != null
                && link.live(owner, owner.tick())) return link.pools.permit(route);
        return JingweiPools.DENIED;
    }

    Map<RecipeMap<?>, MTEMultiBlockBase> controllers() {
        Map<RecipeMap<?>, MTEMultiBlockBase> result = new LinkedHashMap<>();
        for (Link link : links) if (link.source instanceof MTEMultiBlockBase && link.live(owner,owner.tick()))
            for (RecipeMap<?> map : link.maps) if (map != null) result.putIfAbsent(map, (MTEMultiBlockBase)link.source);
        return result;
    }

    Set<Integer> machineIds() {
        Set<Integer> ids = new LinkedHashSet<>();
        for (Link link : links) if (link.maps.length != 0 && link.source instanceof MTEMultiBlockBase
                && link.live(owner,owner.tick()))
            ids.add((int)((MTEMultiBlockBase)link.source).getBaseMetaTileEntity().getMetaTileID());
        return ids;
    }

    int dispatchLimit(PatternRoute route) {
        long now = owner.tick();
        if (now < settleUntil || route == null || route.copies <= 0) return 1;
        int limit = 1;
        for (Link link : links) {
            if (!(link.source instanceof MTEMultiBlockBase) || !link.live(owner, now)) continue;
            MTEMultiBlockBase machine = (MTEMultiBlockBase)link.source;
            if (!machine.getBaseMetaTileEntity().isAllowedToWork()) continue;
            if (supports(link, route)) {
                int parallel = machine.getMaxParallelRecipes();
                if (parallel > 0) limit = Math.max(limit, MegaProduct.capacity(route.recipe, parallel) / route.copies);
            }
        }
        return Math.min(256, limit);
    }

    MTEMultiBlockBase controller(PatternRoute route) {
        for (Link link : links) if (link.source instanceof MTEMultiBlockBase && supports(link, route)
                && link.live(owner, owner.tick())) return (MTEMultiBlockBase)link.source;
        return null;
    }
    JingweiHatch endpoint(PatternRoute route) {
        long now = owner.tick();
        if (now < settleUntil) return null;
        for (Link link : links) if (supports(link, route) && link.live(owner, now)) return link.port;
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
