package com.erul.industry;

import cpw.mods.fml.common.Mod;
import cpw.mods.fml.common.event.FMLPreInitializationEvent;
import cpw.mods.fml.common.event.FMLPostInitializationEvent;
import cpw.mods.fml.common.network.NetworkRegistry;
import cpw.mods.fml.common.registry.GameRegistry;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import gregtech.api.GregTechAPI;
import gregtech.api.enums.Materials;
import gregtech.api.enums.OrePrefixes;
import gregtech.api.recipe.RecipeMap;
import gregtech.api.util.GTRecipe;
import gregtech.api.util.GTUtility.ItemId;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.StatCollector;
import net.minecraftforge.fluids.Fluid;
import net.minecraftforge.fluids.FluidRegistry;
import org.apache.logging.log4j.LogManager;

@Mod(modid = Industry.ID, name = "E-RUL Industry", version = Version.VALUE, acceptedMinecraftVersions = "[1.7.10]",
    dependencies = "required-after:gregtech;required-after:dreamcraft;required-after:AWWayofTime;required-after:Thaumcraft;"
        + "after:NotEnoughItems;after:erulfixcore@[2.9.89,);after:tenkeitech;required-after:appliedenergistics2;"
        + "after:gtneverreset;after:gtrh;after:123technology;after:sciencenotleisure;after:MessTech;after:gtnllib")
public final class Industry {
    @Mod.Instance("erulindustry") public static Industry instance;
    public static final String ID = "erulindustry";
    private java.io.File configDirectory;

    @Mod.EventHandler
    public void constructing(cpw.mods.fml.common.event.FMLConstructionEvent event) {
        // GT has already built its meta-item table by the time our own preInit runs.
        GregTechAPI.sBeforeGTPreload.add(() -> Materials.add(DeepSpace::registerMaterials));
    }

    @Mod.EventHandler
    public void stopped(cpw.mods.fml.common.event.FMLServerStoppedEvent event) {
        com.erul.industry.halo.Halo.stop();
    }

    @Mod.EventHandler
    public void migrate(cpw.mods.fml.common.event.FMLMissingMappingsEvent event) {
        // get() filters by the new mod ID, but legacy saves belong to erulfixcore.
        for (cpw.mods.fml.common.event.FMLMissingMappingsEvent.MissingMapping entry : event.getAll()) {
            if (!"erulfixcore:nac_dispatch".equals(entry.name)) continue;
            switch (entry.type) {
                case BLOCK: entry.remap(com.erul.industry.nac.NacModule.block); break;
                case ITEM: entry.remap(Item.func_150898_a(com.erul.industry.nac.NacModule.block)); break;
                default: break;
            }
        }
    }

    // Save identity is the resource name, never an ordinal or the display translation.
    public enum Part {
        ORIGIN_DISH("origin_dish"),
        PRIMAL_STEM_CELL("primal_stem_cell"),
        AWAKENED_STEM_CELL("awakened_stem_cell"),
        RAMPANT_STEM_CELL("rampant_stem_cell"),
        RAW_BLOODSTEEL_MATRIX("raw_bloodsteel_matrix"),
        BLOODSTEEL_MATRIX("bloodsteel_matrix"),
        BLOODSTEEL_CLUSTER("bloodsteel_cluster"),
        FIBROUS_STEEL("fibrous_steel"),
        MUSCLE_BUNDLE("muscle_bundle"),
        NEURAL_MESH("neural_mesh"),
        BONE_PLATE("bone_plate"),
        MEMBRANE("membrane"),
        REPLICATOR("replicator"),
        SPIRIT_VESSEL("spirit_vessel"),
        YARONG_COMPOSITE("yarong_composite"),
        LIVING_BED("living_bed"),
        RITUAL_CONDUIT("ritual_conduit"),
        GROWTH_MODULE("growth_module"),
        BRANCH_MODULE("branch_module"),
        BLOODSTEEL_CIRCUIT_UEV("bloodsteel_circuit_uev"),
        BLOODSTEEL_CIRCUIT_UIV("bloodsteel_circuit_uiv"),
        BLOODSTEEL_CIRCUIT_UMV("bloodsteel_circuit_umv"),
        BLOODSTEEL_CIRCUIT_UXV("bloodsteel_circuit_uxv"),
        BLOODSTEEL_CIRCUIT_MAX("bloodsteel_circuit_max"),
        ANCHOR_CORE("anchor_core"),
        HES_INGOT("hes_ingot"),
        AUS_INGOT("aus_ingot"),
        HES_PLASMA("hes_plasma"),
        AUS_PLASMA("aus_plasma"),
        DOSIMETER("dosimeter"),
        YAZI_COVER("yazi_cover"),
        WILDFIRE_EGG("wildfire_egg"),
        WILDFIRE_SHARD("wildfire_shard"),
        WILDFIRE_DUST("wildfire_dust");

        public final String key;
        private Item item;
        Part(String name) { key = name; }
        public Item item() { return item; }
        public ItemStack stack() { return new ItemStack(item); }
    }

    public static final CreativeTabs TAB = new CreativeTabs(CreativeTabs.field_78032_a.length, ID) {
        @Override @SideOnly(Side.CLIENT)
        public Item func_78016_d() { return Part.ORIGIN_DISH.item(); }
    };
    public static final Fluid SERUM = new Fluid(ID + ".primal_serum");
    public static final Fluid STABILIZER = new Fluid(ID + ".stabilizer");
    public static final Fluid BOUND_YAZI = new Fluid(ID + ".bound_yazi");
    static final Fluid[] WILDFIRE = {
        new Fluid(ID + ".wildfire_crude"),
        new Fluid(ID + ".wildfire_refined"),
        new Fluid(ID + ".wildfire_fuel"),
        new Fluid(ID + ".wildfire_low").setGaseous(true).setLuminosity(11),
        new Fluid(ID + ".wildfire_high").setGaseous(true).setLuminosity(13),
        new Fluid(ID + ".wildfire_full").setGaseous(true).setLuminosity(15),
        new Fluid(ID + ".wildfire_assimilated_crude"),
        new Fluid(ID + ".wildfire_assimilated_refined"),
        new Fluid(ID + ".wildfire_assimilated_fuel")
    };

    @Mod.EventHandler
    public void preInit(FMLPreInitializationEvent event) {
        for (Part part : Part.values()) {
            part.item = part == Part.DOSIMETER ? new Dosimeter() : new MaterialItem(part);
            GameRegistry.registerItem(part.item, part.key);
        }
        NeuralCircuits.registerOres();
        SubspaceMetals.register();
        registerFluid(SERUM);
        registerFluid(STABILIZER);
        registerFluid(BOUND_YAZI);
        for (Fluid fluid : WILDFIRE) registerFluid(fluid);
        for (WildfireIntermediate stream : WildfireIntermediate.values()) registerFluid(stream.fluid);
        Ritual.configure(event.getSuggestedConfigurationFile());
        MatrixBlocks.register();
        com.erul.industry.nac.NacModule.register();
        SubspaceBlocks.register();
        MagnetBlocks.register();
        configDirectory = event.getModConfigurationDirectory();
        NetworkRegistry.INSTANCE.registerGuiHandler(this, new MatrixMenu.Handler());
        if (event.getSide().isClient()) ClientTextures.register();
        event.getModLog().info("E-RUL Industry registered {} catalog items and {} wildfire fluids",
            Part.values().length, WILDFIRE.length + WildfireIntermediate.values().length);
    }

    @Mod.EventHandler
    public void init(cpw.mods.fml.common.event.FMLInitializationEvent event) {
        com.erul.industry.halo.Halo.register(configDirectory);
        if (event.getSide().isClient()) {
            com.erul.industry.nac.NacTooltip.register();
            com.erul.industry.nac.DispatchNei.init();
        }
        com.erul.industry.nac.DispatchMachine.register();
        MatrixBlocks.registerMachine();
        EdenTile.register();
        PulseTile.register();
        StabilizerTile.register();
        SubspacePlant.register();
        MagnetGenerator.register();
        UVController.register();
        SpatialPipe.register();
        VoidHatch.register();
        YaziCover.register();
        StarIndustry.register();
        Jingwei.register();
        ResearchHub.register();
        MagicWorks.register();
        MegaIndustry.register();
    }
    @Mod.EventHandler
    public void postInit(FMLPostInitializationEvent event) {
        BloodsteelRecipes.register();
        EdenRecipes.register();
        NeuralCircuits.recipes();
        UivComponents.register();
        SubspaceRecipes.register();
        SubspaceMetals.recipes();
        ParticleRecipes.register();
        WildfireRecipes.register();
        MagnetFuel.register();
        UVController.recipes();
        StarIndustry.recipes();
        Jingwei.recipes();
        ResearchHub.recipes();
        MagicWorks.recipes();
        MegaIndustry.recipes();
        DispatchRecipe.register(configDirectory);
        if (event.getSide().isClient()) {
            ClientTextures.registerMatrix();
            com.erul.industry.halo.HaloMarker.hideBlank();
            codechicken.nei.api.API.hideItem(Part.HES_INGOT.stack());
            codechicken.nei.api.API.hideItem(Part.AUS_INGOT.stack());
            codechicken.nei.api.API.hideItem(Part.HES_PLASMA.stack());
            codechicken.nei.api.API.hideItem(Part.AUS_PLASMA.stack());
        }
    }

    @Mod.EventHandler
    public void loadComplete(cpw.mods.fml.common.event.FMLLoadCompleteEvent event) {
        NeuralCircuits.guard();
        com.erul.industry.nac.DispatchTile.loadPlans();
        if (event.getSide().isClient()) {
            com.erul.industry.nac.DispatchNei.publish();
            if (MagicWorks.loaded(0)) { EssentiaNEI.register(); MagicFrontend.registerTooltips(); }
        }
        MatrixBlocks.registerTexture();
        PulseTile.texture();
        MagnetBlocks.texture();
        BloodsteelRecipes.findDiscoveryRecipes();
        SubspaceMetals.alignSprings();
        StarIndustry.loadComplete();
        IndustryMetals.removeBypasses();
        removeCoupledBypasses();
        WildfireRecipes.publishInfusion();
        ParticleRecipes.alignCycles();
        cpw.mods.fml.common.FMLCommonHandler.instance().bus().register(this);
        MegaStages.publish();
        Jingwei.recipesChanged();
    }
    @Mod.EventHandler
    public void serverStarted(cpw.mods.fml.common.event.FMLServerStartedEvent event) {
        NeuralCircuits.guard();
        BloodsteelRecipes.findDiscoveryRecipes();
        ParticleRecipes.alignCycles();
    }

    // At loadComplete the disassemblers reverse assembler inputs and EXH copies freezer recipes.
    // Keep vacuum casting as the only source of solid coupled parts.
    private static void removeCoupledBypasses() {
        Set<ItemId> castings = new HashSet<>();
        for (DeepSpace metal : DeepSpace.COUPLED) {
            for (OrePrefixes form : DeepSpace.MOLDS.keySet()) {
                castings.add(ItemId.createWithoutNBT(metal.stack(form, 1)));
            }
        }
        for (String key : new String[]{"gtnr.recipe.disassembler", "gtrh.recipe.disassembler", "otht.recipe.EXH"}) {
            RecipeMap<?> map = RecipeMap.ALL_RECIPE_MAPS.get(key);
            if (map == null) continue;
            List<GTRecipe> bypasses = new ArrayList<>();
            for (GTRecipe recipe : map.getAllRecipes()) {
                for (ItemStack out : recipe.mOutputs) {
                    if (out == null || !castings.contains(ItemId.createWithoutNBT(out))) continue;
                    bypasses.add(recipe);
                    break;
                }
            }
            if (bypasses.isEmpty()) continue;
            map.getBackend().removeRecipes(bypasses);
            LogManager.getLogger(ID).info("Excluded {} coupled material recipes from {}", bypasses.size(), key);
        }
    }

    // The pack's recipe editor reapplies its blanket BioLab setting on live reload.
    @cpw.mods.fml.common.eventhandler.SubscribeEvent
    public void tick(cpw.mods.fml.common.gameevent.TickEvent.ServerTickEvent event) {
        if (event.phase==cpw.mods.fml.common.gameevent.TickEvent.Phase.END && ++serverTicks%40==0)
            BloodsteelRecipes.restoreDiscovery();
    }
    private int serverTicks, clientTicks;
    @cpw.mods.fml.common.eventhandler.SubscribeEvent
    public void clientTick(cpw.mods.fml.common.gameevent.TickEvent.ClientTickEvent event) {
        if (event.phase==cpw.mods.fml.common.gameevent.TickEvent.Phase.END) OutputSkin.tick();
        if (event.phase==cpw.mods.fml.common.gameevent.TickEvent.Phase.END && ++clientTicks%40==0
            && cpw.mods.fml.common.FMLCommonHandler.instance().getMinecraftServerInstance()==null)
            BloodsteelRecipes.restoreDiscovery();
    }

    private static void registerFluid(Fluid fluid) {
        if (!FluidRegistry.registerFluid(fluid)) throw new IllegalStateException("Duplicate fluid " + fluid.getName());
    }

    private static final class MaterialItem extends Item {
        private final Part part;

        MaterialItem(Part part) {
            this.part = part;
            func_77655_b(ID + "." + part.key);
            switch (part) {
                case ORIGIN_DISH: func_111206_d("bartworks:petriDish"); break;
                case HES_PLASMA: func_111206_d("gregtech:materialicons/SHINY/cell"); break;
                case AUS_PLASMA: func_111206_d("gregtech:materialicons/METALLIC/cell"); break;
                case HES_INGOT: func_111206_d("gregtech:materialicons/SHINY/ingot"); break;
                case AUS_INGOT: func_111206_d("gregtech:materialicons/METALLIC/ingot"); break;
                default: func_111206_d(ID + ":" + part.key);
            }
            if (part != Part.HES_PLASMA && part != Part.AUS_PLASMA
                    && part != Part.HES_INGOT && part != Part.AUS_INGOT) func_77637_a(TAB);
        }

        @Override @SideOnly(Side.CLIENT)
        public int func_82790_a(ItemStack stack, int pass) {
            switch (part) {
                case ORIGIN_DISH: return 0xFFE16668;
                case HES_PLASMA: case HES_INGOT: return 0xFF82E1FF;
                case AUS_PLASMA: case AUS_INGOT: return 0xFFFFAC64;
                default: return super.func_82790_a(stack, pass);
            }
        }

        @Override @SideOnly(Side.CLIENT) @SuppressWarnings({"rawtypes", "unchecked"})
        public void func_77624_a(ItemStack stack, EntityPlayer player, List lines, boolean advanced) {
            lines.add("§6◆ §f" + StatCollector.func_74838_a(func_77658_a() + ".tip"));
        }
    }
}
