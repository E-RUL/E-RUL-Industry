package com.erul.industry.mixin;

import com.erul.industry.JingweiNative;
import gregtech.api.logic.ProcessingLogic;
import gregtech.api.metatileentity.implementations.MTEMultiBlockBase;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

@Mixin(value = MTEMultiBlockBase.class, remap = false)
public abstract class JingweiHost implements JingweiNative.Host {
    @Shadow @Final protected ProcessingLogic processingLogic;
    @Override public ProcessingLogic erul$logic() { return processingLogic; }
}
