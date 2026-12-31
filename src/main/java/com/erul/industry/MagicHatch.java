package com.erul.industry;

import cpw.mods.fml.common.Loader;
import gregtech.api.enums.Textures.BlockIcons;
import gregtech.api.interfaces.ITexture;
import gregtech.api.interfaces.tileentity.IGregTechTileEntity;
import gregtech.api.metatileentity.implementations.MTEHatch;
import gregtech.api.render.TextureFactory;
import java.util.Map;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.ChatComponentText;
import net.minecraft.world.World;
import net.minecraftforge.common.util.ForgeDirection;

/** Opt-in charging is independent of jobs. All debits and refunds use the persisted local reserve. */
public class MagicHatch extends MTEHatch {
    private static final String[] KEY = {"aspect", "soul", "spring"};
    static final String[] NAME = {"源流仓", "血契仓", "灵泉仓"};
    private static final String[][] HELP = {
        {"直连 ME 线，开启采集后按订单提取神秘能源源质，需 1 个频道。",
            "正面可接源质罐，附近可接 Vis 中继器。",
            "阿卡西记录免配方源质。Vis 不足时每点消耗 1 单位对应原始源质。"},
        {"放入绑定的气血宝珠，按配方从灵魂网络提取 LP。", "阿蒙克气血宝珠免 LP。"},
        {"正面接魔力池或巫术祭坛，右击设置采集。",
            "永恒魔力池或阿斯加德蒲公英免魔力，无限之蛋免祭坛能量。"}
    };

    final int type;
    private final MagicReserve reserve = new MagicReserve(this::func_70296_d);
    private final Map<String, Integer> stock = reserve.entries();
    boolean charging, fault;

    MagicHatch(int type) {
        super(31922 + type, "erulindustry.magic_" + KEY[type], NAME[type], 10, type == 2 ? 2 : 1, HELP[type]);
        this.type = type;
    }
    MagicHatch(String name, String[] desc, ITexture[][][] textures, int type) {
        super(name, 10, type == 2 ? 2 : 1, desc, textures);
        this.type = type;
    }
    @Override public MagicHatch newMetaEntity(IGregTechTileEntity base) {
        return new MagicHatch(mName, mDescriptionArray, mTextures, type);
    }

    private int capacity(String key) {
        if (type == 0 && key.startsWith(MagicCost.ESSENCE)) return 65536;
        if (type == 0 && key.startsWith(MagicCost.VIS)) return 1000000;
        if (type == 2 && key.equals(MagicCost.MANA)) return 200000000;
        if (type == 2 && key.equals(MagicCost.ALTAR)) return 1000000;
        return 0;
    }
    int room(String key) { return reserve.room(key, capacity(key)); }
    void deposit(String key, int amount) { reserve.deposit(key, amount, capacity(key)); }

    boolean offer(MagicLedger ledger, java.util.Set<String> fees, int tier) {
        if (type == 1) {
            if (!MagicWorks.loaded(1) || tier == 0 && !fees.contains(MagicCost.LP)) return false;
            ItemStack orb = func_70301_a(0);
            if (MagicSources.Soul.tier(orb) < Math.max(1, tier)) return false;
            if (fees.contains(MagicCost.LP)) new MagicSources.Soul(orb).offer(ledger);
            return true;
        }
        for (String key : fees) {
            if (stock.containsKey(key)) ledger.offer(key, this, reserve.account(key, capacity(key), null));
        }
        return false;
    }

    int stored(String key) { return stock.getOrDefault(key, 0); }
    void network(MagicLedger ticket) {
        if (this instanceof AspectHatch && charging && MagicWorks.loaded(0) && Loader.isModLoaded("thaumicenergistics"))
            MagicNetwork.offer((AspectHatch)this, ticket);
    }
    void offerNetwork(MagicLedger ticket, Object grid, String key, MagicReserve.Supply supply) {
        ticket.offer(key, grid, reserve.account(key, capacity(key), supply));
    }

    private static TileEntity front(IGregTechTileEntity b) {
        ForgeDirection d = b.getFrontFacing();
        int x = b.getXCoord() + d.offsetX, y = b.getYCoord() + d.offsetY, z = b.getZCoord() + d.offsetZ;
        World world = b.getWorld();
        TileEntity tile = world.func_72899_e(x, y, z) ? world.func_147438_o(x, y, z) : null;
        return tile == null || tile.func_145837_r() ? null : tile;
    }

    @Override public void onPostTick(IGregTechTileEntity base, long tick) {
        super.onPostTick(base, tick);
        if (!base.isServerSide() || type == 1 || !charging || !base.isAllowedToWork() || tick % 5 != 0) return;
        try {
            TileEntity tile = front(base);
            if (type == 0 && MagicWorks.loaded(0)) MagicSources.Arcane.fill(this, base, tile);
            if (type == 2 && tile != null) {
                if (MagicWorks.loaded(2)) MagicSources.Pool.fill(this, tile);
                if (MagicWorks.loaded(3)) MagicSources.Coven.fill(this, tile);
            }
            fault = false;
        } catch (RuntimeException | LinkageError unavailable) {
            fault = true;
            charging = false;
            func_70296_d();
        }
    }

    private void writeStock(NBTTagCompound tag) {
        if (stock.isEmpty()) { tag.func_82580_o("magicReserve"); return; }
        NBTTagCompound values = new NBTTagCompound();
        for (Map.Entry<String, Integer> e : stock.entrySet()) values.func_74768_a(e.getKey(), e.getValue());
        tag.func_74782_a("magicReserve", values);
    }
    @Override public void saveNBTData(NBTTagCompound tag) {
        super.saveNBTData(tag);
        writeStock(tag);
        tag.func_74757_a("magicCharge", charging);
    }
    @Override public void setItemNBT(NBTTagCompound tag) {
        super.setItemNBT(tag);
        writeStock(tag);
    }
    @Override public void loadNBTData(NBTTagCompound tag) {
        super.loadNBTData(tag);
        stock.clear();
        NBTTagCompound values = tag.func_74775_l("magicReserve");
        for (Object name : values.func_150296_c()) {
            String key = (String) name;
            int n = Math.min(capacity(key), values.func_74762_e(key));
            if (n > 0) stock.put(key, n);
        }
        charging = type != 1 && tag.func_74767_n("magicCharge");
    }

    private static void tell(EntityPlayer player, String s) { player.func_145747_a(new ChatComponentText(s)); }
    static boolean permitted(IGregTechTileEntity b, EntityPlayer player) {
        return VoidEndpoint.authorized(b.getOwnerUuid(), player.func_110124_au());
    }
    @Override public void onScrewdriverRightClick(ForgeDirection face, EntityPlayer player,
            float x, float y, float z, ItemStack tool) {
        IGregTechTileEntity base = getBaseMetaTileEntity();
        if (!base.isServerSide() || type == 1 || !canUse(player)) return;
        setCharging(!charging);
        tell(player, NAME[type] + (charging ? "  已开启采集" : "  已停止采集"));
    }
    void setCharging(boolean value) {
        if (type == 1) return;
        charging = value;
        fault = false;
        func_70296_d();
    }
    static boolean trophy(int school, ItemStack held) {
        if (held == null || held.field_77994_a <= 0 || JingweiMarkers.carrier(held)) return false;
        if (school == 2 && com.erul.industry.nac.ResearchPayment.dandelion(held)) return true;
        ItemStack expected = MagicWorks.trophy(school);
        return expected != null && expected.func_77969_a(held);
    }

    int waivers(int tier) {
        ItemStack first = func_70301_a(0);
        if (type == 1) return MagicWorks.loaded(1) && trophy(1, first) && MagicSources.Soul.tier(first) >= Math.max(1, tier) ? 2 : 0;
        if (type == 0) return trophy(0, first) ? 1 : 0;
        return (trophy(2, first) ? 4 : 0) | (trophy(3, func_70301_a(1)) ? 8 : 0);
    }

    boolean accepts(int slot, ItemStack item) {
        if (!isValidSlot(slot) || item == null || item.field_77994_a <= 0 || JingweiMarkers.carrier(item)) return false;
        if (type == 1) return MagicWorks.loaded(1) && MagicSources.Soul.tier(item) > 0;
        return trophy(type + slot, item);
    }
    boolean canUse(EntityPlayer player) {
        IGregTechTileEntity b = getBaseMetaTileEntity();
        return b != null && b.getMetaTileEntity() == this && player.field_70170_p == b.getWorld()
            && player.func_70092_e(b.getXCoord()+.5, b.getYCoord()+.5, b.getZCoord()+.5) <= 64
            && (b.isClientSide() || isValid() && VoidEndpoint.installed(b) && b.func_70300_a(player) && permitted(b, player));
    }
    @Override public boolean onRightclick(IGregTechTileEntity base, EntityPlayer player) {
        if (base.isServerSide()) {
            if (canUse(player)) cpw.mods.fml.common.network.internal.FMLNetworkHandler.openGui(player, Industry.instance,
                MagicMenu.GUI, base.getWorld(), base.getXCoord(), base.getYCoord(), base.getZCoord());
            else tell(player, NAME[type] + "  仅限所属团队操作");
        }
        return true;
    }
    @Override public boolean isFacingValid(ForgeDirection d) { return d != ForgeDirection.UNKNOWN; }
    @Override public boolean isAccessAllowed(EntityPlayer p) { return true; }
    @Override public boolean doesFillContainers() { return false; }
    @Override public boolean doesEmptyContainers() { return false; }
    @Override public boolean canTankBeFilled() { return false; }
    @Override public boolean canTankBeEmptied() { return false; }
    @Override public boolean isValidSlot(int i) { return i == 0 || type == 2 && i == 1; }
    @Override public boolean allowPullStack(IGregTechTileEntity b, int i, ForgeDirection d, ItemStack s) { return false; }
    @Override public boolean allowPutStack(IGregTechTileEntity b, int i, ForgeDirection d, ItemStack s) { return false; }
    @Override public ITexture[] getTexturesInactive(ITexture base) {
        return new ITexture[]{base, TextureFactory.of(BlockIcons.OVERLAY_PIPE_IN),
            TextureFactory.of(type == 0 ? BlockIcons.OVERLAY_PIPE_COLOR_PURPLE
                : type == 1 ? BlockIcons.OVERLAY_PIPE_COLOR_RED : BlockIcons.OVERLAY_PIPE_COLOR_CYAN)};
    }
    @Override public ITexture[] getTexturesActive(ITexture base) { return getTexturesInactive(base); }
}
