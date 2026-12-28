package com.erul.industry.flight;

import micdoodle8.mods.galacticraft.api.prefab.entity.EntityTieredRocket;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(value = EntityTieredRocket.class, priority = 1800, remap = false)
abstract class RocketExhaust {}
