package com.erul.industry;

import static org.objectweb.asm.Opcodes.*;
import makamys.mixingasm.api.MixinSafeTransformer;
import net.minecraft.launchwrapper.IClassTransformer;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.tree.*;

/** Runs before GT reads Particle.VALUES or constructs ItemParticle's subtype tables. */
@MixinSafeTransformer
public final class BeamTransformer implements IClassTransformer {
    private static final String PARTICLE = "gtnhlanth/common/beamline/Particle";
    private static final String BEAM = "gregtech/common/tileentities/machines/multi/beamcrafting/";
    private static final String FORCE = BEAM + "MTEBeamMultiBase$FundamentalForce";

    @Override public byte[] transform(String name, String target, byte[] bytes) {
        boolean particle = "gtnhlanth.common.beamline.Particle".equals(target);
        boolean input = "gtnhlanth.common.hatch.MTEHatchInputBeamline".equals(target);
        boolean connector = "gtnhlanth.common.hatch.MTEHatchBeamlineConnector".equals(target);
        boolean accelerator = "gtnhlanth.common.tileentity.MTELINAC".equals(target)
            || "gtnhlanth.common.tileentity.MTESynchrotron".equals(target);
        boolean wirelessIn = "com.science.gtnl.common.machine.hatch.WirelessBeamlineInputHatch".equals(target);
        boolean wirelessOut = "com.science.gtnl.common.machine.hatch.WirelessBeamlineOutputHatch".equals(target);
        if (bytes == null || !wirelessIn && !wirelessOut && !particle && !accelerator && !input && !connector && !"com.MessTech.common.machine.OmegaStructureBase".equals(target))
            return bytes;
        ClassNode node = new ClassNode();
        new ClassReader(bytes).accept(node, 0);
        boolean changed = false;
        for (MethodNode method : node.methods) {
            if (particle && method.name.equals("<clinit>")) {
                for (AbstractInsnNode insn : method.instructions.toArray()) {
                    if (insn.getOpcode() == PUTSTATIC && ((FieldInsnNode)insn).name.equals("$VALUES")) {
                        appendYazi(method, insn);
                        changed = true;
                    }
                }
            } else if ((wirelessIn || wirelessOut) && (method.name.equals("saveNBTData") || method.name.equals("loadNBTData"))) {
                // GTNL removes eDATA for transient signals. Persist paid pulses after its reset.
                for (AbstractInsnNode insn : method.instructions.toArray()) {
                    if (insn.getOpcode() != RETURN) continue;
                    InsnList code = new InsnList();
                    code.add(new VarInsnNode(ALOAD, 0));
                    code.add(new VarInsnNode(ALOAD, 1));
                    code.add(new MethodInsnNode(INVOKESTATIC, "com/erul/industry/BeamTransport",
                        method.name.startsWith("save") ? "saveFinite" : "loadFinite",
                        "(Lgtnhlanth/common/hatch/MTEHatchBeamlineConnector;Lnet/minecraft/nbt/NBTTagCompound;)V", false));
                    method.instructions.insertBefore(insn, code);
                    changed = true;
                }
            } else if (wirelessOut && (method.name.equals("linkTarget") || method.name.equals("disconnect"))) {
                for (AbstractInsnNode insn : method.instructions.toArray()) {
                    if (insn.getOpcode() != PUTFIELD || !((FieldInsnNode)insn).name.equals("dataPacket")) continue;
                    method.instructions.set(insn, new MethodInsnNode(INVOKESTATIC, "com/erul/industry/BeamTransport",
                        "resetOutput", "(Lgtnhlanth/common/hatch/MTEHatchOutputBeamline;Lgtnhlanth/common/beamline/BeamLinePacket;)V", false));
                    changed = true;
                }
            } else if (input && method.name.equals("moveAround") || wirelessIn && (method.name.equals("linkFrom") || method.name.equals("disconnect"))) {
                // GT expires rate signals after two cycles. A finite pulse remains pending until consumed.
                for (AbstractInsnNode insn : method.instructions.toArray()) {
                    if (!(insn instanceof MethodInsnNode)) continue;
                    MethodInsnNode call = (MethodInsnNode)insn;
                    if (!call.name.equals("setContents") || !call.owner.equals(node.name)
                            || !call.desc.equals("(Lgtnhlanth/common/beamline/BeamLinePacket;)V")) continue;
                    method.instructions.set(call, new MethodInsnNode(INVOKESTATIC,"com/erul/industry/BeamTransport",
                        "expire", "(Lgtnhlanth/common/hatch/MTEHatchInputBeamline;" + call.desc.substring(1),false));
                    changed = true;
                }
            } else if (connector && method.name.equals("onPostTick")) {
                for (AbstractInsnNode insn : method.instructions.toArray()) {
                    if (!(insn instanceof MethodInsnNode)) continue;
                    MethodInsnNode call = (MethodInsnNode)insn;
                    if (!call.name.equals("moveAround") || !call.owner.equals(node.name)) continue;
                    method.instructions.set(call, new MethodInsnNode(INVOKESTATIC,"com/erul/industry/BeamTransport",
                        "moveNative", "(L" + node.name + ";" + call.desc.substring(1),false));
                    changed = true;
                }
            } else if (accelerator && method.name.equals("checkProcessing")) {
                for (AbstractInsnNode insn : method.instructions.toArray()) {
                    if (!(insn instanceof MethodInsnNode) || !((MethodInsnNode)insn).name.equals("getInputInformation")) continue;
                    InsnList code = new InsnList();
                    code.add(new VarInsnNode(ALOAD,0));
                    code.add(new FieldInsnNode(GETFIELD, node.name, "mOutputBeamline", "Ljava/util/ArrayList;"));
                    String info = "Lgtnhlanth/common/beamline/BeamInformation;";
                    code.add(new MethodInsnNode(INVOKESTATIC, "com/erul/industry/BeamTransport", "checkExits",
                        "(" + info + "Ljava/util/List;)" + info, false));
                    method.instructions.insert(insn,code);
                    changed = true;
                }
            } else if (accelerator && method.name.equals("outputPacketAfterRecipe")) {
                // Both machines copy one input to every exit. Account for a finite Ψ pulse at the success point.
                for (AbstractInsnNode insn : method.instructions.toArray()) {
                    if (insn.getOpcode() != RETURN) continue;
                    InsnList code = new InsnList();
                    for (String field : new String[]{"mInputBeamline", "mOutputBeamline"}) {
                        code.add(new VarInsnNode(ALOAD, 0));
                        code.add(new FieldInsnNode(GETFIELD, node.name, field, "Ljava/util/ArrayList;"));
                    }
                    code.add(new MethodInsnNode(INVOKESTATIC, "com/erul/industry/BeamTransport", "settleNative",
                        "(Ljava/util/List;Ljava/util/List;)V", false));
                    method.instructions.insertBefore(insn, code);
                    changed = true;
                }
            } else if ("com.MessTech.common.machine.OmegaStructureBase".equals(target) && method.name.equals("checkMachine")) {
                for (AbstractInsnNode insn : method.instructions.toArray()) {
                    if (!(insn instanceof MethodInsnNode)) continue;
                    MethodInsnNode call = (MethodInsnNode)insn;
                    if (!call.owner.equals(BEAM + "MTEHatchAdvancedOutputBeamline")
                            || !call.name.equals("setInitialParticleList") || !call.desc.equals("(Ljava/util/List;)V")) continue;
                    method.instructions.insertBefore(call, new FieldInsnNode(GETSTATIC, FORCE, "All", "L" + FORCE + ";"));
                    call.desc = "(Ljava/util/List;L" + FORCE + ";)V";
                    changed = true;
                }
            }
        }
        if (!changed) return bytes;
        ClassWriter writer = new ClassWriter(ClassWriter.COMPUTE_MAXS);
        node.accept(writer);
        return writer.toByteArray();
    }

    // Append at the actual array length. The following VALUES = values() then publishes the same ordering.
    private static void appendYazi(MethodNode method, AbstractInsnNode store) {
        int ordinal = method.maxLocals++;
        InsnList code = new InsnList();
        code.add(new InsnNode(DUP));
        code.add(new InsnNode(ARRAYLENGTH));
        code.add(new InsnNode(DUP));
        code.add(new VarInsnNode(ISTORE, ordinal));
        code.add(new InsnNode(ICONST_1));
        code.add(new InsnNode(IADD));
        code.add(new MethodInsnNode(INVOKESTATIC, "java/util/Arrays", "copyOf",
            "([Ljava/lang/Object;I)[Ljava/lang/Object;", false));
        code.add(new TypeInsnNode(CHECKCAST, "[L" + PARTICLE + ";"));
        code.add(new InsnNode(DUP));
        code.add(new VarInsnNode(ILOAD, ordinal));
        code.add(new TypeInsnNode(NEW, PARTICLE));
        code.add(new InsnNode(DUP));
        code.add(new LdcInsnNode("BOUND_YAZI"));
        code.add(new VarInsnNode(ILOAD, ordinal));
        code.add(new InsnNode(ICONST_1));
        code.add(new VarInsnNode(ILOAD, ordinal));
        // Effective inertia and steering charge of the constraint layer, not measured particle properties.
        code.add(new LdcInsnNode(938.27f));
        code.add(new LdcInsnNode(5000f));
        code.add(new LdcInsnNode("bound_yazi"));
        code.add(new LdcInsnNode("Ψ"));
        code.add(new InsnNode(FCONST_1));
        code.add(new LdcInsnNode("观测不一致"));
        code.add(new InsnNode(ICONST_0)); // no random collider yield
        code.add(new LdcInsnNode("gtnhlanth"));
        code.add(new LdcInsnNode("items/particle/bound_yazi"));
        code.add(new MethodInsnNode(INVOKESTATIC, "com/cleanroommc/modularui/drawable/UITexture", "fullImage",
            "(Ljava/lang/String;Ljava/lang/String;)Lcom/cleanroommc/modularui/drawable/UITexture;", false));
        code.add(new MethodInsnNode(INVOKESPECIAL, PARTICLE, "<init>",
            "(Ljava/lang/String;IZIFFLjava/lang/String;Ljava/lang/String;FLjava/lang/String;ILcom/cleanroommc/modularui/drawable/UITexture;)V", false));
        code.add(new InsnNode(AASTORE));
        method.instructions.insertBefore(store, code);
    }
}
