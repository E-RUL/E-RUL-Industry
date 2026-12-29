package com.erul.industry;

import static gregtech.api.recipe.RecipeMaps.*;

import bartworks.API.recipe.BartWorksRecipeMaps;
import com.erul.industry.MegaLayout.Kind;
import gregtech.api.recipe.RecipeMap;
import gregtech.api.util.GTRecipe;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

/** Stable table identities shared by NEI, the controller, Jingwei and the team's research data. */
final class MegaStages {
    private static final Map<Kind, List<RecipeMap<?>>> TABLES = new EnumMap<>(Kind.class);
    private static final Map<RecipeMap<?>, MegaStages> INFO = new IdentityHashMap<>();
    private static volatile Map<Kind, RecipeMap<?>[]> active;
    private static final List<java.lang.ref.WeakReference<MegaIndustry>> early = new ArrayList<>();
    private static boolean settled;
    private final String title;
    private final int rank, slot;

    private MegaStages(String title, int rank, int slot) {
        this.title = title;
        this.rank = rank;
        this.slot = slot;
    }

    private static void add(Kind kind, RecipeMap<?> map, String name, int level) {
        if (map == null) return;
        List<RecipeMap<?>> declared = TABLES.computeIfAbsent(kind, k -> new ArrayList<>());
        INFO.put(map, new MegaStages(name, level, declared.size()));
        declared.add(map);
    }

    // Keep pre-0.23 job keys for the original stages. A hidden or late table must never shift a live lock.
    static int keySlot(RecipeMap<?> map) {
        MegaStages stage = INFO.get(map);
        return stage == null ? map.unlocalizedName.hashCode() : stage.slot;
    }

    static {
        // Keep the original first four Polar Night indices and the first two Star Etch indices.
        add(Kind.NIGHT, vacuumFreezerRecipes, "真空冷冻", 1);
        add(Kind.NIGHT, alloyBlastSmelterRecipes, "合金熔炼", 1);
        add(Kind.NIGHT, fluidSolidifierRecipes, "流体固化", 1);
        add(Kind.NIGHT, fluidExtractionRecipes, "流体提取", 1);
        add(Kind.NIGHT, blastFurnaceRecipes, "电力高炉", 2);
        add(Kind.NIGHT, plasmaForgeRecipes, "超维度等离子锻造", 5);
        add(Kind.NIGHT, BartWorksRecipeMaps.electricImplosionCompressorRecipes, "电动聚爆压缩", 3);

        add(Kind.STAR, StellarProcesses.exposure(), "束流曝光", 1);
        add(Kind.STAR, laserEngraverRecipes, "激光雕刻", 1);
        add(Kind.STAR, pcbFactoryRecipes, "PCB 工厂", 2);
        add(Kind.STAR, nanoForgeRecipes, "纳米锻造", 3);

        add(Kind.SKY, fusionRecipes, "多腔聚变", 1);
        add(Kind.SKY, StellarProcesses.plasma(), "物质等离子化", 2);
        add(Kind.SKY, StellarProcesses.mixer(), "超维度等离子搅拌", 4);

        add(Kind.MATTER, multiblockChemicalReactorRecipes, "大型化学反应", 1);
        add(Kind.MATTER, MegaChemistry.PLANT, "化工厂", 2);
        add(Kind.MATTER, MegaChemistry.QUANTUM, "量子操纵", 5);
        add(Kind.MATTER, crackingRecipes, "石油裂化", 2);
        add(Kind.MATTER, distillationTowerRecipes, "蒸馏塔", 2);
        add(Kind.MATTER, brewingRecipes, "酿造", 1);
        add(Kind.MATTER, fermentingRecipes, "发酵", 1);
        add(Kind.MATTER, pyrolyseRecipes, "热解炉", 2);
        add(Kind.MATTER, chemicalDehydratorRecipes, "化学脱水", 2);
        add(Kind.MATTER, BartWorksRecipeMaps.bioLabRecipes, "生物实验室", 3);
        add(Kind.MATTER, BartWorksRecipeMaps.bacterialVatRecipes, "细菌培养槽", 4);
    }

    static RecipeMap<?>[] declared(Kind kind) {
        if (kind == Kind.WORKS) return AssemblyWorks.maps();
        if (kind == Kind.MAGIC) return MagicWorks.maps();
        return TABLES.get(kind).toArray(new RecipeMap<?>[0]);
    }

    static RecipeMap<?>[] maps(Kind kind) {
        Map<Kind, RecipeMap<?>[]> snapshot = active;
        return snapshot == null ? declared(kind) : snapshot.get(kind).clone();
    }

    static synchronized void attach(MegaIndustry machine) {
        machine.maps = maps(machine.kind);
        if (!settled) early.add(new java.lang.ref.WeakReference<>(machine));
    }

    static Object directory() { return active; }

    static String legacy(Kind kind, int old) {
        int count = kind == Kind.NIGHT ? 4 : kind == Kind.STAR ? 2 : kind == Kind.SKY ? 1 : 0;
        return old < 0 || old >= count ? "legacy." + old : TABLES.get(kind).get(old).unlocalizedName;
    }

    static String title(RecipeMap<?> map) {
        if (map == null) return "";
        MegaStages stage = INFO.get(map);
        if (stage != null) return stage.title;
        String name = AssemblyWorks.title(map);
        if (name == null || name.isEmpty()) name = MagicWorks.title(map);
        return name == null || name.isEmpty() ? map.unlocalizedName : name;
    }

    static int rank(RecipeMap<?> map) {
        MegaStages stage = INFO.get(map);
        if (stage != null) return stage.rank;
        return MagicWorks.school(map) >= 0 ? 1 : AssemblyWorks.rank(map);
    }

    // The item tooltip belongs to the MTE prototype, which predates loadComplete and empty-table filtering.
    static List<String> typeLines(Kind kind) {
        List<String> result = new ArrayList<>();
        StringBuilder line = new StringBuilder();
        String[] schools = {"神秘时代", "血魔法", "植物魔法", "巫术"};
        boolean[] seen = new boolean[schools.length];
        for (RecipeMap<?> map : maps(kind)) {
            String label;
            if (kind == Kind.MAGIC) {
                int school = MagicWorks.school(map);
                if (school < 0 || school >= seen.length || seen[school]) continue;
                seen[school] = true;
                label = schools[school];
            } else label = title(map);
            if (line.length() != 0 && line.length() + 1 + label.length() > 18) {
                result.add(line.toString());
                line.setLength(0);
            }
            if (line.length() > 0) line.append("、");
            line.append(label);
        }
        if (line.length() != 0) result.add(line.toString());
        if (result.isEmpty()) result.add(MegaIndustry.text("none"));
        return result;
    }

    static FactoryCharge prepare(MegaIndustry m, RecipeMap<?> map, GTRecipe recipe) {
        switch (m.kind) {
            case WORKS: return AssemblyWorks.prepare(m, map, recipe);
            case MAGIC: return MagicWorks.prepare(m, map, recipe);
            case MATTER:
                return BioProcesses.lab(map) || BioProcesses.vat(map) ? BioProcesses.prepare(m, map, recipe)
                    : MegaChemistry.prepare(m, map, recipe);
            case STAR: return MegaNano.prepare(m, map, recipe);
            default: return FactoryCharge.NONE;
        }
    }

    static synchronized void publish() {
        if (active != null) return;
        AssemblyWorks.publish();
        MagicWorks.publish();
        StellarProcesses.publish();
        MegaChemistry.publish();
        MegaNano.publish();
        rebuild();
    }

    // Several loaders append assembly recipes after FML loadComplete.
    // Refresh the directory without republishing, clearing or changing native recipes.
    static synchronized void lateRefresh() {
        if (active == null || settled) return;
        AssemblyWorks.lateRefresh();
        rebuild();
        settled = true;
        early.clear();
        Jingwei.recipesChanged();
        gregtech.GTMod.proxy.reloadNEICache();
    }

    private static void rebuild() {
        Map<Kind, RecipeMap<?>[]> next = new EnumMap<>(Kind.class);
        for (Kind kind : Kind.values()) {
            List<RecipeMap<?>> visible = new ArrayList<>();
            for (RecipeMap<?> map : declared(kind)) {
                if (map != null && (EssentiaWorks.handles(map) || !map.getAllRecipes().isEmpty())) visible.add(map);
            }
            next.put(kind, visible.toArray(new RecipeMap<?>[0]));
        }
        active = next;
        for (java.lang.ref.WeakReference<MegaIndustry> ref : early) {
            MegaIndustry machine = ref.get();
            if (machine != null) machine.refreshStages(next.get(machine.kind));
        }
    }
}
