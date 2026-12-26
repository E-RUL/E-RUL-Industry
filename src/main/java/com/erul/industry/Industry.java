package com.erul.industry;

import cpw.mods.fml.common.Mod;
import cpw.mods.fml.common.event.FMLPreInitializationEvent;
import cpw.mods.fml.common.event.FMLPostInitializationEvent;
import cpw.mods.fml.common.network.NetworkRegistry;
import cpw.mods.fml.common.registry.GameRegistry;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import java.util.List;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.StatCollector;
import net.minecraftforge.fluids.Fluid;
import net.minecraftforge.fluids.FluidRegistry;

@Mod(modid = Industry.ID, name = "厄瑞工业", version = Version.VALUE, acceptedMinecraftVersions = "[1.7.10]",
    dependencies = "required-after:gregtech;required-after:AWWayofTime;required-after:Thaumcraft;after:NotEnoughItems;after:erulfixcore@[2.9.89,);required-after:tenkeitech;required-after:appliedenergistics2")
public final class Industry {
    @Mod.Instance("erulindustry") public static Industry instance;
    public static final String ID = "erulindustry";
    private java.io.File configDirectory;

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
        BRANCH_MODULE("branch_module");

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

    @Mod.EventHandler
    public void preInit(FMLPreInitializationEvent event) {
        for (Part part : Part.values()) {
            part.item = new MaterialItem(part.key);
            GameRegistry.registerItem(part.item, part.key);
        }
        registerFluid(SERUM);
        registerFluid(STABILIZER);
        Ritual.configure(event.getSuggestedConfigurationFile());
        MatrixBlocks.register();
        com.erul.industry.nac.NacModule.register();
        configDirectory = event.getModConfigurationDirectory();
        NetworkRegistry.INSTANCE.registerGuiHandler(this, new MatrixMenu.Handler());
        if (event.getSide().isClient()) ClientTextures.register();
        event.getModLog().info("E-RUL Industry registered {} items and 2 fluids", Part.values().length);
    }

    @Mod.EventHandler
    public void init(cpw.mods.fml.common.event.FMLInitializationEvent event) {
        com.erul.industry.halo.Halo.register(configDirectory);
        if (event.getSide().isClient()) {
            com.erul.industry.nac.NacTooltip.register();
            com.erul.industry.nac.DispatchNei.init();
        }
        MatrixBlocks.registerMachine();
        EdenTile.register();
    }
    @Mod.EventHandler
    public void postInit(FMLPostInitializationEvent event) {
        BloodsteelRecipes.register();
        EdenRecipes.register();
        if (event.getSide().isClient()) ClientTextures.registerMatrix();
    }

    @Mod.EventHandler
    public void loadComplete(cpw.mods.fml.common.event.FMLLoadCompleteEvent event) {
        com.erul.industry.nac.DispatchTile.loadPlans();
        if (event.getSide().isClient()) com.erul.industry.nac.DispatchNei.publish();
        MatrixBlocks.registerTexture();
        BloodsteelRecipes.findDiscoveryRecipes();
        cpw.mods.fml.common.FMLCommonHandler.instance().bus().register(this);
    }
    @Mod.EventHandler
    public void serverStarted(cpw.mods.fml.common.event.FMLServerStartedEvent event) {
        BloodsteelRecipes.findDiscoveryRecipes();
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
        if (event.phase==cpw.mods.fml.common.gameevent.TickEvent.Phase.END && ++clientTicks%40==0
            && cpw.mods.fml.common.FMLCommonHandler.instance().getMinecraftServerInstance()==null)
            BloodsteelRecipes.restoreDiscovery();
    }

    private static void registerFluid(Fluid fluid) {
        if (!FluidRegistry.registerFluid(fluid)) throw new IllegalStateException("Duplicate fluid " + fluid.getName());
    }

    private static final class MaterialItem extends Item {
        private final boolean culture;

        MaterialItem(String key) {
            culture = Part.ORIGIN_DISH.key.equals(key);
            func_77655_b(ID + "." + key);
            // BartWorks uses one resource-pack sprite with a culture-specific tint.
            func_111206_d(culture ? "bartworks:petriDish" : ID + ":" + key);
            func_77637_a(TAB);
        }

        @Override @SideOnly(Side.CLIENT)
        public int func_82790_a(ItemStack stack, int pass) {
            return culture ? 0xFFE16668 : super.func_82790_a(stack, pass);
        }

        @Override @SideOnly(Side.CLIENT) @SuppressWarnings({"rawtypes", "unchecked"})
        public void func_77624_a(ItemStack stack, EntityPlayer player, List lines, boolean advanced) {
            lines.add("§6◆ §f" + StatCollector.func_74838_a(func_77658_a() + ".tip"));
        }
    }
}
