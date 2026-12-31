package com.erul.industry.mixin;

import com.erul.industry.JingweiNative;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import gregtech.api.interfaces.tileentity.IRecipeLockable;
import gregtech.api.interfaces.tileentity.IVoidable;
import gregtech.api.logic.ProcessingLogic;
import gregtech.api.objects.GTDualInputPattern;
import gregtech.api.recipe.RecipeMap;
import gregtech.api.recipe.check.CheckRecipeResult;
import gregtech.api.recipe.check.CheckRecipeResultRegistry;
import gregtech.api.util.GTRecipe;
import gregtech.common.tileentities.machines.IDualInputInventoryWithPattern;
import java.util.Collections;
import java.util.Set;
import java.util.WeakHashMap;
import net.minecraft.item.ItemStack;
import net.minecraftforge.fluids.FluidStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Limit GT's native processing logic to one checked recipe. The actual hatch arrays stay empty. */
@Mixin(value = ProcessingLogic.class, remap = false)
public abstract class JingweiProcessing implements JingweiNative.Processor {
    @Shadow protected IVoidable machine;
    @Shadow protected abstract java.util.stream.Stream<GTRecipe> findRecipeMatches(RecipeMap<?> map);
    @Shadow protected IDualInputInventoryWithPattern activeDualInv;
    @Shadow protected WeakHashMap<IDualInputInventoryWithPattern, Set<GTRecipe>> dualInvWithPatternToRecipeCache;
    @Shadow protected abstract RecipeMap<?> getCurrentRecipeMap();
    @Shadow protected boolean isRecipeLocked;
    @Shadow protected IRecipeLockable recipeLockableMachine;
    @Shadow protected ItemStack[] inputItems;
    @Shadow protected FluidStack[] inputFluids;
    @Shadow protected int calculatedParallels;
    @Shadow protected GTRecipe lastRecipe;
    @Unique private boolean erul$jingweiBound;

    @Inject(method = "tryCachePossibleRecipesFromPattern", at = @At("HEAD"), cancellable = true)
    private void erul$selectOrder(IDualInputInventoryWithPattern inventory, CallbackInfoReturnable<Boolean> cir) {
        if (!(inventory instanceof JingweiNative)) return;
        activeDualInv = null;
        if (!((JingweiNative) inventory).prepare(machine, getCurrentRecipeMap())) {
            cir.setReturnValue(false);
            return;
        }
        activeDualInv = inventory;
        cir.setReturnValue(true);
    }

    // The normal GT cache miss path tries the last locked recipe and then searches other recipes.
    // A Jingwei order may only enter the cache-hit branch, including when a custom GT validator fails.
    @Inject(method = "process", at = @At(value = "FIELD", target = "Lgregtech/api/logic/ProcessingLogic;isRecipeLocked:Z"),
        cancellable = true)
    private void erul$blockFallback(CallbackInfoReturnable<CheckRecipeResult> cir) {
        if (erul$jingweiBound) cir.setReturnValue(CheckRecipeResultRegistry.NO_RECIPE);
    }

    @WrapMethod(method = "process")
    private CheckRecipeResult erul$processOrder(Operation<CheckRecipeResult> original) {
        return erul$processBound(original);
    }

    @Override public boolean erul$bound() { return erul$jingweiBound; }

    @Override public GTDualInputPattern erul$inputs(GTRecipe recipe) {
        if (!erul$jingweiBound || !(activeDualInv instanceof JingweiNative)) return null;
        JingweiNative order = (JingweiNative)activeDualInv;
        return order.selected() && order.recipe() == recipe ? new GTDualInputPattern(inputItems, inputFluids) : null;
    }

    @Override public CheckRecipeResult erul$processBound(Operation<CheckRecipeResult> original) {
        if (!(activeDualInv instanceof JingweiNative)) return original.call();
        if (erul$jingweiBound) return CheckRecipeResultRegistry.NO_RECIPE;
        JingweiNative order = (JingweiNative) activeDualInv;
        ItemStack[] previousItems = inputItems;
        FluidStack[] previousFluids = inputFluids;
        erul$jingweiBound = true;
        try {
            if (isRecipeLocked && recipeLockableMachine != null && recipeLockableMachine.getSingleRecipeCheck() != null
                    && (recipeLockableMachine.getSingleRecipeCheck().getRecipe() != order.recipe()
                        || recipeLockableMachine.getSingleRecipeCheck().getRecipeMap() != order.map())) {
                return CheckRecipeResultRegistry.NO_RECIPE;
            }
            RecipeMap<?> current = getCurrentRecipeMap();
            activeDualInv = order; // a map transition may have evicted the previous cache
            GTDualInputPattern view = order.workingSet(current);
            if (view == null) return CheckRecipeResultRegistry.NO_RECIPE;
            inputItems = view.inputItems;
            inputFluids = view.inputFluid;
            if (order.selected() || this instanceof JingweiNative.Independent || this instanceof JingweiNative.CrossProcessor) {
                lastRecipe = null;
                // Run the controller's own lookup (including circuit, mode and special slot)
                // before constraining the cache. A copied or substituted recipe is not our bill.
                try (java.util.stream.Stream<GTRecipe> matches = findRecipeMatches(current)) {
                    if (matches.noneMatch(recipe -> recipe == order.recipe())) return CheckRecipeResultRegistry.NO_RECIPE;
                }
            }
            dualInvWithPatternToRecipeCache.put(order, Collections.singleton(order.recipe()));
            CheckRecipeResult result = original.call();
            if (!result.wasSuccessful()) return result;
            return activeDualInv == order && order.submit(this, calculatedParallels)
                ? result : CheckRecipeResultRegistry.NO_RECIPE;
        } finally {
            inputItems = previousItems;
            inputFluids = previousFluids;
            activeDualInv = null;
            lastRecipe = null;
            dualInvWithPatternToRecipeCache.remove(order);
            erul$jingweiBound = false;
        }
    }
}
