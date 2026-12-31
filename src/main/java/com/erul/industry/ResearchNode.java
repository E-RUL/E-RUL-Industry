package com.erul.industry;

import com.erul.industry.MegaLayout.Kind;
import com.erul.industry.nac.NacUpgrades;
import com.erul.industry.nac.ResearchPayment;
import goodgenerator.loader.Loaders;
import gregtech.api.enums.ItemList;
import gregtech.api.enums.OrePrefixes;
import gregtech.api.recipe.RecipeMap;
import gtPlusPlus.xmod.gregtech.api.enums.GregtechItemList;
import java.util.Arrays;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import static gregtech.api.enums.ItemList.*;

/** Page positions are UI addresses. Permanent licenses use recipe map names. */
final class ResearchNode {
    static final int MATRIX = 11, WAREHOUSE = 17, FACTORY = 20, PROCESS = 116, MAGIC = 148, END = 169;
    static final int[] START = {0, MATRIX, WAREHOUSE, 20,36,52,68,84,100,116,123,127,130,137,MAGIC,END};
    static final String[] TABS = {"NAC","矩阵","样板","冶金","微纳","聚变","总装","重构","术式"};
    private static final Kind[] KINDS = Kind.values();
    private static final NacUpgrades.Node[] NAC = NacUpgrades.Node.values();
    private static final ItemList[] ACTUATORS = {Robot_Arm_UIV, Emitter_UIV, Electric_Pump_UIV,
        Sensor_UIV, Electric_Motor_UIV, Conveyor_Module_UIV, Electric_Piston_UIV};

    private static final class Process {
        final int packs, units, drive, seconds;
        final String equipment;
        final int[] parents;

        Process(int packs, String equipment, int units, int drive, int seconds, int... parents) {
            this.packs = packs;
            this.equipment = equipment;
            this.units = units;
            this.drive = drive;
            this.seconds = seconds;
            this.parents = parents;
        }

        ItemStack hardware() {
            switch (equipment) {
                case "abs": return GregtechItemList.Industrial_AlloyBlastSmelter.get(units);
                case "plant": return GregtechItemList.ChemicalPlant_Controller.get(units);
                case "qft": return GregtechItemList.QuantumForceTransformer.get(units);
                case "cal": return MegaCore.device(bartworks.common.tileentities.multis.MTECircuitAssemblyLine.class, units);
                case "precision": return MegaCore.device(goodgenerator.blocks.tileEntity.MTEPreciseAssembler.class, units);
                case "components": return MegaCore.device(goodgenerator.blocks.tileEntity.MTEComponentAssemblyLine.class, units);
                case "dehydrate": return MegaCore.device(gtPlusPlus.xmod.gregtech.common.tileentities.machines.multi.processing.MTEIndustrialDehydrator.class, units);
                case "vat": return MegaCore.device(bartworks.common.tileentities.multis.MTEBioVat.class, units);
                case "distill": return MegaCore.device(gregtech.common.tileentities.machines.multi.MTEDistillationTower.class, units);
                case "crack": return MegaCore.device(gregtech.common.tileentities.machines.multi.MTEOilCracker.class, units);
                case "pyro": return MegaCore.device(gregtech.common.tileentities.machines.multi.MTEPyrolyseOven.class, units);
                case "essentia": return MegaCore.device(goodgenerator.blocks.tileEntity.MTELargeEssentiaSmeltery.class, units);
                case "altar": return new ItemStack(WayofTime.alchemicalWizardry.ModBlocks.blockAltar, units);
                case "ritual": return new ItemStack(WayofTime.alchemicalWizardry.ModBlocks.blockMasterStone, units);
                case "runes": return new ItemStack(WayofTime.alchemicalWizardry.ModBlocks.speedRune, units);
                default: return ItemList.valueOf(equipment).get(units);
            }
        }

        ItemStack[] bill(Kind kind) {
            int tier = packs >= 2048 ? 13 : kind == Kind.SKY || packs >= 512 ? 12 : 11;
            ItemStack metal = tier == 11 ? DeepSpace.part(3, OrePrefixes.plate, 1)
                : DeepSpace.COUPLED[drive % 5].stack(OrePrefixes.plate, 1);
            return new ItemStack[]{new ItemStack(Loaders.circuitWrap, packs, tier), hardware(),
                quote(ACTUATORS[drive].get(1), packs / 2), quote(metal, packs)};
        }
    }

    // Parent indices are local to a single machine. Each process owns its own physical bill and work.
    private static final Process[] WORK = {
        new Process(48,"Machine_Multi_VacuumFreezer",8,2,75),
        new Process(96,"abs",12,4,140,0),
        new Process(32,"Casing_Fusion_Coil",16,5,60,0),
        new Process(48,"Machine_Multi_IndustrialExtractor",8,2,90,2),
        new Process(128,"Machine_Multi_BlastFurnace",16,1,180,1),
        new Process(1536,"Machine_Multi_PlasmaForge",32,1,720,4,6),
        new Process(384,"Machine_Multi_ImplosionCompressor",32,6,300,3,4),

        new Process(96,"Machine_Multi_IndustrialLaserEngraver",8,3,90),
        new Process(64,"Circuit_Chip_Optical",64,1,80,0),
        new Process(256,"PCBFactory",16,5,240,0),
        new Process(768,"NanoForge",32,0,480,1,2),

        new Process(256,"FusionComputer_UV",16,2,180),
        new Process(896,"Casing_Fusion_Coil",64,1,480,0),
        new Process(2048,"Machine_Multi_TranscendentPlasmaMixer",16,4,900,0,1),

        new Process(64,"Machine_Multi_Cleanroom",8,0,90),
        new Process(192,"precision",16,6,210,0),
        new Process(96,"Machine_UV_CircuitAssembler",32,5,120,0),
        new Process(1536,"cal",48,3,900,2,1),
        new Process(640,"components",24,0,480,1),
        new Process(4096,"Machine_Multi_Assemblyline",64,0,1800,3,4),
        new Process(3072,"NanoForge",48,5,1500,5),

        new Process(64,"Machine_Multi_LargeChemicalReactor",12,2,100),
        new Process(320,"plant",24,3,260,0,4),
        new Process(2048,"qft",48,1,1200,1,8,10),
        new Process(112,"crack",16,2,145,0),
        new Process(128,"distill",16,4,170,3),
        new Process(48,"Machine_Multi_IndustrialBrewery",12,2,70,0),
        new Process(80,"Machine_Multi_IndustrialBrewery",16,4,95,5),
        new Process(96,"pyro",12,1,120,0),
        new Process(192,"dehydrate",24,2,240,7,4),
        new Process(256,"PCBBioChamber",16,3,280,5),
        new Process(448,"vat",24,2,420,6,9),

        new Process(64,"MagicEnergyConverter_HV",32,0,90),
        new Process(192,"Casing_Magical",32,2,200,0),
        new Process(768,"essentia",16,1,600,1,3),
        new Process(128,"essentia",8,2,175,0),
        new Process(80,"altar",16,2,110),
        new Process(208,"runes",48,3,230,4),
        new Process(640,"ritual",32,1,480,4,5),
        new Process(64,"MagicEnergyAbsorber_EV",16,1,90),
        new Process(144,"MagicEnergyConverter_HV",24,2,160,7),
        new Process(512,"EnergisedTesseract",16,3,390,8,11),
        new Process(48,"Machine_Multi_IndustrialBrewery",8,2,65,7),
        new Process(192,"Casing_Magical",32,4,220,10),
        new Process(464,"MagicEnergyAbsorber_EV",48,6,360,8,11),
        new Process(1024,"EnergisedTesseract",32,5,720,12,9),
        new Process(112,"MagicEnergyConverter_HV",16,3,145,10),
        new Process(288,"Machine_Multi_IndustrialBrewery",32,2,275,14,8),
        new Process(72,"distill",8,2,90),
        new Process(128,"Casing_Magical",24,4,150,16),
        new Process(256,"MagicEnergyAbsorber_EV",24,1,240,16),
        new Process(704,"ritual",24,2,530,17,18,20),
        new Process(96,"pyro",16,6,120,16)
    };
    static final String[] MAGIC_KEYS = {
        "thaum_arcane","thaum_crucible","thaum_infusion","thaum_smelting",
        "blood_altar","blood_alchemy","blood_binding","botany_infusion","botany_alchemy","botany_conjuration",
        "botany_petals","botany_runes","botany_terra","botany_elven","botany_daisy","botany_brew",
        "witch_distillery","witch_spinning","witch_kettle","witch_cauldron","witch_oven"
    };

    final int id, page, index, points, work;
    final FactoryUpgrades.Node factory;
    final String name, effect;
    final RecipeMap<?> map;
    final int[] parents;
    private static final ResearchNode[] CACHE = new ResearchNode[END];

    static ResearchNode of(int id) {
        if (id < 0 || id >= END) throw new IllegalArgumentException("Invalid research " + id);
        if (CACHE[id] == null) CACHE[id] = new ResearchNode(id);
        return CACHE[id];
    }

    private ResearchNode(int id) {
        this.id = id;
        int p = 0;
        while (START[p+1] <= id) p++;
        page = p;
        index = id - START[page];
        factory = id >= FACTORY && id < PROCESS ? new FactoryUpgrades.Node(index) : null;
        points = id < MATRIX ? NAC[id].points() : 0;
        // Historic cost factors set the total CWU only. The actual input is never capped.
        int seconds, weight;
        if (id >= PROCESS) {
            map = stage(page, index);
            Process spec = WORK[id - PROCESS];
            name = map == null ? "" : MegaStages.title(map);
            effect = "开放" + name;
            parents = spec.parents;
            weight = spec.packs >= 2048 ? 1024 : spec.packs >= 512 ? 512 : spec.packs >= 128 ? 128 : 48;
            seconds = spec.seconds;
        } else {
            map = null;
            if (id < MATRIX) {
                name = NAC[id].title();
                effect = NAC[id].effect();
                parents = id == 10 ? new int[]{9} : id == 9 ? new int[]{6,7,8} : id >= 3 ? new int[]{id-3} : new int[0];
                weight = 16 + 8 * (id/3);
                seconds = 20 + 10 * id;
            } else if (id < WAREHOUSE) {
                name = (index < 3 ? "稳态符文 " : "扩容符文 ") + FactoryUpgrades.RANK[index%3];
                effect = index < 3 ? "单颗风险降至 " + MatrixUpgrades.risk(100,index+1)+"%" : "并行上限 " + Ritual.LIMITS[index+1];
                parents = index%3 == 0 ? new int[0] : new int[]{index-1};
                weight = 32;
                seconds = 45 * (index%3 + 1);
            } else if (id < FACTORY) {
                name = "样板扩容 " + FactoryUpgrades.RANK[index];
                effect = "全队主仓各 " + (index+2)*1024 + " 槽";
                parents = index == 0 ? new int[0] : new int[]{index-1};
                weight = 16;
                seconds = 30 * (index+1);
            } else {
                name = factory.name();
                effect = factory.branch.effect(factory.rank-1) + " → " + factory.branch.effect(factory.rank);
                int col = index%4;
                int[] previous = col == 0 ? new int[0] : new int[]{index-1};
                if (index >= 4) {
                    previous = Arrays.copyOf(previous,previous.length+1);
                    previous[previous.length-1] = index >= 12 ? index-4 : col;
                }
                parents = previous;
                weight = 64 << col;
                seconds = new int[]{180,360,720,1200}[col];
            }
        }
        work = seconds * 20 * weight;
    }

    private static RecipeMap<?> stage(int page, int index) {
        if (page < 14) return MegaStages.declared(KINDS[page-9])[index];
        for (RecipeMap<?> m : MagicWorks.maps())
            if (m.unlocalizedName.equals("erulindustry.recipe.magic." + MAGIC_KEYS[index])) return m;
        return null;
    }

    private static ItemStack quote(ItemStack stack,int amount) {
        ItemStack copy = stack.func_77946_l();
        copy.field_77994_a = amount;
        return copy;
    }

    boolean visible() {
        if (id < PROCESS) return true;
        if (map == null) return false;
        for (RecipeMap<?> m : MegaStages.maps(KINDS[page-9])) if (map == m) return true;
        return false;
    }

    String description() {
        if (map == null) return effect;
        switch (id) {
            case 133: return "电路装配线免印刻";
            case 135: return "科研装配线免逐件数据棒";
            case 136: return "凝聚态原液装配  需蜂群";
            case 139: return "物液全出  每配方占一件催化剂";
            case 151: return "单件冶炼  源质直送仓或 ME";
            default: return effect;
        }
    }

    ItemStack[] cost() {
        if (id < MATRIX) return NAC[id].materials();
        if (id < WAREHOUSE) return MatrixUpgrades.cost(index);
        if (id < FACTORY) return new ItemStack[]{Hatch_CraftingInput_Bus_ME.get(1)};
        if (id < PROCESS) return factory.cost(KINDS[page-3]);
        return WORK[id-PROCESS].bill(KINDS[page-9]);
    }

    boolean done(ResearchData.Team t) {
        if (id < MATRIX) return t.nac.complete(NAC[id]);
        if (id < WAREHOUSE) return t.matrix[index/3] > index%3;
        if (id < FACTORY) return t.expansions > index;
        if (id < PROCESS) return t.factories[page-3].level(factory.branch) >= factory.rank;
        return map != null && t.has(map);
    }

    boolean eligible(ResearchData.Team t) {
        if (!visible() || done(t)) return false;
        if (id < MATRIX) return t.nac.eligible(NAC[id]);
        if (factory != null) return t.factories[page-3].requirement(factory) == null;
        for (int parent : parents) {
            ResearchNode n = of(START[page]+parent);
            if (n.visible() && !n.done(t)) return false;
        }
        return true;
    }

    String reserve(ResearchData.Team team, EntityPlayer player) {
        if (!eligible(team)) return "前置未完成或已研发";
        if (id < MATRIX) return team.nac.reserve(NAC[id],player);
        return ResearchPayment.collect(player,cost());
    }

    void finish(ResearchData.Team t) {
        if (done(t)) return;
        if (id >= PROCESS) t.licenses.add(map.unlocalizedName);
        else if (id >= FACTORY) t.factories[page-3].advance(factory);
        else if (id >= WAREHOUSE) t.expansions = index+1;
        else if (id >= MATRIX) t.matrix[index/3] = index%3+1;
        else t.nac.finish(NAC[id]);
    }
}
