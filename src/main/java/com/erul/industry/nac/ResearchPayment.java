package com.erul.industry.nac;

import appeng.api.AEApi;
import appeng.api.config.Actionable;
import appeng.api.networking.security.PlayerSource;
import appeng.api.storage.ICellInventoryHandler;
import appeng.api.storage.IMEInventoryHandler;
import appeng.api.storage.StorageChannel;
import appeng.api.storage.data.IAEItemStack;
import appeng.me.storage.ItemCellInventory;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.InventoryPlayer;
import net.minecraft.item.ItemStack;

/** Server only. Work on a copy so a failed or partial extraction cannot consume anything. */
public final class ResearchPayment {
    private static final String FAILED="AE 盘读写失败";
    private ResearchPayment() {}

    // A network proxy or a creative handler would not be isolated by copying the stack.
    private static ItemCellInventory open(ItemStack copy) {
        IMEInventoryHandler<?> handler=AEApi.instance().registries().cell().getCellInventory(copy,null,StorageChannel.ITEMS);
        if(!(handler instanceof ICellInventoryHandler)) return null;
        Object inv=((ICellInventoryHandler<?>)handler).getCellInv();
        if(inv==null || inv.getClass()!=ItemCellInventory.class) return null;
        ItemCellInventory cell=(ItemCellInventory)inv;
        return cell.getItemStack()==copy?cell:null;
    }
    private static long extract(ItemCellInventory cell,PlayerSource source,ItemStack want,long amount,Actionable mode) {
        IAEItemStack request=AEApi.instance().storage().createItemStack(want);
        request.setStackSize(amount);
        IAEItemStack got=cell.extractItems(request,mode,source);
        return got!=null && DispatchOrder.same(want,got.getItemStack())?got.getStackSize():0;
    }
    public static long[] preview(EntityPlayer player,ItemStack[] needs) {
        return preview(player,needs,false);
    }
    public static long[] preview(EntityPlayer player,ItemStack[] needs,boolean trophy) {
        long[] counts=new long[needs.length];
        if(check(player,needs,counts,false,trophy)!=null) java.util.Arrays.fill(counts,0);
        return counts;
    }
    public static String collect(EntityPlayer player,ItemStack[] needs) {
        return collect(player,needs,false);
    }
    /** A failed cell read must not redirect payment from a preferred trophy to its alternative. */
    public static int trophyStatus(EntityPlayer player,ItemStack item) {
        long[] count=new long[1];
        return check(player,new ItemStack[]{item},count,false,true)==null?(int)count[0]:-1;
    }
    public static String collect(EntityPlayer player,ItemStack[] needs,boolean trophy) {
        return check(player,needs,new long[needs.length],true,trophy);
    }
    private static boolean matches(ItemStack wanted,ItemStack held,boolean trophy) {
        if(held==null || !wanted.func_77969_a(held)) return false;
        if(!trophy) return ItemStack.func_77970_a(wanted,held);
        if(wanted.func_77973_b()==cpw.mods.fml.common.registry.GameRegistry.findItem("Botania","specialFlower")
                && (!dandelion(wanted) || !dandelion(held))) return false;
        // Bound orbs have an owner tag. A selector is never a physical graduation item.
        return held.func_77978_p()==null || !held.func_77978_p().func_74764_b("tenkeitechCatalystMarker")
            && !held.func_77978_p().func_74764_b("erulJingweiCatalystMarker");
    }
    public static boolean dandelion(ItemStack item) {
        return item!=null && item.func_77973_b()!=null && item.func_77960_j()==0
            && item.func_77973_b()==cpw.mods.fml.common.registry.GameRegistry.findItem("Botania","specialFlower")
            && item.func_77978_p()!=null && item.func_77978_p().func_150297_b("type",8)
            && "asgardandelion".equals(item.func_77978_p().func_74779_i("type"));
    }
    private static ItemStack exact(ItemCellInventory cell,ItemStack want,boolean trophy) {
        if(!trophy) return want;
        for(IAEItemStack entry:cell.getAvailableItems(AEApi.instance().storage().createItemList())) {
            if(entry==null || entry.getStackSize()<=0) continue;
            ItemStack actual=entry.getItemStack();
            if(matches(want,actual,true)) return actual;
        }
        return null;
    }
    private static boolean enough(ItemStack[] needs,long[] counts) {
        for(int i=0;i<needs.length;i++) if(counts[i]<needs[i].field_77994_a) return false;
        return true;
    }
    private static String check(EntityPlayer player,ItemStack[] needs,long[] counts,boolean commit,boolean trophy) {
        if(player==null || player.field_70170_p==null || player.field_70170_p.field_72995_K
                || needs.length==0 || trophy && needs.length!=1) return "未连接研发中心";
        // Every supported bill has unique lines. Reject malformed prices before reading inventory.
        for(int i=0;i<needs.length;i++) {
            ItemStack stack=needs[i];
            if(stack==null || stack.func_77973_b()==null || stack.field_77994_a<=0
                    || trophy && stack.field_77994_a!=1) return "研发材料不可用";
            for(int j=0;j<i;j++) if(DispatchOrder.same(stack,needs[j])) return "重复的研发材料";
        }
        InventoryPlayer bag=player.field_71071_by;
        ItemStack[] slots=bag.field_70462_a;
        ItemStack[] originals=new ItemStack[slots.length], snapshots=new ItemStack[slots.length];
        ItemStack[] replacements=new ItemStack[slots.length];
        try {
            // Spend loose stacks first. Never touch armor, cursor, remote buses or nested inventories.
            for(int slot=0;slot<slots.length && !enough(needs,counts);slot++) {
                ItemStack s=slots[slot];
                if(s==null || s.field_77994_a<=0) continue;
                for(int i=0;i<needs.length;i++) {
                    int left=(int)(needs[i].field_77994_a-counts[i]);
                    if(left<=0 || !matches(needs[i],s,trophy)) continue;
                    int take=Math.min(s.field_77994_a,left);
                    counts[i]+=take;
                    originals[slot]=s;
                    if(commit) {
                        snapshots[slot]=s.func_77946_l();
                        if(s.field_77994_a>take) {
                            replacements[slot]=s.func_77946_l();
                            replacements[slot].field_77994_a-=take;
                        }
                    }
                    break;
                }
            }
            PlayerSource source=new PlayerSource(player,null);
            for(int slot=0;slot<slots.length && !enough(needs,counts);slot++) {
                ItemStack original=slots[slot];
                if(originals[slot]!=null || original==null || original.field_77994_a!=1 ||
                    !AEApi.instance().registries().cell().isCellHandled(original)) continue;
                ItemStack copy=original.func_77946_l();
                ItemCellInventory cell=open(copy);
                if(cell==null) continue;
                ItemStack[] touched=new ItemStack[needs.length];
                long[] balance=new long[needs.length];
                boolean changed=false;
                for(int i=0;i<needs.length;i++) {
                    long left=needs[i].field_77994_a-counts[i];
                    if(left<=0) continue;
                    ItemStack want=exact(cell,needs[i],trophy);
                    if(want==null) continue;
                    long have=extract(cell,source,want,Long.MAX_VALUE,Actionable.SIMULATE);
                    if(have<0) return FAILED;
                    long take=Math.min(left,have);
                    if(take<=0) continue;
                    if(commit) {
                        if(extract(cell,source,want,take,Actionable.MODULATE)!=take) return FAILED;
                        touched[i]=want;
                        balance[i]=have-take;
                        changed=true;
                    }
                    counts[i]+=take;
                }
                if(!changed) continue;
                ItemCellInventory saved=open(copy);
                if(saved==null) return FAILED;
                for(int i=0;i<touched.length;i++)
                    if(touched[i]!=null && extract(saved,source,touched[i],Long.MAX_VALUE,Actionable.SIMULATE)!=balance[i])
                        return FAILED;
                originals[slot]=original;
                snapshots[slot]=original.func_77946_l();
                replacements[slot]=copy;
            }
        } catch(RuntimeException e) {
            return FAILED;
        }
        if(!commit) return null;
        for(int i=0;i<needs.length;i++) if(counts[i]<needs[i].field_77994_a)
            return "第 "+(i+1)+" 项还差 "+(needs[i].field_77994_a-counts[i])+" 个";
        // All edits so far were private. Verify every touched stack again before committing any slot.
        for(int i=0;i<slots.length;i++) if(originals[i]!=null) {
            if(originals[i]!=slots[i] || !ItemStack.func_77989_b(snapshots[i],slots[i])) return "背包物品已变更";
            for(int j=0;j<i;j++) if(originals[i]==originals[j]) return "背包物品异常";
        }
        for(int i=0;i<slots.length;i++) if(originals[i]!=null) slots[i]=replacements[i];
        bag.func_70296_d();
        return null;
    }
}
