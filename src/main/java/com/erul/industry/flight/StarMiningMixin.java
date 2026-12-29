package com.erul.industry.flight;

import com.erul.industry.StarDelivery;
import com.erul.industry.StarMining;
import com.llamalad7.mixinextras.sugar.Local;
import gregtech.api.objects.XSTR;
import gregtech.api.recipe.check.CheckRecipeResult;
import gregtech.api.recipe.check.CheckRecipeResultRegistry;
import gregtech.api.util.GTRecipe;
import gregtech.api.util.ItemEjectionHelper;
import gregtech.api.util.ParallelHelper;
import gtnhintergalactic.recipe.SpaceMiningRecipes.WeightedAsteroidList;
import gtnhintergalactic.tile.multi.elevatormodules.TileEntityModuleBase;
import gtnhintergalactic.tile.multi.elevatormodules.TileEntityModuleMiner;
import java.util.Arrays;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = TileEntityModuleMiner.class, remap = false)
abstract class StarMiningMixin extends TileEntityModuleBase {
    @Shadow protected int prevDistance;
    @Shadow protected WeightedAsteroidList prevRecipes;
    @Unique private final StarDelivery erul$delivery = new StarDelivery();
    @Unique private boolean erul$full;

    private StarMiningMixin(String name, int tier, int module, int motor) {
        super(name, tier, module, motor);
    }

    @Inject(method = "checkProcessing_EM", at = @At("HEAD"), cancellable = true, require = 1)
    private void erul$beforeMining(CallbackInfoReturnable<CheckRecipeResult> result) {
        erul$full = false;
        if (!erul$delivery.flush(this)) {
            result.setReturnValue(CheckRecipeResultRegistry.ITEM_OUTPUT_FULL);
            return;
        }
        // GT keys this cache by distance and drones only. A survey instrument can change independently.
        if (StarMining.targetDistance(prevDistance)) prevRecipes = null;
    }

    @ModifyArg(method = "process", require = 1, index = 0, at = @At(value = "INVOKE",
        target = "Lgregtech/api/util/ParallelHelper;setMaxParallel(I)Lgregtech/api/util/ParallelHelper;"))
    private int erul$reserveCargo(int limit, @Local GTRecipe recipe) {
        if (!StarMining.isTarget(recipe)) return limit;
        ItemEjectionHelper simulation = new ItemEjectionHelper(StarDelivery.storage(getOutputBusses()), true, true);
        int space = simulation.ejectItems(Arrays.asList(recipe.mOutputs), limit);
        erul$full = space == 0;
        return space;
    }

    @Inject(method = "checkProcessing_EM", at = @At("RETURN"), cancellable = true, require = 1)
    private void erul$reportBlocked(CallbackInfoReturnable<CheckRecipeResult> result) {
        if (erul$full && !result.getReturnValue().wasSuccessful()) {
            result.setReturnValue(CheckRecipeResultRegistry.ITEM_OUTPUT_FULL);
        }
    }

    // This call occurs once on the successful path, after drills, rods and plasma have been deducted.
    // In-flight results travel in GT's mOutputItems and cannot be claimed until TT completes the job.
    @Inject(method = "process", require = 1, at = @At(value = "INVOKE",
        target = "Lgtnhintergalactic/tile/multi/elevatormodules/TileEntityModuleMiner;getRecipeTime(II)I"))
    private void erul$sample(CallbackInfoReturnable<CheckRecipeResult> result,
            @Local GTRecipe recipe, @Local ParallelHelper helper) {
        if (tModuleTier == StarMining.MODULE) {
            mOutputItems = StarMining.cargo(recipe, prevDistance, helper.getCurrentParallel(), mOutputItems,
                XSTR.XSTR_INSTANCE);
        }
    }

    @Override protected void addClassicOutputs_EM() {
        ItemStack fragments = null;
        if (mOutputItems != null && mOutputItems.length > 0) {
            int last = mOutputItems.length - 1;
            if (StarMining.fragment(mOutputItems[last])) {
                fragments = mOutputItems[last];
                mOutputItems = Arrays.copyOf(mOutputItems, last);
            }
        }
        // Let the ordinary ore use the last free slot. A blocked bonus stays in the controller.
        super.addClassicOutputs_EM();
        if (fragments != null) erul$delivery.finish(this, fragments);
    }

    @Inject(method = "saveNBTData", at = @At("TAIL"), require = 1)
    private void erul$save(NBTTagCompound tag, CallbackInfo callback) {
        erul$delivery.save(tag);
    }

    @Inject(method = "loadNBTData", at = @At("TAIL"), require = 1)
    private void erul$load(NBTTagCompound tag, CallbackInfo callback) {
        erul$delivery.load(tag);
    }
}
