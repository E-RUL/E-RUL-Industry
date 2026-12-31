package com.erul.industry;

import appeng.api.AEApi;
import appeng.api.config.SecurityPermissions;
import appeng.api.implementations.IPowerChannelState;
import appeng.api.networking.GridFlags;
import appeng.api.networking.IGrid;
import appeng.api.networking.IGridNode;
import appeng.api.networking.security.IActionHost;
import appeng.api.networking.security.ISecurityGrid;
import appeng.api.util.AECableType;
import appeng.api.util.DimensionalCoord;
import appeng.me.GridAccessException;
import appeng.me.helpers.AENetworkProxy;
import appeng.me.helpers.IGridProxyable;
import com.mojang.authlib.GameProfile;
import gregtech.api.GregTechAPI;
import gregtech.api.interfaces.ITexture;
import gregtech.api.interfaces.tileentity.IGregTechTileEntity;
import java.util.EnumSet;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraftforge.common.util.ForgeDirection;

/** Only 31922 exposes a node. GT owns invalidation and chunk unloading of the proxy. */
public final class AspectHatch extends MagicHatch implements IGridProxyable, IActionHost, IPowerChannelState {
    private AENetworkProxy proxy;
    private int player = -1;

    AspectHatch() { super(0); }
    private AspectHatch(String name, String[] desc, ITexture[][][] textures) { super(name, desc, textures, 0); }
    @Override public AspectHatch newMetaEntity(IGregTechTileEntity b) {
        return new AspectHatch(mName, mDescriptionArray, mTextures);
    }
    @Override public AENetworkProxy getProxy() {
        if (proxy == null) {
            proxy = new AENetworkProxy(this, "erulAspect", GregTechAPI.METATILEENTITIES[31922].getStackForm(1), true);
            proxy.setFlags(GridFlags.REQUIRE_CHANNEL);
            proxy.setIdlePowerUsage(1);
            proxy.setValidSides(EnumSet.range(ForgeDirection.DOWN, ForgeDirection.EAST));
        }
        return proxy;
    }
    @Override public void onFirstTick(IGregTechTileEntity b) {
        super.onFirstTick(b);
        if (!b.isServerSide()) return;
        getProxy().onReady();
        IGridNode node = getProxy().getNode();
        if (node != null && b.getOwnerUuid() != null) {
            player = AEApi.instance().registries().players().getID(new GameProfile(b.getOwnerUuid(), b.getOwnerName()));
            node.setPlayerID(player);
        }
    }
    @Override public IGridNode getGridNode(ForgeDirection side) { return getProxy().getNode(); }
    @Override public IGridNode getActionableNode() { return getProxy().getNode(); }
    @Override public DimensionalCoord getLocation() { return new DimensionalCoord((TileEntity)getBaseMetaTileEntity()); }
    @Override public AECableType getCableConnectionType(ForgeDirection side) { return AECableType.SMART; }
    @Override public boolean isPowered() { return proxy != null && proxy.isPowered(); }
    @Override public boolean isActive() { return proxy != null && proxy.isActive(); }
    @Override public void gridChanged() {}
    @Override public void securityBreak() { getProxy().setValidSides(EnumSet.noneOf(ForgeDirection.class)); }
    @Override public void saveNBTData(NBTTagCompound tag) {
        super.saveNBTData(tag);
        if (proxy != null) proxy.writeToNBT(tag);
    }
    @Override public void loadNBTData(NBTTagCompound tag) {
        super.loadNBTData(tag);
        getProxy().readFromNBT(tag);
    }

    IGrid authorizedGrid() {
        if (!isActive() || player < 0 || !isValid() || !VoidEndpoint.installed(getBaseMetaTileEntity())) return null;
        try {
            IGridNode node = proxy.getNode();
            ISecurityGrid security = proxy.getSecurity();
            if (node == null || node.getPlayerID() != player || security == null
                || security.isAvailable() && !security.hasPermission(player, SecurityPermissions.EXTRACT)) return null;
            return node.getGrid();
        } catch (GridAccessException | RuntimeException unavailable) { return null; }
    }
}
