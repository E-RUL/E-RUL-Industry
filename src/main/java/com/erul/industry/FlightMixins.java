package com.erul.industry;

import com.gtnewhorizon.gtnhmixins.ILateMixinLoader;
import com.gtnewhorizon.gtnhmixins.LateMixin;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import org.spongepowered.asm.lib.Opcodes;
import org.spongepowered.asm.lib.tree.*;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;

@LateMixin
public final class FlightMixins implements ILateMixinLoader, IMixinConfigPlugin {
    @Override public String getMixinConfig() { return "mixins.erulindustry.flight.json"; }
    @Override public List<String> getMixins(Set<String> mods) {
        return Arrays.asList("FuelLoader", "CargoFuel", "RocketExhaust", "ChemicalEngine", "RocketEngine", "StarMiningMixin");
    }
    @Override public void onLoad(String name) {}
    @Override public String getRefMapperConfig() { return null; }
    @Override public boolean shouldApplyMixin(String target, String mixin) { return true; }
    @Override public void acceptTargets(Set<String> own, Set<String> others) {}
    @Override public List<String> getMixins() { return null; }
    @Override public void preApply(String target, ClassNode node, String mixin, IMixinInfo info) {}

    // GT injects its pollution calculation into the rocket update. Only change that calculation's tier.
    @Override public void postApply(String target, ClassNode node, String mixin, IMixinInfo info) {
        if (!mixin.endsWith(".RocketExhaust")) return;
        for (MethodNode method : node.methods) {
            if (!method.name.contains("gt5u$addRocketPollution")) continue;
            for (AbstractInsnNode insn : method.instructions.toArray()) {
                if (!(insn instanceof MethodInsnNode)) continue;
                MethodInsnNode call = (MethodInsnNode)insn;
                if (!call.name.equals("getRocketTier") || !call.desc.equals("()I")) continue;
                InsnList filter = new InsnList();
                filter.add(new VarInsnNode(Opcodes.ALOAD, 0));
                filter.add(new MethodInsnNode(Opcodes.INVOKESTATIC, "com/erul/industry/WildfireFlight",
                    "pollutionTier", "(ILmicdoodle8/mods/galacticraft/api/prefab/entity/EntityAutoRocket;)I", false));
                method.instructions.insert(call, filter);
                method.maxStack++;
                return;
            }
        }
    }
}
