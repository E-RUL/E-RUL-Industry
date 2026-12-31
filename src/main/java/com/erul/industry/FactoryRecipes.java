package com.erul.industry;

import static com.erul.industry.FactoryBlocks.Part.*;
import static com.erul.industry.IndustryAssembly.metal;
import static gregtech.api.enums.Materials.*;
import static gregtech.api.enums.TierEU.*;

import com.erul.industry.FactoryBlocks.Part;
import cpw.mods.fml.common.registry.GameRegistry;
import gregtech.api.enums.ItemList;
import gregtech.api.enums.OrePrefixes;
import gregtech.api.recipe.RecipeMaps;
import java.util.EnumSet;
import net.minecraft.item.ItemStack;
import net.minecraftforge.fluids.FluidStack;

/** Each call is one native assembler batch. No substitutes for the researched working parts. */
final class FactoryRecipes {
    private final EnumSet<Part> done = EnumSet.noneOf(Part.class);

    static void register() { new FactoryRecipes().batches(); }

    private static ItemStack vanilla(String name,int n) {
        return new ItemStack(GameRegistry.findBlock("minecraft",name),n,0);
    }
    private static ItemStack plate(int n) { return metal("plateTungstenSteel",n); }
    private static ItemStack skin(int n) { return metal("plateNaquadahAlloy",n); }
    private static ItemStack bolt(int n) { return metal("screwHSSS",n); }
    private static ItemStack rib(int n) { return metal("stickLongTritanium",n); }
    private static ItemStack seal(int n) { return metal("ringOsmiridium",n); }
    private static ItemStack foil(int n) { return metal("foilGold",n); }
    private static ItemStack z(int level,int n) { return DeepSpace.part(level,OrePrefixes.plate,n); }
    private static FluidStack binder(int n) { return Polybenzimidazole.getMolten(n); }

    private void make(Part out,int count,long eu,int time,FluidStack f,ItemStack... in) {
        NeuralCircuits.validate(in,new FluidStack[]{f},false);
        if (!done.add(out) || in.length>6 || EdenRecipes.recipe(in).fluidInputs(f).itemOutputs(out.stack(count))
            .duration(time).eut(eu).addTo(RecipeMaps.assemblerRecipes).isEmpty())
            throw new IllegalStateException("Factory assembler recipe " + out);
    }

    private void batches() {
        make(PORCELAIN,64,RECIPE_UV,160,binder(1152),
            vanilla("hardened_clay",48),vanilla("quartz_block",16),plate(16),metal("foilOsmiridium",32),z(1,8));
        make(GIRDER,64,RECIPE_UHV,200,DeepSpace.molten(1,1152),
            metal("frameGtHSSS",16),rib(32),plate(32),bolt(64),skin(8));
        make(SATIN,64,RECIPE_UV,140,binder(576),
            metal("foilOsmiridium",64),plate(24),bolt(32),z(2,8));
        make(DECK,64,RECIPE_UV,140,Polytetrafluoroethylene.getMolten(1152),
            metal("frameGtTungstenSteel",16),plate(32),metal("screwTungstenSteel",64),rib(8));
        make(SOCKET,16,RECIPE_UHV,200,binder(1152),
            GIRDER.stack(8),SATIN.stack(16),skin(16),seal(16),metal("wireGt01SuperconductorUV",8));
        make(LINER,16,RECIPE_UHV,200,NaquadahAlloy.getMolten(576),
            DECK.stack(16),metal("wireFineElectrumFlux",32),bolt(32),z(2,8));
        make(FLANGE,32,RECIPE_UHV,160,binder(576),
            SATIN.stack(16),seal(32),bolt(64),metal("plateDoubleTungstenSteel",8));
        make(REFRACTORY,32,RECIPE_UHV,180,Copper.getMolten(2304),
            vanilla("nether_brick",32),metal("plateDoubleTungstenSteel",16),skin(8),z(2,8));
        make(CRYO,32,RECIPE_UHV,180,SuperCoolant.getFluid(4000),
            FLANGE.stack(4),rib(16),metal("foilPolybenzimidazole",64),metal("wireGt16NiobiumTitanium",8));
        make(HOT,32,RECIPE_UHV,180,NaquadahAlloy.getMolten(1152),
            FLANGE.stack(4),REFRACTORY.stack(16),rib(16),skin(8));
        make(INDEX,32,RECIPE_UHV,180,binder(576),
            PORCELAIN.stack(16),Lapis.getDust(16),metal("wireFineElectrumFlux",32),z(2,4));
        make(LOUVER,32,RECIPE_UHV,160,Polytetrafluoroethylene.getMolten(576),
            PORCELAIN.stack(16),SATIN.stack(8),metal("foilOsmiridium",64),bolt(16));
        make(RAIL,32,RECIPE_UEV,200,DeepSpace.molten(2,576),
            GIRDER.stack(16),rib(32),metal("plateTritanium",16),metal("ringTranscendentMetal",4));
        make(COPPER,64,RECIPE_UEV,240,Copper.getMolten(4608),
            metal("wireGt16NiobiumTitanium",16),metal("foilPolybenzimidazole",64),z(2,16),seal(16));
        make(YOKE,64,RECIPE_UEV,240,DeepSpace.molten(2,1152),
            plate(32),metal("plateDoubleTungstenSteel",16),skin(16),bolt(32),metal("foilOsmiridium",32));
        make(CRANE,32,RECIPE_UEV,240,binder(1152),
            GIRDER.stack(32),RAIL.stack(8),bolt(32),ItemList.Electric_Motor_UV.get(2),foil(32));
        make(ENAMEL,32,RECIPE_UHV,180,Polytetrafluoroethylene.getMolten(1152),
            FLANGE.stack(4),PORCELAIN.stack(16),Emerald.getDust(4),metal("foilPolybenzimidazole",32));
        make(VISION,32,RECIPE_UHV,220,binder(1152),
            vanilla("glass",32),metal("foilPolytetrafluoroethylene",64),seal(16),z(1,16),foil(16));
        make(LENS,8,RECIPE_UEV,240,binder(576),
            VISION.stack(16),INDEX.stack(8),seal(16),ItemList.Emitter_UV.get(2),z(3,4));

        make(BASALT,64,RECIPE_UHV,180,DeepSpace.molten(1,1152),
            vanilla("obsidian",64),plate(32),skin(8),foil(16));
        make(IVORY,64,RECIPE_UHV,180,binder(1152),
            vanilla("quartz_block",64),metal("foilOsmiridium",32),foil(16),z(2,16));
        make(ORRERY,32,RECIPE_UEV,200,Gold.getMolten(1152),
            rib(16),foil(64),metal("wireFineElectrumFlux",16),z(3,4));
        make(SACRISTY,16,RECIPE_UHV,200,binder(1152),
            BASALT.stack(16),ORRERY.stack(8),seal(16),metal("wireGt01SuperconductorUV",8));
        make(LUMEN,16,RECIPE_UHV,200,Gold.getMolten(576),
            vanilla("glowstone",16),IVORY.stack(8),seal(8),VISION.stack(8));
        make(SIGIL,16,RECIPE_UHV,180,DeepSpace.molten(2,576),
            BASALT.stack(16),foil(16),Lapis.getDust(8),metal("wireFineElectrumFlux",16));
        make(AMETHYST,16,RECIPE_UHV,160,binder(576),
            VISION.stack(16),ORRERY.stack(4),Amethyst.getDust(4),foil(16));
        make(TURQUOISE,16,RECIPE_UHV,160,binder(576),
            VISION.stack(16),ORRERY.stack(4),Lapis.getDust(4),Emerald.getDust(4));

        // Install one working unit per mount. No conversion from unrestricted decorative stock.
        mount(INDUCTOR,SubspaceBlocks.Part.COIL,COPPER);
        mount(BUS,SubspaceBlocks.Part.CONDUIT,LINER);
        mount(PHASE,SubspaceBlocks.Part.PHASE,YOKE);
        mount(DRIVE,SubspaceBlocks.Part.TRACK,RAIL);
        mount(FOCUS,SubspaceBlocks.Part.PROJECTOR,LENS);
        mount(LOGIC,SubspaceBlocks.Part.NERVE,SOCKET);
        if (!done.equals(EnumSet.allOf(Part.class))) throw new IllegalStateException("Missing factory recipe");
    }

    private void mount(Part out,SubspaceBlocks.Part unit,Part housing) {
        make(out,1,RECIPE_UEV,60,binder(144),unit.stack(),housing.stack(1),bolt(4));
    }
}
