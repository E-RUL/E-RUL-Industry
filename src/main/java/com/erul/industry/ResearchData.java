package com.erul.industry;

import com.erul.industry.nac.NacUpgrades.Account;
import gregtech.common.misc.spaceprojects.SpaceProjectManager;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.world.WorldSavedData;
import net.minecraft.world.WorldServer;
import net.minecraftforge.common.DimensionManager;

/** The old NAC save key stays in use. Conversion and removal of Players occur in one save. */
public final class ResearchData extends WorldSavedData {
    private static final String KEY = "erulfixcore.nac.upgrades";
    private static final UUID NONE = new UUID(0, 0);
    private static final MegaLayout.Kind[] KINDS = MegaLayout.Kind.values();
    private final Map<UUID, Team> teams = new HashMap<>();
    private final Map<UUID, Account> legacy = new HashMap<>();

    public ResearchData(String name) { super(name); }

    public final class Team {
        public final Account nac = new Account();
        final FactoryUpgrades[] factories = new FactoryUpgrades[KINDS.length];
        final java.util.Set<String> licenses = new java.util.HashSet<>();
        final int[] matrix = new int[2];
        int expansions;
        int active = -1, progress;
        private boolean reserving;
        private long lastTick = Long.MIN_VALUE;

        boolean has(gregtech.api.recipe.RecipeMap<?> map) {
            return map != null && licenses.contains(map.unlocalizedName);
        }

        synchronized String start(ResearchNode n, net.minecraft.entity.player.EntityPlayer player) {
            if (active >= 0 || reserving) return "团队已有课题";
            reserving = true;
            try {
                String issue = n.reserve(this,player);
                if (issue != null) return issue;
                active = n.id;
                progress = 0;
                dirty();
                return null;
            } finally { reserving = false; }
        }

        // A team may replace a destroyed centre, but two centres cannot bill the same server tick.
        synchronized int run(long tick, int offered, java.util.function.BooleanSupplier pay) {
            if (active < 0 || offered <= 0 || lastTick == tick) return 0;
            ResearchNode n = ResearchNode.of(active);
            if (n.done(this)) {
                active = -1;
                progress = 0;
                dirty();
                return 0;
            }
            if (!n.eligible(this)) return 0;
            int amount = Math.min(n.work - progress, offered);
            if (amount <= 0 || !pay.getAsBoolean()) return -1;
            lastTick = tick;
            progress += amount;
            if (progress >= n.work) {
                n.finish(this);
                active = -1;
                progress = 0;
            }
            dirty();
            return amount;
        }

        // 0.23 stored rank bits. Copy only names that the old controller really exposed.
        private void migrate(NBTTagCompound tag) {
            String[][] old = {
                {"gt.recipe.vacuumfreezer,gt.recipe.alloyblastsmelter,gt.recipe.fluidsolidifier,gt.recipe.fluidextractor",
                    "gt.recipe.blastfurnace","gt.recipe.electricimplosioncompressor","","gt.recipe.plasmaforge"},
                {"erulindustry.recipe.exposure,gt.recipe.laserengraver","gt.recipe.pcbfactory","gt.recipe.nanoforge","",""},
                {"gt.recipe.fusionreactor","erulindustry.recipe.plasma","","gt.recipe.transcendentplasmamixerrecipes",""},
                {"gt.recipe.assembler,gg.recipe.precise_assembler,gt.recipe.circuitassembler",
                    "erulindustry.recipe.works.cal","gg.recipe.componentassemblyline","erulindustry.recipe.works.line","erulindustry.recipe.works.bec"},
                {"gt.recipe.largechemicalreactor,gt.recipe.brewer,gt.recipe.fermenter","erulindustry.recipe.mega.plant",
                    "","","erulindustry.recipe.mega.quantum"}
            };
            for (int i = 0; i < old.length; i++) {
                int bits = tag.func_74775_l(KINDS[i].key).func_74762_e("Processes") | 1;
                for (int j = 0; j < old[i].length; j++) {
                    if ((bits & 1 << j) != 0 && !old[i][j].isEmpty())
                        java.util.Collections.addAll(licenses, old[i][j].split(","));
                }
            }
            int schools = tag.func_74762_e("Permits");
            for (int i = 0; i < ResearchNode.MAGIC_KEYS.length; i++)
                if ((schools & 1 << (i<4 ? 0 : i<7 ? 1 : i<16 ? 2 : 3)) != 0)
                    licenses.add("erulindustry.recipe.magic." + ResearchNode.MAGIC_KEYS[i]);
        }

        private Team() {
            for (int i = 0; i < factories.length; i++) factories[i] = new FactoryUpgrades();
        }
        public void dirty() { func_76185_a(); }
        int slots() { return (1 + expansions) * 1024; }
        void mergeSlots(int oldCapacity) {
            int level = Math.min(4096, Math.max(1024, oldCapacity)) / 1024 - 1;
            if (level > expansions) { expansions = level; dirty(); }
        }
        void mergeMatrix(int[] old) {
            for (int i = 0; i < matrix.length; i++) matrix[i] = Math.min(3, Math.max(matrix[i], old[i]));
            dirty();
        }
        void read(NBTTagCompound tag) {
            nac.read(tag);
            for (MegaLayout.Kind k : KINDS) {
                NBTTagCompound branch = tag.func_74775_l(k.key);
                factories[k.ordinal()].readTeam(branch);
            }
            matrix[0] = clamp(tag, "Stability");
            matrix[1] = clamp(tag, "Capacity");
            expansions = clamp(tag, "Expansions");
            licenses.clear();
            if (tag.func_74764_b("LicenseNames")) {
                NBTTagCompound names = tag.func_74775_l("LicenseNames");
                for (Object key : names.func_150296_c()) if (names.func_74767_n(key.toString())) licenses.add(key.toString());
            } else migrate(tag);
            int paid = tag.func_74762_e("PaidTopic") - 1;
            active = paid >= 0 && paid < ResearchNode.END ? paid : -1;
            progress = Math.max(0,tag.func_74762_e("PaidWork"));
            lastTick = tag.func_74764_b("WorkTick") ? tag.func_74763_f("WorkTick") : Long.MIN_VALUE;
        }
        void write(NBTTagCompound tag) {
            nac.write(tag);
            for (MegaLayout.Kind k : KINDS) {
                NBTTagCompound branch = new NBTTagCompound();
                factories[k.ordinal()].writeTeam(branch);
                tag.func_74782_a(k.key, branch);
            }
            tag.func_74768_a("Stability", matrix[0]);
            tag.func_74768_a("Capacity", matrix[1]);
            tag.func_74768_a("Expansions", expansions);
            NBTTagCompound names = new NBTTagCompound();
            for (String key : licenses) names.func_74757_a(key,true);
            tag.func_74782_a("LicenseNames", names);
            tag.func_74768_a("PaidTopic",active+1);
            tag.func_74768_a("PaidWork",progress);
            if (lastTick != Long.MIN_VALUE) tag.func_74772_a("WorkTick", lastTick);
        }
    }

    private static int clamp(NBTTagCompound tag, String key) {
        return Math.min(3, Math.max(0, tag.func_74762_e(key)));
    }
    public static UUID leader(UUID id) {
        if (id == null || NONE.equals(id)) return null;
        UUID leader = SpaceProjectManager.spaceTeams.getOrDefault(id, id);
        return NONE.equals(leader) ? null : leader;
    }

    public static Team forOwner(UUID owner) {
        UUID id = leader(owner);
        if (id == null) return null;
        WorldServer overworld = DimensionManager.getWorld(0);
        if (overworld == null) return null;
        ResearchData data = (ResearchData) overworld.func_72943_a(ResearchData.class, KEY);
        if (data == null) {
            data = new ResearchData(KEY);
            overworld.func_72823_a(KEY, data);
        }
        return data.resolve(id);
    }

    // Resolve after GT has loaded its teams, never while MapStorage is deserializing.
    Team resolve(UUID id) {
        if (!legacy.isEmpty()) {
            legacy.entrySet().removeIf(entry -> {
                UUID target = leader(entry.getKey());
                if (target == null) return false;
                teams.computeIfAbsent(target, ignored -> new Team()).nac.merge(entry.getValue());
                func_76185_a();
                return true;
            });
        }
        return teams.computeIfAbsent(id, ignored -> new Team());
    }

    @Override public void func_76184_a(NBTTagCompound root) {
        teams.clear();
        legacy.clear();
        NBTTagList list = root.func_150295_c("Teams", 10);
        for (int i = 0; i < list.func_74745_c(); i++) {
            NBTTagCompound tag = list.func_150305_b(i);
            UUID id = id(tag);
            if (NONE.equals(id)) continue;
            Team team = new Team();
            team.read(tag);
            teams.put(id, team);
        }
        list = root.func_150295_c("Players", 10);
        for (int i = 0; i < list.func_74745_c(); i++) {
            NBTTagCompound tag = list.func_150305_b(i);
            UUID id = id(tag);
            if (NONE.equals(id)) continue;
            Account account = new Account();
            account.read(tag);
            legacy.put(id, account);
        }
    }

    private static UUID id(NBTTagCompound tag) {
        return new UUID(tag.func_74763_f("Most"), tag.func_74763_f("Least"));
    }
    private static NBTTagCompound row(UUID id) {
        NBTTagCompound tag = new NBTTagCompound();
        tag.func_74772_a("Most", id.getMostSignificantBits());
        tag.func_74772_a("Least", id.getLeastSignificantBits());
        return tag;
    }

    @Override public void func_76187_b(NBTTagCompound root) {
        NBTTagList shared = new NBTTagList();
        teams.forEach((id, team) -> {
            NBTTagCompound tag = row(id);
            team.write(tag);
            shared.func_74742_a(tag);
        });
        root.func_74782_a("Teams", shared);
        NBTTagList old = new NBTTagList();
        legacy.forEach((id, account) -> {
            NBTTagCompound tag = row(id);
            account.write(tag);
            old.func_74742_a(tag);
        });
        root.func_74782_a("Players", old);
    }
}
