package com.erul.industry.mixin;

import com.Nxer.TwistSpaceTechnology.system.Disassembler.TST_DisassemblerRecipeHandler;
import com.Nxer.TwistSpaceTechnology.system.Disassembler.TST_SimpleDisassemblyRecipe;
import com.erul.industry.IndustryMetals;
import java.util.Iterator;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** TST builds its reverse lookup once on the first disassembler tick, outside GT recipe maps. */
@Pseudo
@Mixin(targets = "com.Nxer.TwistSpaceTechnology.system.Disassembler.TST_DisassemblerRecipeHandler$initializer", remap = false)
abstract class MixinStellarTstDisassembly {
    @Inject(method = "initDisassemblerRecipes", at = @At("RETURN"))
    private void erul$excludeStellar(CallbackInfo ci) {
        Iterator<TST_SimpleDisassemblyRecipe> recipes = TST_DisassemblerRecipeHandler.DisassemblerRecipeMap.values().iterator();
        while (recipes.hasNext()) {
            TST_SimpleDisassemblyRecipe recipe = recipes.next();
            if (IndustryMetals.containsStellar(recipe.getOutputItems())
                    || IndustryMetals.isStellar(recipe.getItemToDisassemble().getItemStackWithoutNBT())) {
                recipes.remove();
            }
        }
    }
}
