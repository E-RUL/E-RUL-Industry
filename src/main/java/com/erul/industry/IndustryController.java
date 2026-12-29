package com.erul.industry;

import cpw.mods.fml.common.network.internal.FMLNetworkHandler;
import gregtech.api.GregTechAPI;
import gregtech.api.interfaces.tileentity.IGregTechTileEntity;
import gregtech.api.metatileentity.implementations.MTEExtendedPowerMultiBlockBase;
import gregtech.api.util.GTUtil;
import gregtech.api.util.GTUtility;
import java.util.List;
import mcp.mobius.waila.api.IWailaConfigHandler;
import mcp.mobius.waila.api.IWailaDataAccessor;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.StatCollector;
import net.minecraft.world.World;

/** Keep the GT server data for integrations, but show one controller status in WAILA. */
public abstract class IndustryController<T extends IndustryController<T>> extends MTEExtendedPowerMultiBlockBase<T>
        implements gregtech.api.interfaces.INEIPreviewModifier {
    boolean preview;
    @Override public void onPreviewConstruct(ItemStack trigger) { preview = true; }
    @Override public void onPreviewStructureComplete(ItemStack trigger) { preview = false; }

    static <M extends IndustryController<M>> gregtech.api.util.HatchElementBuilder<M> previewCasing(
            gregtech.api.util.HatchElementBuilder<M> h) {
        java.util.function.Predicate<? super M> complete = h.getReject();
        h.shouldReject(machine -> machine.preview || complete.test(machine));
        return h;
    }

    protected IndustryController(int id, String name, String title) { super(id, name, title); }
    protected IndustryController(String name) { super(name); }

    long nextConsoleCheck;

    @Override public boolean onRightclick(IGregTechTileEntity base, EntityPlayer player) {
        ItemStack held = player.func_70694_bm();
        if (!IndustryConsole.supports(this, base.getMetaTileID()) || player.func_70093_af()
                || GTUtil.hasMultiblockInputConfiguration(held)
                || held != null && GTUtility.isStackInList(held, GregTechAPI.sToolList)) {
            return super.onRightclick(base, player);
        }
        if (base.isServerSide()) {
            FMLNetworkHandler.openGui(player, Industry.instance, 5, base.getWorld(),
                base.getXCoord(), base.getYCoord(), base.getZCoord());
            if (player.field_71070_bA instanceof IndustryConsole) onGuiOpened(player);
        }
        return true;
    }

    protected abstract String shortStatus();

    @Override public final void getExtraWailaNBT(EntityPlayerMP player, TileEntity tile, NBTTagCompound tag,
            World world, int x, int y, int z) {
        tag.func_74778_a("erulStatus", shortStatus());
    }

    @Override public final void getWailaBody(ItemStack stack, List<String> lines, IWailaDataAccessor accessor,
            IWailaConfigHandler config) {
        String text = accessor.getNBTData().func_74779_i("erulStatus");
        if (!text.isEmpty()) lines.add(text.startsWith("erul.matrix.") ? StatCollector.func_74838_a(text) : text);
    }
}
