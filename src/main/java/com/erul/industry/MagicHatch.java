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
public final class MagicHatch extends MTEHatch {
    private static final String[] KEY = {"aspect", "soul", "spring"};
    private static final String[] NAME = {"源流仓", "血契仓", "灵泉仓"};
    private static final String[][] HELP = {
        {"灵枢 · 正面紧贴源质罐，附近接 Vis 中继器", "各缓存 65,536 源质或 1,000,000 厘 Vis",
            "也可正面紧贴已联网的神秘能源源质供应器或普通注魔供应器",
            "开启采集后按订单补足源质，退料存本仓 · 不接进阶注魔供应器",
            "阿卡西记录常驻免源质，Vis 另计 · 螺丝刀启停采集"},
        {"灵枢 · 手持已绑定的气血宝珠右击放入", "空手右击取回 · 其它物品右击查看",
            "阿蒙克气血宝珠常驻免 LP · 其它血球按灵魂网络扣款"},
        {"灵枢 · 正面紧贴魔力池或成型巫术祭坛", "可存 200,000,000 Mana 和 1,000,000 祭坛能量",
            "永恒魔力池或阿斯加德蒲公英常驻免 Mana · 无限之蛋免祭坛能量", "手持右击放入 · 空手右击取回",
            "螺丝刀启停独立采集 · 右击查看存量"}
    };
    private final int type;
    private final MagicReserve reserve = new MagicReserve(this::func_70296_d);
    private final Map<String, Integer> stock = reserve.entries();
    private boolean charging;
    private int page;
    private boolean fault;

    MagicHatch(int type) {
        super(31922 + type, "erulindustry.magic_" + KEY[type], NAME[type], 10, type == 2 ? 2 : 1, HELP[type]);
        this.type = type;
    }
    private MagicHatch(String name, String[] desc, ITexture[][][] textures, int type) {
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

    boolean offer(MagicLedger ledger, Map<String, Integer> fees, int tier) {
        if (type == 1) {
            if (!MagicWorks.loaded(1) || tier == 0 && !fees.containsKey(MagicCost.LP)) return false;
            ItemStack orb = func_70301_a(0);
            if (MagicSources.Soul.tier(orb) < Math.max(1, tier)) return false;
            if (fees.containsKey(MagicCost.LP)) new MagicSources.Soul(orb).offer(ledger);
            return true;
        }
        for (String key : fees.keySet()) {
            if (stock.containsKey(key)) ledger.offer(key, this, reserve.account(key, capacity(key), null));
        }
        return false;
    }

    boolean faces(TileEntity tile) {
        return charging && isValid() && getBaseMetaTileEntity().isAllowedToWork()
            && front(getBaseMetaTileEntity()) == tile;
    }

    void network(MagicLedger ticket, Map<String, Integer> fees) {
        if (type == 0 && charging && MagicWorks.loaded(0) && Loader.isModLoaded("thaumicenergistics"))
            MagicNetwork.offer(this, front(getBaseMetaTileEntity()), ticket, fees);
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
        if (stock.isEmpty()) return;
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
    private static boolean permitted(IGregTechTileEntity b, EntityPlayer player) {
        return VoidEndpoint.authorized(b.getOwnerUuid(), player.func_110124_au());
    }
    @Override public void onScrewdriverRightClick(ForgeDirection face, EntityPlayer player,
            float x, float y, float z, ItemStack tool) {
        IGregTechTileEntity base = getBaseMetaTileEntity();
        if (!base.isServerSide() || type == 1 || !permitted(base, player)) return;
        charging = !charging;
        fault = false;
        func_70296_d();
        tell(player, NAME[type] + (charging ? " · 已开启独立采集，虚能替代时仍采集" : " · 已停止采集，缓存仍可用"));
    }

    static boolean trophy(int school, ItemStack held) {
        if (held == null || held.field_77994_a <= 0 || JingweiMarkers.carrier(held)) return false;
        if (school == 2 && com.erul.industry.nac.ResearchPayment.dandelion(held)) return true;
        ItemStack expected = MagicWorks.trophy(school);
        return expected != null && expected.func_77969_a(held);
    }

    int waivers(int tier) {
        ItemStack first = func_70301_a(0);
        if (type == 1) return trophy(1, first) && MagicSources.Soul.tier(first) >= Math.max(1, tier) ? 2 : 0;
        if (type == 0) return trophy(0, first) ? 1 : 0;
        return (trophy(2, first) ? 4 : 0) | (trophy(3, func_70301_a(1)) ? 8 : 0);
    }

    private boolean relic(EntityPlayer player) {
        int index = player.field_71071_by.field_70461_c;
        if (index < 0 || index >= 9) return false;
        ItemStack held = player.field_71071_by.field_70462_a[index];
        int slot = type == 2 && (held == null ? func_70301_a(0) == null : trophy(3, held)) ? 1 : 0;
        ItemStack current = func_70301_a(slot);
        if (held == null && current != null) {
            func_70299_a(slot, null);
            player.field_71071_by.field_70462_a[index] = current;
            tell(player, NAME[type] + " · 已取回 " + current.func_82833_r());
        } else if (current == null && trophy(type + slot, held)) {
            func_70299_a(slot, player.field_71071_by.func_70298_a(index, 1));
            tell(player, NAME[type] + " · 已常驻 " + func_70301_a(slot).func_82833_r());
        } else return false;
        player.field_71071_by.func_70296_d();
        func_70296_d();
        return true;
    }

    private void orbClick(EntityPlayer player) {
        int index = player.field_71071_by.field_70461_c;
        if (index < 0 || index >= 9) return;
        // Only move the actual inventory slot, never a synthetic held item returned by a compatibility hook.
        ItemStack held = player.field_71071_by.field_70462_a[index];
        ItemStack orb = func_70301_a(0);
        if (orb != null && held == null) {
            func_70299_a(0, null);
            player.field_71071_by.field_70462_a[index] = orb;
            tell(player, "血契仓 · 已取回血球");
        } else if (orb == null && MagicWorks.loaded(1) && MagicSources.Soul.tier(held) > 0) {
            func_70299_a(0, player.field_71071_by.func_70298_a(index, 1));
            tell(player, "血契仓 · 已接入 " + MagicSources.Soul.tier(held) + " 阶血球");
        } else {
            if (orb == null || !MagicWorks.loaded(1) || MagicSources.Soul.tier(orb) <= 0)
                tell(player, "血契仓 · 请手持一枚已绑定的气血宝珠右击");
            else tell(player, "血契仓 · " + MagicSources.Soul.tier(orb) + " 阶 · "
                    + new MagicSources.Soul(orb).balance() + " LP · 空手右击取回");
            return;
        }
        player.field_71071_by.func_70296_d();
        func_70296_d();
    }

    @Override public boolean onRightclick(IGregTechTileEntity base, EntityPlayer player) {
        if (!base.isServerSide()) return true;
        if (type == 1) {
            if (permitted(base, player)) orbClick(player);
            else tell(player, "血契仓 · 仅限所属团队操作");
            return true;
        }
        if (permitted(base, player) && relic(player)) return true;
        int pages = Math.max(1, (stock.size() + 5) / 6);
        page %= pages;
        tell(player, NAME[type] + " · " + (fault ? "采集异常，已关闭" : charging ? "采集中" : "螺丝刀开启采集")
            + " · " + (page + 1) + "/" + pages);
        int i = 0;
        for (Map.Entry<String, Integer> e : stock.entrySet()) {
            if (i++ / 6 == page) tell(player, MagicCost.unit(e.getKey()) + " × " + e.getValue());
        }
        page++;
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
