package com.erul.industry.mixin;

import com.erul.industry.OutputSkin;
import net.minecraft.util.IIcon;
import net.minecraft.world.IBlockAccess;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;

@Pseudo
@Mixin(targets="com.MessTech.common.thaumcraft.MTEssentiaOutputHatchMEBlock",remap=false)
abstract class OutputFace {
    // Override only the inherited world sprite. Inventory and unrelated machines keep the native face.
    public IIcon func_149673_e(IBlockAccess world,int x,int y,int z,int side) {
        IIcon face=OutputSkin.face(world,x,y,z,side);
        return face!=null ? face : ((net.minecraft.block.Block)(Object)this).func_149691_a(side,world.func_72805_g(x,y,z));
    }
}
