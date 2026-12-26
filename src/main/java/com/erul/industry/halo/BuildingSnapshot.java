/*
 * SPDX-FileCopyrightText: 2021 ThetaDev
 * SPDX-FileCopyrightText: 2026 TenkeiTech
 * SPDX-License-Identifier: MIT
 */
package com.erul.industry.halo;

import net.minecraft.block.Block;

/** Shared placement or removal plan adapted from ConstructionWand's snapshot API. */
interface BuildingSnapshot {
    enum Result { SKIPPED, CHANGED, STOP }

    BuildingContext.Position getPosition();
    Block getMaterialBlock();
    Result execute(BuildingContext context, BuildingSupplier supplier);
}
