package com.erul.industry;

import static com.erul.industry.EdenRecipes.recipe;
import static com.erul.industry.EdenRecipes.stack;
import static com.erul.industry.Industry.Part.*;
import static com.erul.industry.SubspaceBlocks.Part.*;
import static gregtech.api.enums.ItemList.*;
import static gregtech.api.enums.Materials.*;
import static gregtech.api.enums.TierEU.RECIPE_UIV;

import gregtech.api.recipe.RecipeMap;
import gregtech.api.recipe.RecipeMapBuilder;
import gregtech.api.recipe.RecipeMaps;
import gregtech.api.util.GTOreDictUnificator;
import gregtech.api.util.GTRecipe;
import gregtech.api.util.GTRecipeBuilder;
import java.util.Collection;
import java.util.ArrayList;
import java.util.List;
import gtnhlanth.common.beamline.Particle;
import gtnhlanth.common.register.LanthItemList;
import gtPlusPlus.core.material.MaterialsElements;
import gregtech.api.enums.Materials;
import gregtech.api.enums.OrePrefixes;
import net.minecraftforge.fluids.FluidRegistry;
import net.minecraft.item.ItemStack;
import net.minecraftforge.fluids.FluidStack;

/** Registered once. Server-side batches consume the same GT recipes that NEI displays. */
final class ParticleRecipes {
    static final int CYCLE = 20, REACTION_TICKS = 400, VOID_COST = 2400, YAZI_YIELD = 240_000;
    static final int COLLECT_EU = 1_966_080, COMB_EU = 122_880, GENERATE_EU = 31_457_280;
    static final RecipeMap<?> REACTIONS = RecipeMapBuilder.of("erulindustry.recipe.void_reaction")
        .maxIO(0, 0, 1, 0).minInputs(0, 1).build();
    static final RecipeMap<?> CAPTURE = RecipeMapBuilder.of("erulindustry.recipe.yazi_siphon")
        .maxIO(1, 1, 0, 0).minInputs(1, 0).build();
    static final RecipeMap<?> TARGETS = RecipeMapBuilder.of("erulindustry.recipe.mobius")
        .maxIO(2, 1, 2, 1).minInputs(0, 0).useSpecialSlot().frontend(MobiusFrontend::new).build();
    static GTRecipe reaction, siphon, hes, aus;
    static final List<GTRecipe> metals = new ArrayList<>();
    static final int RATE = 4096;
    static final int[] ENERGIES = {1, 100, 5000, 100000};
    static final List<BeamRecipe> beams = new ArrayList<>();

    static final class BeamRecipe {
        final GTRecipe recipe;
        final Particle particle;
        final int circuit;
        BeamRecipe(GTRecipe r,Particle p,int c) { recipe=r; particle=p; circuit=c; }
    }

    // These two pages describe physical world cycles. Only target transmutation follows pack acceleration.
    static void alignCycles() {
        reaction.mDuration = REACTION_TICKS;
        siphon.mDuration = CYCLE;
        for (BeamRecipe beam:beams) beam.recipe.mDuration=CYCLE;
    }

    static FluidStack bound(int amount) { return new FluidStack(Industry.BOUND_YAZI, amount); }

    private static GTRecipe add(RecipeMap<?> map, GTRecipeBuilder builder) {
        Collection<GTRecipe> added = builder.addTo(map);
        if (added.size() != 1) throw new IllegalStateException("Invalid particle recipe in " + map.unlocalizedName);
        return added.iterator().next();
    }

    private static void assemble(ItemStack out, ItemStack... in) {
        FluidStack solder = SolderingAlloy.getMolten(288);
        NeuralCircuits.validate(in, new FluidStack[]{solder}, false);
        add(RecipeMaps.assemblerRecipes, recipe(in).fluidInputs(solder).itemOutputs(out).duration(200).eut(RECIPE_UIV));
    }

    private static ItemStack gt(OrePrefixes form, Materials material, int amount) {
        return GTOreDictUnificator.get(form, material, amount);
    }

    static void register() {
        ItemStack pipes = SpatialPipe.item.func_77946_l();
        pipes.field_77994_a = 32;
        assemble(pipes, CONDUIT.stack(), COIL.stack(), gt(OrePrefixes.stickLong, Tritanium, 16),
            gt(OrePrefixes.foil, Polybenzimidazole, 32), gt(OrePrefixes.ring, Osmiridium, 16),
            gt(OrePrefixes.wireGt01, SuperconductorUEV, 8), DeepSpace.part(1, OrePrefixes.frameGt, 4), stack(MEMBRANE, 2));
        assemble(VoidHatch.outputItem, Hull_UIV.get(1), Emitter_UIV.get(1), Electric_Pump_UIV.get(1),
            gt(OrePrefixes.ring, TranscendentMetal, 4), gt(OrePrefixes.wireGt01, SuperconductorUEV, 4),
            CONDUIT.stack(), DeepSpace.part(2, OrePrefixes.plate, 4), MEMBRANE.stack());
        assemble(VoidHatch.inputItem, Hull_UIV.get(1), Sensor_UIV.get(1), Electric_Pump_UIV.get(1),
            gt(OrePrefixes.ring, TranscendentMetal, 4), gt(OrePrefixes.foil, Polybenzimidazole, 16),
            CONDUIT.stack(), DeepSpace.part(2, OrePrefixes.ring, 4), NEURAL_MESH.stack());
        assemble(DOSIMETER.stack(), Sensor_UIV.get(1), Cover_ActivityDetector.get(1),
            gt(OrePrefixes.plate, Osmiridium, 2), gt(OrePrefixes.wireFine, ElectrumFlux, 8),
            PLATE.stack(), DeepSpace.part(3, OrePrefixes.screw, 4), NEURAL_MESH.stack());
        assemble(YAZI_COVER.stack(), Cover_FluidDetector.get(1), Sensor_UIV.get(1),
            gt(OrePrefixes.foil, Polybenzimidazole, 8), gt(OrePrefixes.wireFine, ElectrumFlux, 8),
            CONDUIT.stack(), DeepSpace.part(3, OrePrefixes.ring, 2), NEURAL_MESH.stack());

        reaction = add(REACTIONS, recipe().fluidInputs(Hydrogen.getGas(2_000_000))
            .setNEIDesc("每批另耗 2,400 虚能 · 400 t（20 秒）", "80% 向附近注入 240,000 点自由亚子", "20% 仅发电 31,457,280 EU/t × 400 t")
            .duration(REACTION_TICKS).eut(0));
        // Index the non-consumable plate. Show the rate and cost of the smallest complete array.
        ItemStack plate = PLATE.stack();
        plate.field_77994_a = 0;
        int groups = PlantLayout.MIN_COMBS;
        siphon = add(CAPTURE, recipe(plate).itemOutputs(icon(BeamTransport.YAZI, FreeYazi.rate(groups))).fake()
            .setNEIDesc("图示 3 组满载 · 捕获板外扩 12 区块", "每组每秒吸取至多 2,000 点，每 8 点产出组数等量的 Ψ",
                "3 / 6 / 9 / 12 组上限 2,250 / 9,000 / 20,250 / 36,000 Ψ/s", "每组缓存 131,072 Ψ")
            .duration(CYCLE).eut(groups * COMB_EU));
        FluidStack plasma = Helium.getPlasma(1000);
        ItemStack infused = InfusedGold.getDust(16);
        if (plasma == null || !"plasma.helium".equals(plasma.getFluid().getName()) || infused == null)
            throw new IllegalStateException("Missing helium plasma or infused gold dust");
        couple(1, Infinity.getMolten(2304), SubspaceMetals.hes.getMolten(576), 512);
        couple(2, CosmicNeutronium.getMolten(2304), DeepSpace.molten(1, 576), 1024);
        couple(3, MaterialsElements.STANDALONE.HYPOGEN.getFluidStack(2304), SubspaceMetals.aus.getMolten(576), 1536);
        couple(4, SpaceTime.getMolten(2304), SubspaceMetals.aus.getMolten(576), 2048);
        couple(5, Eternity.getMolten(2304), BlackDwarfMatter.getMolten(576), 4096);
        hes = transmute(recipe().fluidInputs(plasma), SubspaceMetals.hes.getMolten(2304), 256);
        aus = transmute(recipe(infused), SubspaceMetals.aus.getMolten(2304), 1024);
        // Index the retired fluid for GT input-hatch filtering. No process creates it any more.
        add(TARGETS,recipe().fluidInputs(bound(1)).itemOutputs(icon(BeamTransport.YAZI,1)).fake()
            .setNEIDesc("旧库存仅限哈尔、奥斯 · 每升抵 1 Ψ").duration(1).eut(0));
        direct(Particle.PHOTON,Redstone);
        direct(Particle.ELECTRON,Copper);
        direct(Particle.PROTON,target("hydrogen",Hydrogen));
        direct(Particle.NEUTRON,target("deuterium",Deuterium));
        direct(Particle.ALPHA,plasma);
        direct(Particle.MUON,Lead);
        direct(Particle.TAU,Tungsten);
        direct(Particle.ELECTRONNEUTRINO,Silicon);
        direct(Particle.MUONNEUTRINO,Nickel);
        direct(Particle.TAUNEUTRINO,Platinum);
        direct(Particle.PION,Carbon);
        direct(Particle.ETA,Boron);
        direct(Particle.LAMBDA,Titanium);
        direct(Particle.OMEGA,Iridium);
        direct(Particle.JPSI,Osmium);
        direct(Particle.UPSILON,Neutronium);
        direct(Particle.GLUEBALL,Naquadria);
        direct(Particle.WBOSON,target("americium",Americium));
        direct(Particle.ZBOSON,target("plutonium",Plutonium));
        direct(Particle.HIGGS,target("oganesson",Flerovium));
        direct(Particle.GRAVITON,CosmicNeutronium);
    }

    private static void couple(int index, FluidStack primary, FluidStack auxiliary, int cost) {
        DeepSpace metal = DeepSpace.COUPLED[index - 1];
        if (primary == null || auxiliary == null || primary.amount != 2304 || auxiliary.amount != 576
                || primary.getFluid() == auxiliary.getFluid()) throw new IllegalStateException("Missing feed for " + metal.key);
        transmute(recipe().fluidInputs(primary, auxiliary), new FluidStack(metal.melt, 2304), cost);
    }

    // GT's special slot is indexed by NEI, outside the consumable bus input array.
    private static GTRecipe transmute(GTRecipeBuilder target, FluidStack metal, int cost) {
        boolean coupled = target.getFluidInputs().length == 2;
        GTRecipe r = add(TARGETS, target.fluidOutputs(metal).special(icon(BeamTransport.YAZI, 1)).specialValue(cost)
            .setNEIDesc("无电路 · " + (coupled ? "仅限束流 " : "束流输入 ") + cost + " Ψ / 批")
            .duration(CYCLE).eut(RECIPE_UIV));
        metals.add(r);
        return r;
    }

    private static ItemStack icon(Particle particle,int count) {
        return new ItemStack(LanthItemList.PARTICLE_ITEM,count,particle.getId());
    }

    private static Object target(String name, Materials material) {
        FluidStack plasma = FluidRegistry.getFluidStack("plasma." + name,1000);
        if (plasma==null) plasma=material.getPlasma(1000);
        if (plasma!=null) return plasma;
        if (material==Flerovium) return FluidRegistry.getFluidStack("plasma.thorium",1000);
        if (material==Hydrogen || material==Deuterium) return material.getGas(1000);
        return material;
    }

    private static void direct(Particle particle,Object target) {
        ItemStack dust = target instanceof Materials ? ((Materials)target).getDust(1) : null;
        if (dust==null && !(target instanceof FluidStack)) throw new IllegalStateException("Missing target " + particle);
        for (int i=0;i<ENERGIES.length;i++) {
            GTRecipeBuilder builder = dust==null ? recipe().fluidInputs(((FluidStack)target).copy()) : recipe(dust.func_77946_l());
            GTRecipe r=add(TARGETS,builder.circuit(i+1).itemOutputs(icon(particle,1))
                .setNEIDesc("电路 "+(i+1)+" · "+ENERGIES[i]+" keV · 聚焦 100%", "束流输出仓合计 4,096/s")
                .duration(CYCLE).eut(RECIPE_UIV));
            beams.add(new BeamRecipe(r,particle,i+1));
        }
    }
}
