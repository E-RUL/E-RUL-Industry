package com.erul.industry;

import gregtech.api.covers.CoverContext;
import gregtech.api.covers.CoverRegistry;
import gregtech.api.enums.Textures.BlockIcons;
import gregtech.api.gui.modularui.CoverUIBuildContext;
import gregtech.api.interfaces.tileentity.ICoverable;
import gregtech.api.render.TextureFactory;
import gregtech.common.covers.CoverLiquidMeter;
import gregtech.common.gui.modularui.cover.CoverLiquidMeterGui;
import gregtech.common.gui.modularui.cover.base.CoverBaseGui;
import gregtech.common.gui.mui1.cover.LiquidMeterUIFactory;
import com.gtnewhorizons.modularui.api.screen.ModularWindow;

/** Reuse GT's threshold, inversion controls, packet and NBT handling. No tank capacity limit. */
public final class YaziCover extends CoverLiquidMeter {
    static void register() {
        CoverRegistry.registerCover(Industry.Part.YAZI_COVER.stack(),
            TextureFactory.of(BlockIcons.OVERLAY_ACTIVITYDETECTOR),YaziCover::new);
    }
    public YaziCover(CoverContext context) {
        super(context,TextureFactory.of(BlockIcons.OVERLAY_ACTIVITYDETECTOR));
        setThreshold(5000);
    }
    @Override protected CoverBaseGui<CoverLiquidMeter> getCoverGui() {
        return new CoverLiquidMeterGui(this,Integer.MAX_VALUE);
    }
    @Override public ModularWindow createWindow(CoverUIBuildContext context) {
        return new LiquidMeterUIFactory(context,Integer.MAX_VALUE).createWindow();
    }
    @Override public int getDefaultTickRate() { return 10; }
    @Override public void doCoverThings(byte input, long tick) {
        ICoverable tile=getTile();
        if (tile==null || tile.getWorld().field_72995_K) return;
        long points=FreeYazi.get(tile.getWorld()).amount(tile.getXCoord()>>4,tile.getZCoord()>>4);
        boolean high=points>=Math.max(1,getThreshold());
        tile.setOutputRedstoneSignal(getSide(),(byte)(high!=isInverted()?15:0));
    }
}
