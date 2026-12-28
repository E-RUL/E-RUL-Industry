package com.erul.industry;

import static com.erul.industry.PlantLayout.*;
import static com.erul.industry.PlantLayout.Kind.*;
import static com.gtnewhorizon.structurelib.structure.StructureUtility.*;
import static gregtech.api.enums.HatchElement.*;
import static gregtech.api.util.GTStructureUtility.buildHatchAdder;

import com.gtnewhorizon.structurelib.structure.IStructureDefinition;
import com.gtnewhorizon.structurelib.structure.StructureDefinition;
import gregtech.api.interfaces.tileentity.IGregTechTileEntity;
import gregtech.api.util.MultiblockTooltipBuilder;
import gregtech.api.casing.Casings;
import gregtech.api.interfaces.IHatchElement;
import gregtech.api.interfaces.metatileentity.IMetaTileEntity;
import gregtech.api.util.IGTHatchAdder;
import gregtech.api.util.HatchElementBuilder;
import gregtech.api.GregTechAPI;
import gregtech.api.metatileentity.implementations.MTEHatch;
import gregtech.api.metatileentity.implementations.MTEHatchDynamo;
import gtnhlanth.common.hatch.MTEHatchInputBeamline;
import gtnhlanth.common.hatch.MTEHatchOutputBeamline;
import java.util.Collections;
import java.util.List;
import java.util.function.Predicate;
import java.util.Arrays;
import net.minecraft.item.ItemStack;
import net.minecraft.world.World;

final class PlantStructure {
    // GT reads tooltips in postInit, before loadComplete assigns the pulse casing texture.
    static final class Shape {
        static final IStructureDefinition<SubspacePlant> DEFINITION = build();
    }

    enum Port implements IHatchElement<SubspacePlant> {
        VOID_OUT(VoidHatch.class, "虚能输出仓"), VOID_IN(VoidHatch.class, "虚能输入仓"),
        BEAM_IN(MTEHatchInputBeamline.class, "束流输入仓"), BEAM_OUT(MTEHatchOutputBeamline.class, "束流输出仓");

        final Class<? extends IMetaTileEntity> type;
        final String label;
        Port(Class<? extends IMetaTileEntity> type, String label) { this.type = type; this.label = label; }
        @Override public List<Class<? extends IMetaTileEntity>> mteClasses() { return Collections.singletonList(type); }
        @Override public String getDisplayName() { return label; }
        @Override public String getDescriptionLangKey() { return label; }
        @Override public long count(SubspacePlant plant) { return plant.portCount(this); }
        @Override public IGTHatchAdder<SubspacePlant> adder() { return (plant,tile,id) -> plant.port(tile,this); }
        @Override public boolean matchesHatch(IMetaTileEntity mte) {
            return type.isInstance(mte) && (!(mte instanceof VoidHatch) || ((VoidHatch)mte).output == (this == VOID_OUT));
        }
    }

    static String panelHint(Kind k) {
        switch (k) {
            case DISH: return "虚能输出仓 ≥1、UIV+ 能源仓 ≥1（含多安/激光）、维护仓";
            case REACTOR: return "虚能输入仓 ≥1、流体输入仓 ≥1、UIV+ 动力仓恰好 1（含充能/鸿蒙无线）、维护仓";
            case SIPHON: return "束流输出仓 ≥1、UIV+ 能源仓 ≥1（含多安/激光）、维护仓";
            default: return "输入总线 ≥1、UIV+ 能源仓 ≥1（含多安/激光）、输出总线或束流输出仓 ≥1、束流输入仓、流体输入仓、维护仓";
        }
    }

    private static boolean eligible(Kind kind, ItemStack stack) {
        int id = stack.func_77960_j();
        if (id < 0 || id >= GregTechAPI.METATILEENTITIES.length) return false;
        IMetaTileEntity part = GregTechAPI.METATILEENTITIES[id];
        if (part instanceof VoidHatch) return ((VoidHatch)part).output == (kind == DISH);
        if (part instanceof MTEHatchDynamo || Energy.matchesHatch(part) || ExoticEnergy.matchesHatch(part))
            return part instanceof MTEHatch && ((MTEHatch)part).mTier >= PulseTile.MIN_TIER;
        return true;
    }

    private static com.gtnewhorizon.structurelib.structure.IStructureElement<SubspacePlant> panel(Kind kind) {
        HatchElementBuilder<SubspacePlant> h = buildHatchAdder(SubspacePlant.class);
        switch (kind) {
            case DISH: h.atLeast(Port.VOID_OUT, Energy.or(ExoticEnergy), Maintenance); break;
            case REACTOR: h.atLeast(Port.VOID_IN, InputHatch, ExoticDynamo.or(Dynamo), Maintenance); break;
            case SIPHON: h.atLeast(Port.BEAM_OUT, Energy.or(ExoticEnergy), Maintenance); break;
            case ACCELERATOR:
                h.atLeast(Port.BEAM_IN, Port.BEAM_OUT, InputBus, OutputBus, InputHatch, Energy.or(ExoticEnergy), Maintenance);
                break;
        }
        // BlockRenderer enables GT's hatch channel for the creative dummy. Preview the casing fallback
        // while retaining the real enumerable hatch element, dot and tooltip for this exact position.
        Predicate<? super SubspacePlant> complete = h.getReject();
        h.shouldReject(plant -> plant.preview || complete.test(plant));
        h.hatchItemFilterAnd(plant -> item -> eligible(kind,item));
        return h.casingIndex(PulseTile.skin).hint(1).hint(() -> panelHint(kind)).buildAndChain(SubspaceBlocks.STOCK,0);
    }

    private static IStructureDefinition<SubspacePlant> build() {
        StructureDefinition.Builder<SubspacePlant> builder = IStructureDefinition.builder();
        for (Kind kind : Kind.values()) {
            String[][] layers = transpose(rows(kind, MAX_COMBS));
            for (int z=0; z<layers.length; z=next(kind,z)) {
                // The repeated comb has no end cap. Share one compiled definition for all the extensions.
                if (kind==SIPHON && z>9) break;
                builder.addShape(piece(kind,z), Arrays.copyOfRange(layers,z,Math.min(layers.length,next(kind,z))));
            }
        }
        builder.addElement('s', Casings.SuperconductingCoilBlock.asElement());
        builder.addElement('k', Casings.FusionCoilBlock.asElement());
        builder.addElement('h', Casings.ShieldedAcceleratorCasing.asElement());
        for (Kind kind : Kind.values()) builder.addElement(kind.service, panel(kind));
        String additional = "ajnp";
        for (int i=0; i<additional.length(); i++) {
            SubspaceBlocks.Part part = SubspaceBlocks.Part.values()[PulseLayout.KEYS.length()+i];
            builder.addElement(additional.charAt(i), ofBlock(part.block(), part.meta));
        }
        for (int i = 0; i < PulseLayout.KEYS.length(); i++) {
            SubspaceBlocks.Part p = SubspaceBlocks.Part.values()[i];
            builder.addElement(PulseLayout.KEYS.charAt(i), ofBlock(p.block(), p.meta));
        }
        return builder.build();
    }

    static int projection(ItemStack trigger, boolean preview) {
        int count = trigger == null ? 1 : trigger.field_77994_a;
        // BlockRenderer probes successive tiers from one until the block count stops changing.
        return Math.max(MIN_COMBS, Math.min(MAX_COMBS, preview ? count + MIN_COMBS - 1 : count));
    }

    static int next(Kind kind,int z) { return kind==SIPHON && z==0 ? 9 : z+kind.slice(); }
    static String piece(Kind kind,int z) { return kind.piece(kind==SIPHON && z>0 ? 9 : z); }

    static int[] position(IGregTechTileEntity base, Kind kind, int x,int y,int z) {
        int[] offset=new int[3];
        com.gtnewhorizon.structurelib.alignment.enumerable.ExtendedFacing.of(base.getFrontFacing())
            .getWorldOffset(new int[]{x-kind.controlX(),kind.controlY()-y,z-kind.controlZ()},offset);
        offset[0]+=base.getXCoord(); offset[1]+=base.getYCoord(); offset[2]+=base.getZCoord();
        return offset;
    }

    static int combs(IGregTechTileEntity base) {
        World world=base.getWorld();
        int n=MIN_COMBS;
        while (n<MAX_COMBS) {
            int[] p=position(base,SIPHON,0,1,5+n*8);
            if (!world.func_72899_e(p[0],p[1],p[2]) || world.func_147439_a(p[0],p[1],p[2])!=SubspaceBlocks.STOCK
                    || world.func_72805_g(p[0],p[1],p[2])!=SubspaceBlocks.Part.CONDUIT.meta) break;
            n++;
        }
        return n;
    }

    static boolean loaded(IGregTechTileEntity base, Kind kind, int groups) {
        int[] a=position(base,kind,-kind.width/2,kind.controlY(),0);
        int[] b=position(base,kind,kind.width/2,kind.controlY(),kind.depth(groups)-1);
        for (int cx=Math.min(a[0],b[0])>>4;cx<=Math.max(a[0],b[0])>>4;cx++) {
            for (int cz=Math.min(a[2],b[2])>>4;cz<=Math.max(a[2],b[2])>>4;cz++) {
                if (!base.getWorld().func_72899_e(cx<<4,base.getYCoord(),cz<<4)) return false;
            }
        }
        return true;
    }

    static MultiblockTooltipBuilder tooltip(Kind kind) {
        MultiblockTooltipBuilder tip = new MultiblockTooltipBuilder();
        String[] uses = {
            "捕获亚空间裂隙向现实空间逸散的虚能。",
            "在强空间约束场中激发虚能与氢的反应，诱导自由亚子形成。",
            "收集弥散的自由亚子，将其转化为束缚态。列阵越大，采集越快。",
            "使粒子束与靶材对撞，合成材料或引出定向束流。"
        };
        tip.addInfo(uses[kind.ordinal()]);
        if (kind == SIPHON) tip.beginVariableStructureBlock(33, 33, 29, 29, 25, 97, true);
        else tip.beginStructureBlock(kind.width, kind.height, kind.depth, true);
        tip.addController(kind==DISH ? "碟下接收翼" : kind==REACTOR ? "前下方约束翼" :
            kind==SIPHON ? "首组汇流端" : "对撞核心前壁");
        tip.addStructureInfo("主控水平朝外，提示点 1 的亚空间机械外壳可换仓。")
            .addStructureInfo("仓口朝外，管线接仓室正面。可选维护仓。");
        switch (kind) {
            case DISH:
                tip.addStructureInfo("碟轴对准同维度已加载裂隙，允许偏转 ±45°。")
                    .addStructureInfo("距环心最远 640 格。")
                    .addStructureInfo("接 UIV+ 能源仓、虚能输出仓，经空间管道送往反应堆。");
                break;
            case REACTOR:
                tip.addStructureInfo("空间管道接虚能输入仓，氢气接流体输入仓。")
                    .addStructureInfo("装一只 UIV+ 动力仓，普通仓接负载。")
                    .addStructureInfo("充能、鸿蒙无线动力仓需绑定所有者。");
                break;
            case SIPHON:
                tip.addStructureInfo("沿后方扩建，每组加深 8 格。预览 1～10 档对应 3～12 组。")
                    .addStructureInfo("建造时手持 3～12 个投影器，数量等于组数。")
                    .addStructureInfo("采集范围从捕获板向外延伸 4 区块。")
                    .addStructureInfo("接 UIV+ 能源仓和束流输出仓，可先蓄积再接下游。")
                    .addStructureInfo("束流仓正面相对，用 GT 束流管直连，间距至多 129 格。");
                break;
            case ACCELERATOR:
                tip.addStructureInfo("中央与两环均可换仓。接 UIV+ 能源仓和输入总线。")
                    .addStructureInfo("液态靶材接流体输入仓。制锭接束流输入仓和输出总线。")
                    .addStructureInfo("粒子直出接束流输出仓，沿正面用 GT 束流管直连。");
                break;
        }
        if (kind == SIPHON || kind == ACCELERATOR) {
            tip.addStructureInfo("无线束流仓按混乱科技或 GTNL 各自的方式成对绑定。")
                .addStructureInfo("过滤输出仓勾选要发送的粒子，束缚态亚子选 Ψ。");
        }
        tip.addStructureHint(panelHint(kind),1);
        return tip.toolTipFinisher();
    }
}
