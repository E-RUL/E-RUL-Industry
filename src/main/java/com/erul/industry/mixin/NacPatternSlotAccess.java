package com.erul.industry.mixin;

import appeng.api.networking.crafting.ICraftingPatternDetails;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.gen.Invoker;

@Pseudo
@Mixin(targets = "com.tenkeitech.machine.MTESuperCraftingInputME$PatternSlot", remap = false)
public interface NacPatternSlotAccess {
    @Invoker("getPatternDetails")
    ICraftingPatternDetails erulindustry$orderDetails();
}
