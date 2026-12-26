package com.erul.industry.mixin;

import com.tenkeitech.inventory.LongFluidStore;
import com.tenkeitech.inventory.LongItemStore;
import com.tenkeitech.machine.MTESuperCraftingInputME.PatternSlot;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(value = PatternSlot.class, remap = false)
public interface NacPatternSlotAccess {
    @Accessor("itemInventory")
    LongItemStore erulindustry$getOrderItems();

    @Accessor("fluidInventory")
    LongFluidStore erulindustry$getOrderFluids();
}
