package com.erul.industry.nac;

import com.erul.industry.Jingwei;
import com.erul.industry.JingweiMirror;
import com.erul.industry.JingweiNative;
import com.erul.industry.mixin.NacPatternSlotAccess;
import com.science.gtnl.common.machine.hatch.SuperCraftingInputHatchME;
import com.xyp.gtneverreset.common.machine.hatch.SuperMTEHatchCraftingInputME;
import cpw.mods.fml.common.Loader;
import gregtech.api.interfaces.tileentity.IGregTechTileEntity;
import gregtech.api.metatileentity.implementations.MTEHatch;
import gregtech.common.tileentities.machines.IDualInputHatchWithPattern;
import gregtech.common.tileentities.machines.IDualInputInventoryWithPattern;
import gregtech.common.tileentities.machines.MTEHatchCraftingInputME;
import gregtech.common.tileentities.machines.multi.nanochip.MTENanochipAssemblyComplex;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.*;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import net.minecraftforge.fluids.FluidStack;

/** Short-lived view of the one physical ME pattern hatch under this controller. */
final class DispatchInput {
    final IDualInputHatchWithPattern hatch;
    final String status;
    private static Field watchers;
    private DispatchInput(IDualInputHatchWithPattern hatch,String label) {
        this.hatch=hatch;
        status=hatch==null?"§e"+label:"§a"+label+" 已连接";
    }
    private static DispatchInput reject(String reason) { return new DispatchInput(null,reason); }

    static DispatchInput inspect(MTENanochipAssemblyComplex host,TileEntity below) {
        Object m=below instanceof IGregTechTileEntity?((IGregTechTileEntity)below).getMetaTileEntity():null;
        if(!(m instanceof IDualInputHatchWithPattern) || !(m instanceof MTEHatch))
            return reject("缺少 ME 样板总成");
        IDualInputHatchWithPattern bus=(IDualInputHatchWithPattern)m;
        if(!((MTEHatch)m).isValid() || !host.mDualInputHatches.contains(bus)) return reject("总成未接入本机");
        if(!bus.supportsFluids()) return reject("总成不支持流体");
        String name;
        boolean linked=false;
        if(m instanceof JingweiMirror) return reject("请直连超集成主仓");
        if(m instanceof Jingwei) {
            name="超集成总成"; linked=((Jingwei)m).hasMirrors();
        } else if(m instanceof MTEHatchCraftingInputME) {
            name="GT 原版"; linked=!((MTEHatchCraftingInputME)m).getProxyHatches().isEmpty();
        } else if(Tenkei.hatch(m)) {
            name="TT 超级";
            try { linked=!Tenkei.proxies(m).isEmpty(); }
            catch(ReflectiveOperationException | LinkageError unavailable) { return reject("无法确认总成独占状态"); }
        } else if(Loader.isModLoaded("sciencenotleisure") && Leisure.hatch(m)) {
            name="GTNL 超级";
        } else if(Loader.isModLoaded("gtneverreset") && NeverReset.hatch(m)) {
            name="GTNR"; linked=NeverReset.linked(m);
        } else return reject("不支持此样板总成");
        // GTNL mirrors register as GT watchers, including on vanilla hatches.
        try {
            if(watchers==null) {
                Field f=MTEHatch.class.getDeclaredField("watchers"); f.setAccessible(true); watchers=f;
            }
            for(Object watcher:(List<?>)watchers.get(m)) if(watcher!=host) linked=true;
        } catch(ReflectiveOperationException ex) { return reject("无法确认总成独占状态"); }
        return linked?reject("总成连接了镜像"):new DispatchInput(bus,name);
    }
    Iterator<? extends IDualInputInventoryWithPattern> slots() {
        // TT inventories() returns wrappers and a shared-only inventory. Apply its
        // native scheduling filter to the corresponding private pattern slots.
        if(Tenkei.hatch(hatch)) return Tenkei.slots(hatch);
        return hatch.inventories();
    }
    boolean pending(IDualInputInventoryWithPattern slot) {
        if(slot==null || slot.isEmpty()) return false;
        if (Loader.isModLoaded("sciencenotleisure")) return Leisure.pending(slot);
        return true;
    }
    DispatchOrder identify(IDualInputInventoryWithPattern slot,NacUpgrades upgrades) {
        if(slot instanceof JingweiNative) {
            JingweiNative order=(JingweiNative)slot;
            return DispatchOrder.identify(order.details(),upgrades,p->DispatchOrder.matchLong(p,
                order.itemTypes(),order.fluidTypes(),order::amount,order::amount,n->order.dispatch(n,p.items(),p.liquids)));
        }
        if(slot instanceof MTEHatchCraftingInputME.PatternSlot)
            return DispatchOrder.identify(((MTEHatchCraftingInputME.PatternSlot<?>)slot).getPatternDetails(),upgrades,
                p->DispatchOrder.match(p,slot.getItemInputs(),slot.getFluidInputs()));
        if (Loader.isModLoaded("gtneverreset") && NeverReset.slot(slot)) return NeverReset.identify(slot, upgrades);
        if (Loader.isModLoaded("sciencenotleisure") && Leisure.slot(slot)) return Leisure.identify(slot, upgrades);
        if(Tenkei.hatch(hatch) && slot instanceof NacPatternSlotAccess)
            return Tenkei.identify((NacPatternSlotAccess)slot,upgrades);
        return null;
    }

    private static final class NeverReset {
        static boolean hatch(Object m) { return m instanceof SuperMTEHatchCraftingInputME; }
        static boolean linked(Object m) { return !((SuperMTEHatchCraftingInputME)m).getProxyHatches().isEmpty(); }
        static boolean slot(Object s) { return s instanceof SuperMTEHatchCraftingInputME.PatternSlot; }
        static DispatchOrder identify(IDualInputInventoryWithPattern s, NacUpgrades upgrades) {
            return DispatchOrder.identify(((SuperMTEHatchCraftingInputME.PatternSlot<?>)s).getPatternDetails(), upgrades,
                p -> DispatchOrder.match(p,s.getItemInputs(),s.getFluidInputs()));
        }
    }

    private static final class Leisure {
        static boolean hatch(Object m) { return m instanceof SuperCraftingInputHatchME; }
        static boolean slot(Object s) { return s instanceof SuperCraftingInputHatchME.PatternSlot; }
        static boolean pending(Object s) {
            if (!slot(s)) return true;
            SuperCraftingInputHatchME.PatternSlot<?> item = (SuperCraftingInputHatchME.PatternSlot<?>)s;
            return !item.itemInventory.isEmpty() || !item.fluidInventory.isEmpty();
        }
        static DispatchOrder identify(Object s, NacUpgrades upgrades) {
            SuperCraftingInputHatchME.PatternSlot<?> item = (SuperCraftingInputHatchME.PatternSlot<?>)s;
            return DispatchOrder.identify(item.getPatternDetails(), upgrades, p -> DispatchOrder.match(p,
                item.itemInventory.toArray(new ItemStack[0]),item.fluidInventory.toArray(new FluidStack[0])));
        }
    }

    // Do not resolve optional class names on ordinary GT/GTNR/GTNL paths. Cache the real
    // mode filter and stock operations, including long counts, only after seeing a TT hatch.
    private static final class Tenkei {
        static final String HATCH="com.tenkeitech.machine.MTESuperCraftingInputME";
        final Method proxies, mode, entries, allows;
        final Store item, fluid;
        private static volatile Tenkei cached;
        static Class<?> type(Object h) {
            for(Class<?> c=h.getClass(); c!=null; c=c.getSuperclass()) if(HATCH.equals(c.getName())) return c;
            return null;
        }
        static boolean hatch(Object h) { return h!=null && type(h)!=null; }
        Tenkei(Class<?> h) throws ReflectiveOperationException {
            Class<?> slot=Class.forName(HATCH+"$PatternSlot",false,h.getClassLoader());
            proxies=h.getMethod("getProxyHatches");
            mode=h.getMethod("getPatternMode");
            entries=h.getMethod("getPatternModeSlots");
            allows=mode.getReturnType().getMethod("allows",slot);
            item=new Store(slot,"itemInventory",ItemStack.class);
            fluid=new Store(slot,"fluidInventory",FluidStack.class);
        }
        static List<?> proxies(Object h) throws ReflectiveOperationException {
            if(cached==null) cached=new Tenkei(type(h));
            return (List<?>)cached.proxies.invoke(h);
        }
        static Iterator<? extends IDualInputInventoryWithPattern> slots(Object hatch) {
            Tenkei tt=cached;
            try {
                Object mode=tt.mode.invoke(hatch);
                List<?> entries=(List<?>)tt.entries.invoke(hatch);
                return entries.stream().filter(s->s instanceof NacPatternSlotAccess)
                    .map(IDualInputInventoryWithPattern.class::cast).filter(s->{
                        if(s.isEmpty()) return false;
                        try { return Boolean.TRUE.equals(tt.allows.invoke(mode,s)); }
                        catch(ReflectiveOperationException invalid) { return false; }
                    }).iterator();
            } catch(ReflectiveOperationException invalid) { return Collections.emptyIterator(); }
        }
        static DispatchOrder identify(NacPatternSlotAccess s,NacUpgrades upgrades) {
            Tenkei tt=cached;
            if(tt==null) return null;
            try {
                Object items=tt.item.field.get(s), fluids=tt.fluid.field.get(s);
                int it=tt.item.size(items), ft=tt.fluid.size(fluids);
                return DispatchOrder.identify(s.erulindustry$orderDetails(),upgrades,p->DispatchOrder.matchLong(p,it,ft,
                    i->tt.item.amount(items,i),f->tt.fluid.amount(fluids,f),n->{
                        for(ItemStack i:p.items()) tt.item.debit(items,i,(long)n*i.field_77994_a);
                        for(FluidStack f:p.liquids) tt.fluid.debit(fluids,f,(long)n*f.amount);
                    }));
            } catch(ReflectiveOperationException invalid) { return null; }
        }
        private static final class Store {
            final Field field;
            final Method snapshot, amount, consume;
            Store(Class<?> slot,String name,Class<?> kind) throws ReflectiveOperationException {
                field=slot.getDeclaredField(name);
                field.setAccessible(true);
                snapshot=field.getType().getMethod("longSnapshot");
                amount=field.getType().getMethod("getAmount",kind);
                consume=field.getType().getMethod("consume",kind,long.class);
            }
            int size(Object store) throws ReflectiveOperationException { return ((List<?>)snapshot.invoke(store)).size(); }
            long amount(Object store,Object key) {
                try { return (Long)amount.invoke(store,key); }
                catch(ReflectiveOperationException invalid) { return 0; }
            }
            void debit(Object store,Object key,long n) {
                try {
                    if(!Boolean.TRUE.equals(consume.invoke(store,key,n))) throw new IllegalStateException("TT stock changed");
                } catch(ReflectiveOperationException error) { throw new IllegalStateException("TT stock unavailable",error); }
            }
        }
    }
    void finish(IDualInputInventoryWithPattern slot) {
        // Each implementation removes exhausted stacks when checking emptiness.
        slot.isEmpty();
        OpticalLine.dirty((MTEHatch)hatch);
    }
}
