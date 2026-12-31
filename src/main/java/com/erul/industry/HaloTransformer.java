package com.erul.industry;

import static org.objectweb.asm.Opcodes.*;

import makamys.mixingasm.api.MixinSafeTransformer;
import net.minecraft.launchwrapper.IClassTransformer;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.tree.*;

/** Direct Halo integrations for GT, Forestry, Galacticraft and optional client overlays. */
@MixinSafeTransformer
public final class HaloTransformer implements IClassTransformer {
    private static final String PLAYER="Lnet/minecraft/entity/player/EntityPlayer;";
    private static final String LIVING="Lnet/minecraft/entity/EntityLivingBase;";
    private static final String ENTITY="Lnet/minecraft/entity/Entity;";
    private static final String INV="Lnet/minecraft/entity/player/InventoryPlayer;";
    private static final String STACK="Lnet/minecraft/item/ItemStack;";
    private static final String GT_OVERLAY="gregtech.client.BlockOverlayRenderer";
    private static final String GT_MACHINE="gregtech.api.metatileentity.BaseMetaTileEntity";
    private static final String GT_PIPE="gregtech.api.metatileentity.BaseMetaPipeEntity";
    private static final String GT_CABLE="gregtech.api.metatileentity.implementations.MTECable";
    private static final String GT_HANDLER="gregtech.api.util.GTModHandler";
    private static final String UI_SETTINGS="com.cleanroommc.modularui.screen.UISettings";
    private static final String HIGHLIGHT="Lnet/minecraftforge/client/event/DrawBlockHighlightEvent;";
    private static final String INTERFACE="appeng.container.implementations.ContainerInterfaceTerminal";
    private static final String WIRELESS="com.asdflj.wtct.client.gui.container.ContainerWirelessDualInterfaceTerminal";
    private static final String QUICK="com.xyp.gtneverreset.common.gui.container.QuickEncodingTerminalContainer";
    private static final String CPU="appeng.me.cluster.implementations.CraftingCPUCluster";
    private static final String TT_UPLOAD="com.tenkeitech.patternupload.PatternUploadService";
    private static final String TT_NEI="com.tenkeitech.patternupload.PatternUploadNeiCategories";
    private static final String ECO_GT="cn.dancingsnow.neoecoae.platform.gt.upload.Gt";
    private static final String POOL="com.xyp.gtneverreset.common.me.routing.ProviderScorer";
    private static final String ROUTES="com/erul/industry/JingweiRoutes";
    private static final String GRID="Lappeng/api/networking/IGrid;";
    private static final String ECO_UPLOAD="cn.dancingsnow.neoecoae.crafting.upload.PatternUploadSession";
    private static final String UPLOAD="com/erul/industry/JingweiUpload";
    private static final String MP="Lnet/minecraft/entity/player/EntityPlayerMP;";
    private static final String INVENTORY="net/minecraft/inventory/IInventory";
    private static final String NEE="com.github.vfyjxf.nee.nei.NEEPatternTerminalHandler";
    private static final String PACKET="com.github.vfyjxf.nee.network.packet.PacketNEIPatternRecipe";
    private static final String ENCODER="appeng.helpers.PatternEncodingHelper";
    private static final String DRAFT="com/erul/industry/halo/HaloPatternHint";
    private static final String TAG="Lnet/minecraft/nbt/NBTTagCompound;";
    private static final String TERM="Lappeng/api/parts/IPatternTerminal;";

    @Override public byte[] transform(String name,String target,byte[] bytes) {
        if (bytes==null || target==null || !matches(target) && !mayCheckContainer(target,bytes)) return bytes;
        ClassReader reader=new ClassReader(bytes);
        ClassNode node=new ClassNode();
        reader.accept(node,0);
        boolean changed=target.equals(CPU) && batch(node);
        for (MethodNode method:node.methods) {
            if (upload(target,node.name,method)) changed=true;
            if (target.equals(GT_OVERLAY) && method.name.equals("onDrawBlockHighlight")
                    && method.desc.equals("("+HIGHLIGHT+")V")) {
                InsnList call=new InsnList();
                call.add(new VarInsnNode(ALOAD,1));
                call.add(new MethodInsnNode(INVOKESTATIC,"com/erul/industry/halo/HaloClient","gtHighlight",
                    "("+HIGHLIGHT+")"+HIGHLIGHT,false));
                call.add(new VarInsnNode(ASTORE,1));
                method.instructions.insert(call);
                changed=true;
            }

            boolean gtClick=(target.equals(GT_MACHINE) || target.equals(GT_PIPE))
                && method.name.equals("onRightclick")
                && method.desc.equals("("+PLAYER+"Lnet/minecraftforge/common/util/ForgeDirection;FFF)Z");
            if (target.equals(GT_CABLE))
                gtClick=method.name.equals("consumeDurabilityForConnection")
                    || method.name.equals("onSolderingToolRightClick");
            boolean solder=(target.equals(GT_HANDLER) && method.name.equals("useSolderingIron"))
                || (target.equals(GT_CABLE) && method.name.equals("onSolderingToolRightClick"));
            boolean goggles=target.startsWith("thaumcraft.client.");
            boolean container = method.desc.equals("("+PLAYER+")Z") && (method.name.equals("func_70300_a")
                || method.name.equals("func_75145_c") || method.name.equals("isUseableByPlayer")
                || method.name.equals("canInteractWith"))
                || target.equals(UI_SETTINGS) && method.name.startsWith("lambda$canInteractWithinRange$");

            for (AbstractInsnNode instruction:method.instructions.toArray()) {
                if (instruction instanceof MethodInsnNode) {
                    MethodInsnNode call=(MethodInsnNode)instruction;
                    if (container && call.owner.equals("net/minecraft/entity/player/EntityPlayer")
                            && call.name.equals("func_70092_e") && call.desc.equals("(DDD)D")
                            && call.getOpcode()==INVOKEVIRTUAL) {
                        method.instructions.set(instruction,new MethodInsnNode(INVOKESTATIC,
                            "com/erul/industry/halo/HaloHooks","containerDistance","("+PLAYER+"DDD)D",false));
                        changed=true;
                    } else if (solder && call.owner.equals("gregtech/api/util/GTModHandler")
                            && call.name.equals("consumeSolderingMaterial") && call.desc.equals("("+PLAYER+")Z")) {
                        method.instructions.set(instruction,new MethodInsnNode(INVOKESTATIC,
                            "com/erul/industry/halo/GtTools","solder",call.desc,false));
                        changed=true;
                    } else if (gtClick && call.owner.equals("net/minecraft/entity/player/InventoryPlayer")
                            && call.name.equals("func_70448_g") && call.desc.equals("()"+STACK)) {
                        method.instructions.set(instruction,new MethodInsnNode(INVOKESTATIC,
                            "com/erul/industry/halo/GtTools","current","("+INV+")"+STACK,false));
                        changed=true;
                        gtClick=false;
                    } else if (goggles && call.owner.equals("net/minecraft/entity/player/InventoryPlayer")
                            && call.name.equals("func_70440_f") && call.desc.equals("(I)"+STACK)) {
                        method.instructions.set(instruction,new MethodInsnNode(INVOKESTATIC,
                            "com/erul/industry/halo/HaloHooks","goggles","("+INV+"I)"+STACK,false));
                        changed=true;
                    }
                } else if (instruction.getOpcode()==IRETURN || instruction.getOpcode()==FRETURN) {
                    InsnList filter=filter(target,method);
                    if (filter!=null) {
                        method.instructions.insertBefore(instruction,filter);
                        changed=true;
                    }
                }
            }
        }
        if (!changed) return bytes;
        ClassWriter writer=new ClassWriter(reader,ClassWriter.COMPUTE_MAXS);
        node.accept(writer);
        return writer.toByteArray();
    }

    private static AbstractInsnNode prevOp(AbstractInsnNode i) {
        if (i==null) return null;
        do { i=i.getPrevious(); } while (i!=null && i.getOpcode()<0);
        return i;
    }

    private static int local(AbstractInsnNode i) {
        return i instanceof VarInsnNode && i.getOpcode()==ALOAD ? ((VarInsnNode)i).var : -1;
    }

    // AE rv3-1104. Keep pushPattern and getCondensedAEOutputs in place for the other
    // transformers. Only the successful, real-delivery branch can extend a dispatch.
    // Install power, task count and output edits together, or leave AE untouched.
    private static boolean batch(ClassNode node) {
        String cpu=node.name, task=cpu+"$TaskProgress", fin=cpu+"$finalOutput";
        String stacks="[Lappeng/api/storage/data/IAEStack;", energy="Lappeng/api/networking/energy/IEnergyGrid;";
        String batch="com/erul/industry/JingweiBatch", count="erul$dispatchCount";
        for (FieldNode field:node.fields) if (field.name.equals(count)) return false;
        for (MethodNode m:node.methods) {
            if (!m.name.equals("executeCrafting") || !m.desc.equals("("+energy+"Lappeng/me/cache/CraftingGridCache;)V")) continue;
            AbstractInsnNode charge=null, outputs=null, subtract=null;
            int medium=-1, table=-1, pattern=-1, entry=-1, cost=-1;
            for (AbstractInsnNode i:m.instructions.toArray()) {
                if (invoke(i,cpu,"returnItems","(Lappeng/util/inv/MEInventoryCrafting;)V"))
                    table=local(prevOp(i));
                if (i instanceof FieldInsnNode && ((FieldInsnNode)i).name.equals("MODULATE")
                        && prevOp(i) instanceof VarInsnNode && prevOp(i).getOpcode()==DLOAD) {
                    if (charge!=null) return false;
                    charge=prevOp(i);
                    cost=((VarInsnNode)charge).var;
                }
                if (i instanceof MethodInsnNode) {
                    MethodInsnNode call=(MethodInsnNode)i;
                    if (call.name.equals("getBlockingMode") && local(prevOp(i))>=0) medium=local(prevOp(i));
                    if (call.name.equals("consumeCraftSession") && call.owner.equals(task))
                        entry=local(prevOp(prevOp(prevOp(i))));
                    if (entry>=0 && call.desc.endsWith(")"+stacks) && local(prevOp(i))>=0
                            && nextOp(i)!=null && nextOp(i).getOpcode()==ASTORE) {
                        if (outputs!=null) return false;
                        outputs=i;
                        pattern=local(prevOp(i));
                    }
                }
                if (outputs!=null && i instanceof FieldInsnNode && i.getOpcode()==PUTFIELD
                        && ((FieldInsnNode)i).owner.equals(task) && ((FieldInsnNode)i).name.equals("value")
                        && prevOp(i).getOpcode()==LSUB && prevOp(prevOp(i)).getOpcode()==LCONST_1)
                    subtract=prevOp(prevOp(i));
            }
            if (medium<0 || table<0 || pattern<0 || cost<0 || entry<0 || subtract==null) return false;
            node.fields.add(new FieldNode(ACC_PRIVATE|ACC_TRANSIENT,count,"I",null,null));
            InsnList args=new InsnList();
            args.add(new VarInsnNode(ALOAD,0));
            args.add(new VarInsnNode(ALOAD,0));
            args.add(new VarInsnNode(ALOAD,medium));
            args.add(new VarInsnNode(ALOAD,pattern));
            args.add(new VarInsnNode(ALOAD,table));
            args.add(new VarInsnNode(ALOAD,entry));
            args.add(new VarInsnNode(ALOAD,1));
            args.add(new VarInsnNode(DLOAD,cost));
            args.add(new VarInsnNode(ALOAD,0));
            args.add(new FieldInsnNode(GETFIELD,cpu,"finalOutput","L"+fin+";"));
            args.add(new MethodInsnNode(INVOKEVIRTUAL,fin,"isFakeCrafting","()Z",false));
            args.add(new MethodInsnNode(INVOKESTATIC,batch,"dispatch","(L"+cpu+";Ljava/lang/Object;"
                +"Lappeng/api/networking/crafting/ICraftingPatternDetails;Lnet/minecraft/inventory/InventoryCrafting;"
                +"Ljava/util/Map$Entry;"+energy+"DZ)I",false));
            args.add(new FieldInsnNode(PUTFIELD,cpu,count,"I"));
            m.instructions.insertBefore(charge,args);
            InsnList price=new InsnList();
            price.add(new VarInsnNode(ALOAD,0));
            price.add(new FieldInsnNode(GETFIELD,cpu,count,"I"));
            price.add(new InsnNode(I2D));
            price.add(new InsnNode(DMUL));
            m.instructions.insert(charge,price);
            InsnList expected=new InsnList();
            expected.add(new VarInsnNode(ALOAD,0));
            expected.add(new FieldInsnNode(GETFIELD,cpu,count,"I"));
            expected.add(new MethodInsnNode(INVOKESTATIC,batch,"expected","("+stacks+"I)"+stacks,false));
            m.instructions.insert(outputs,expected);
            m.instructions.insertBefore(subtract,new VarInsnNode(ALOAD,0));
            m.instructions.insertBefore(subtract,new FieldInsnNode(GETFIELD,cpu,count,"I"));
            m.instructions.set(subtract,new InsnNode(I2L));
            return true;
        }
        return false;
    }

    // No add-on class is resolved by this transformer. Only their own transfer routines
    // may use the otherwise read-only AE inventory, and only for the current player.
    private static boolean upload(String target,String owner,MethodNode m) {
        if (target.equals(TT_UPLOAD) && m.name.equals("discoverTargets")
                && m.desc.startsWith("("+GRID+STACK+"Ljava/lang/String;)")) return tenkei(m);
        if (target.equals(TT_NEI) && m.name.equals("lookup")
                && m.desc.equals("(Ljava/util/List;Ljava/util/Map;Ljava/util/Map;)Ljava/util/Map;"))
            return translate(m,"categories","Ljava/util/Map;Ljava/util/List;Ljava/util/Map;Ljava/util/Map;",0,1,2);
        if (target.equals(ECO_GT+"RouteDiscovery") && m.name.equals("find")
                && m.desc.equals("(Ljava/lang/Object;)Ljava/util/List;"))
            return translate(m,"discover","Ljava/util/List;Ljava/lang/Object;Ljava/lang/Object;",0,1);
        if (target.equals(ECO_GT+"PatternRoutes") && m.name.equals("match")
                && m.desc.endsWith("/PatternContext;Z)Lcn/dancingsnow/neoecoae/crafting/upload/MatchResult;"))
            return translate(m,"evaluate","Ljava/lang/Object;Ljava/lang/Object;Ljava/lang/Object;",1,2);
        if (target.equals(POOL) && m.name.equals("score") && (m.access&ACC_STATIC)!=0
                && m.desc.startsWith("(Lappeng/api/util/IInterfaceViewable;L"+INVENTORY+";Lgregtech/api/recipe/RecipeMap;Ljava/util/List;"+STACK+STACK))
            return translate(m,"score","Ljava/lang/Object;Ljava/lang/Object;Lgregtech/api/recipe/RecipeMap;"+STACK,0,2,4);
        if (target.equals(NEE) && m.name.equals("packProcessRecipe")) {
            for (AbstractInsnNode i:m.instructions.toArray()) {
                if (!invoke(i,PACKET.replace('.','/'),"<init>","("+TAG+TAG+")V")) continue;
                InsnList tag=new InsnList();
                tag.add(new InsnNode(SWAP));
                tag.add(new InsnNode(DUP));
                tag.add(new VarInsnNode(ALOAD,1));
                tag.add(new MethodInsnNode(INVOKESTATIC,"com/erul/industry/halo/HaloRecipes","describe",
                    "("+TAG+"Ljava/lang/Object;)V",false));
                tag.add(new InsnNode(SWAP));
                m.instructions.insertBefore(i,tag);
                return true;
            }
        } else if (target.equals(PACKET+"$Handler") && (m.name.equals("processRecipe") || m.name.equals("craftingRecipe"))) {
            for (AbstractInsnNode i=m.instructions.getLast();i!=null;i=i.getPrevious()) {
                if (!(i instanceof MethodInsnNode) || !((MethodInsnNode)i).name.equals("updateVirtualSlots")) continue;
                InsnList tag=new InsnList();
                tag.add(new VarInsnNode(ALOAD,1));
                tag.add(new MethodInsnNode(INVOKEVIRTUAL,"appeng/container/implementations/ContainerPatternTerm",
                    "getPatternTerminal","()"+TERM,false));
                tag.add(new VarInsnNode(ALOAD,2));
                tag.add(new FieldInsnNode(GETFIELD,PACKET.replace('.','/'),"input",TAG));
                tag.add(new MethodInsnNode(INVOKESTATIC,DRAFT,"transferred","("+TERM+TAG+")V",false));
                m.instructions.insert(i,tag);
                return true;
            }
        } else if (target.equals(ENCODER) && m.name.equals("encode") && m.desc.startsWith("("+TERM)) {
            for (AbstractInsnNode i:m.instructions.toArray()) {
                if (!invoke(i,"net/minecraft/item/ItemStack","func_77982_d","("+TAG+")V")) continue;
                m.instructions.insertBefore(i,new VarInsnNode(ALOAD,0));
                m.instructions.insertBefore(i,new MethodInsnNode(INVOKESTATIC,DRAFT,"encoding","("+TAG+TERM+")"+TAG,false));
                return true;
            }
        }
        if (target.equals(INTERFACE) && m.name.equals("doAction")
                && m.desc.equals("("+MP+"Lappeng/helpers/InventoryAction;IJ)V")) {
            for (AbstractInsnNode i:m.instructions.toArray()) {
                if (!invoke(i,INVENTORY,"func_70302_i_","()I")) continue;
                // The tracker has already checked both the entry id and the slot bounds.
                InsnList args=new InsnList();
                args.add(new VarInsnNode(ALOAD,0));
                args.add(new VarInsnNode(ALOAD,1));
                args.add(new VarInsnNode(ALOAD,2));
                args.add(new VarInsnNode(ILOAD,3));
                args.add(new VarInsnNode(ALOAD,0));
                args.add(new FieldInsnNode(GETFIELD,owner,"anchor","Lappeng/api/parts/IInterfaceTerminal;"));
                m.instructions.insertBefore(i,args);
                m.instructions.set(i,new MethodInsnNode(INVOKESTATIC,UPLOAD+"Actions","terminalSize",
                    "(L"+INVENTORY+";L"+owner+";"+MP+"Lappeng/helpers/InventoryAction;I"
                        +"Lappeng/api/networking/security/IActionHost;)I",false));
                return true;
            }
        } else if (target.equals(WIRELESS) && m.name.equals("PlacePattern")
                && m.desc.equals("(ILnet/minecraft/nbt/NBTTagCompound;)V")) {
            // Fuse WTCT's target write and unconditional output clear, keeping the real source Slot.
            for (AbstractInsnNode i:m.instructions.toArray()) {
                if (!invoke(i,INVENTORY,"func_70299_a","(I"+STACK+")V")) continue;
                AbstractInsnNode a=nextOp(i), b=nextOp(a), c=nextOp(b), nil=nextOp(c), set=nextOp(nil);
                if (!(a instanceof VarInsnNode) || a.getOpcode()!=ALOAD || ((VarInsnNode)a).var!=0
                    || !(b instanceof MethodInsnNode) || !((MethodInsnNode)b).name.equals("getContainer")
                    || !(c instanceof MethodInsnNode) || !((MethodInsnNode)c).name.equals("getPatternOutputSlot")
                    || nil==null || nil.getOpcode()!=ACONST_NULL
                    || !invoke(set,"net/minecraft/inventory/Slot","func_75215_d","("+STACK+")V")) return false;
                m.instructions.remove(i);
                m.instructions.set(nil,new VarInsnNode(ALOAD,0));
                m.instructions.set(set,new MethodInsnNode(INVOKESTATIC,UPLOAD+"Actions","wireless",
                    "(L"+INVENTORY+";I"+STACK+"Lnet/minecraft/inventory/Slot;Lappeng/container/AEBaseContainer;)V",false));
                return true;
            }
        } else if (target.equals(TT_UPLOAD) && (m.access&ACC_STATIC)!=0 && m.desc.startsWith("("+MP)
                && (m.name.equals("handleTargetSelection") || m.name.equals("handleUndoLastUpload"))) {
            return scope(m,owner,0);
        } else if (target.equals(ECO_UPLOAD) && (m.name.equals("upload") || m.name.equals("undo"))
                && m.desc.endsWith("/PatternTransfer$Result;")) {
            return scope(m,owner,-1);
        } else if (target.equals(QUICK)) {
            if (m.name.equals("uploadRecipePoolRow") && m.desc.equals("(Lappeng/api/util/IInterfaceViewable;"
                    +STACK+"Lappeng/api/networking/IGrid;"+MP+")Z")) return scope(m,owner,4);
            if (m.name.equals("extractRecipePoolConflict") && m.desc.startsWith("("+MP+"Lappeng/api/networking/IGrid;"))
                return scope(m,owner,1);
        }
        return false;
    }

    private static boolean translate(MethodNode m,String name,String args,int... locals) {
        boolean changed=false;
        for (AbstractInsnNode i:m.instructions.toArray()) if (i.getOpcode()==ARETURN) {
            InsnList list=new InsnList();
            for (int local:locals) list.add(new VarInsnNode(ALOAD,local));
            list.add(new MethodInsnNode(INVOKESTATIC,ROUTES,name,"("+args+")Ljava/lang/Object;",false));
            list.add(new TypeInsnNode(CHECKCAST,org.objectweb.asm.Type.getReturnType(m.desc).getInternalName()));
            m.instructions.insertBefore(i,list);
            changed=true;
        }
        return changed;
    }

    private static boolean tenkei(MethodNode m) {
        AbstractInsnNode display=null, icon=null, test=null;
        MethodInsnNode ids=null;
        for (AbstractInsnNode i:m.instructions.toArray()) {
            if (invoke(i,"appeng/api/util/IInterfaceViewable","shouldDisplay","()Z")) display=i;
            if (invoke(i,"appeng/api/util/IInterfaceViewable","getDisplayRep","()"+STACK)) icon=i;
            if (i.getOpcode()==INSTANCEOF && ((TypeInsnNode)i).desc.endsWith("/MTESuperCraftingInputME")) test=i;
            if (i instanceof MethodInsnNode && ((MethodInsnNode)i).desc.endsWith("$TargetGroup;)Ljava/util/Set;"))
                ids=(MethodInsnNode)i;
        }
        if (display==null || icon==null || test==null || ids==null || local(prevOp(ids))<0) return false;
        int hatch=local(prevOp(display));
        if (hatch<0 || hatch!=local(prevOp(test)) || hatch!=local(prevOp(icon))) return false;
        InsnList check=new InsnList();
        check.add(new VarInsnNode(ALOAD,hatch));
        check.add(new VarInsnNode(ALOAD,1));
        check.add(new MethodInsnNode(INVOKESTATIC,ROUTES,"visible","(ZLjava/lang/Object;"+STACK+")Z",false));
        m.instructions.insert(display,check);
        InsnList stamp=new InsnList();
        stamp.add(new VarInsnNode(ALOAD,hatch));
        stamp.add(new VarInsnNode(ALOAD,1));
        stamp.add(new MethodInsnNode(INVOKESTATIC,ROUTES,"display","("+STACK+"Ljava/lang/Object;"+STACK+")"+STACK,false));
        m.instructions.insert(icon,stamp);
        InsnList machines=new InsnList();
        machines.add(new VarInsnNode(ALOAD,hatch));
        machines.add(new VarInsnNode(ALOAD,local(prevOp(ids))));
        machines.add(new MethodInsnNode(INVOKESTATIC,ids.owner,ids.name,ids.desc,false));
        machines.add(new MethodInsnNode(INVOKESTATIC,ROUTES,"controllers","(Ljava/lang/Object;Ljava/util/Set;)V",false));
        m.instructions.insertBefore(test,machines);
        return true;
    }

    private static boolean invoke(AbstractInsnNode i,String owner,String name,String desc) {
        if (!(i instanceof MethodInsnNode)) return false;
        MethodInsnNode call=(MethodInsnNode)i;
        return owner.equals(call.owner) && name.equals(call.name) && desc.equals(call.desc);
    }
    private static AbstractInsnNode nextOp(AbstractInsnNode i) {
        if (i==null) return null;
        do { i=i.getNext(); } while (i!=null && i.getOpcode()<0);
        return i;
    }
    private static MethodInsnNode leaveUpload() {
        return new MethodInsnNode(INVOKESTATIC,UPLOAD+"Slots","leave","()V",false);
    }
    private static boolean scope(MethodNode m,String owner,int player) {
        InsnList begin=new InsnList();
        begin.add(new VarInsnNode(ALOAD,Math.max(player,0)));
        if (player<0) begin.add(new FieldInsnNode(GETFIELD,owner,"player",MP));
        if (m.name.equals("uploadRecipePoolRow")) {
            begin.add(new VarInsnNode(ALOAD,1));
            begin.add(new VarInsnNode(ALOAD,2));
            begin.add(new VarInsnNode(ALOAD,0));
            begin.add(new FieldInsnNode(GETFIELD,owner,"encodedPatternSlot","Lappeng/container/slot/SlotRestrictedInput;"));
            begin.add(new MethodInsnNode(INVOKESTATIC,UPLOAD+"Slots","enterPool",
                "("+PLAYER+"Lappeng/api/util/IInterfaceViewable;"+STACK+"Lnet/minecraft/inventory/Slot;)V",false));
        } else begin.add(new MethodInsnNode(INVOKESTATIC,UPLOAD+"Slots","enter","("+PLAYER+")V",false));
        if (m.name.equals("uploadRecipePoolRow") || m.name.equals("extractRecipePoolConflict")) {
            begin.add(new VarInsnNode(ALOAD,player==4 ? 3 : 2));
            begin.add(new MethodInsnNode(INVOKESTATIC,UPLOAD+"Slots","grid","("+GRID+")V",false));
        }
        for (AbstractInsnNode i:m.instructions.toArray()) if (i instanceof MethodInsnNode
                && ((MethodInsnNode)i).desc.endsWith(")"+GRID)) {
            InsnList record=new InsnList();
            record.add(new InsnNode(DUP));
            record.add(new MethodInsnNode(INVOKESTATIC,UPLOAD+"Slots","grid","("+GRID+")V",false));
            m.instructions.insert(i,record);
        }
        LabelNode start=new LabelNode(), end=new LabelNode();
        begin.add(start);
        m.instructions.insert(begin);
        for (AbstractInsnNode i:m.instructions.toArray())
            if (i.getOpcode()>=IRETURN && i.getOpcode()<=RETURN) m.instructions.insertBefore(i,leaveUpload());
        // Equivalent to finally, including exceptions from other mods. Do not recompute
        // frames using the launch classloader before optional classes are transformed.
        m.instructions.add(end);
        m.instructions.add(new FrameNode(F_FULL,0,null,1,new Object[]{"java/lang/Throwable"}));
        m.instructions.add(leaveUpload());
        m.instructions.add(new InsnNode(ATHROW));
        m.tryCatchBlocks.add(new TryCatchBlockNode(start,end,end,null));
        return true;
    }

    // Avoid parsing every tile and inventory in the pack. The distance method name is
    // an ASCII constant in the class file, even for containers supplied by other mods.
    private static boolean mayCheckContainer(String type, byte[] bytes) {
        if (type.startsWith("net.minecraft.")) return false;
        if (!type.contains("Container") && !type.contains("Tile") && !type.contains("Inventory")
                && !type.contains("Machine") && !type.contains("Gui")) return false;
        String name = "func_70092_e";
        for (int i=0; i<=bytes.length-name.length(); i++) {
            if (bytes[i]!='f') continue;
            int j=1;
            while (j<name.length() && bytes[i+j]==name.charAt(j)) j++;
            if (j==name.length()) return true;
        }
        return false;
    }

    private static boolean wandProtection(String type) {
        return type.equals("com.tenkeitech.universalwand.UniversalWandProtectionHandler")
            || type.equals("com.xyp.gtneverreset.common.wand.UniversalWandProtectionHandler");
    }

    private static boolean matches(String type) {
        return type.equals(CPU) || type.equals(NEE) || type.equals(PACKET+"$Handler") || type.equals(ENCODER)
            || type.equals(INTERFACE) || type.equals(WIRELESS) || type.equals(TT_UPLOAD)
            || type.equals(ECO_UPLOAD) || type.equals(QUICK) || type.equals(TT_NEI) || type.equals(POOL)
            || type.equals(ECO_GT+"RouteDiscovery") || type.equals(ECO_GT+"PatternRoutes")
            || wandProtection(type) || type.equals(GT_OVERLAY) || type.equals(GT_MACHINE) || type.equals(GT_PIPE)
            || type.equals(UI_SETTINGS)
            || type.equals(GT_CABLE) || type.equals(GT_HANDLER)
            || type.equals("gregtech.api.hazards.HazardProtection")
            || type.equals("micdoodle8.mods.galacticraft.core.util.OxygenUtil")
            || type.equals("forestry.apiculture.ArmorApiaristHelper")
            || type.equals("net.dries007.holoInventory.items.HoloGlasses")
            || type.equals("thaumcraft.common.items.wands.WandManager")
            || type.equals("thaumcraft.client.lib.RenderEventHandler")
            || type.equals("thaumcraft.client.renderers.tile.TileNodeRenderer");
    }

    private static InsnList filter(String type,MethodNode method) {
        InsnList code=new InsnList();
        code.add(new VarInsnNode(ALOAD,(method.access & ACC_STATIC)==0 ? 1 : 0));
        // Both wand implementations consult this gate for health, death, and their per-tick revive.
        if (wandProtection(type) && method.name.equals("isProtected") && method.desc.equals("("+ENTITY+")Z")) {
            code.add(new MethodInsnNode(INVOKESTATIC,"com/erul/industry/ErosionDeath","protection",
                "(Z"+ENTITY+")Z",false));
        } else if (type.equals("gregtech.api.hazards.HazardProtection")
                && method.name.equals("isWearingFullHazmatAgainst")
                && method.desc.equals("("+LIVING+"Lgregtech/api/hazards/Hazard;)Z")) {
            code.add(new VarInsnNode(ALOAD,1));
            code.add(new MethodInsnNode(INVOKESTATIC,"com/erul/industry/halo/HaloHooks","hazard",
                "(Z"+LIVING+"Ljava/lang/Object;)Z",false));
        } else if (type.equals("forestry.apiculture.ArmorApiaristHelper") && method.name.equals("wearsItems")
                && method.desc.equals("("+LIVING+"Ljava/lang/String;Z)I")) {
            code.add(new MethodInsnNode(INVOKESTATIC,"com/erul/industry/halo/HaloHooks","bees",
                "(I"+LIVING+")I",false));
        } else if (type.equals("thaumcraft.common.items.wands.WandManager")
                && method.name.equals("getTotalVisDiscount")
                && method.desc.equals("("+PLAYER+"Lthaumcraft/api/aspects/Aspect;)F")) {
            code.add(new MethodInsnNode(INVOKESTATIC,"com/erul/industry/halo/HaloHooks","vis",
                "(F"+PLAYER+")F",false));
        } else {
            String key;
            if (type.endsWith(".HoloGlasses") && method.name.equals("shouldRender")
                    && method.desc.equals("("+PLAYER+")Z")) key="INVENTORY";
            else if (type.endsWith(".OxygenUtil") && method.name.equals("hasValidOxygenSetup")
                    && method.desc.equals("(Lnet/minecraft/entity/player/EntityPlayerMP;)Z")) key="SPACE";
            else return null;
            code.add(new LdcInsnNode(key));
            code.add(new MethodInsnNode(INVOKESTATIC,"com/erul/industry/halo/HaloHooks","passive",
                "(Z"+LIVING+"Ljava/lang/String;)Z",false));
        }
        return code;
    }
}
