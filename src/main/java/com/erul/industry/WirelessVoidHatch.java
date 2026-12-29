package com.erul.industry;

import com.cleanroommc.modularui.api.drawable.IKey;
import com.cleanroommc.modularui.api.widget.IWidget;
import com.cleanroommc.modularui.factory.PosGuiData;
import com.cleanroommc.modularui.screen.ModularPanel;
import com.cleanroommc.modularui.screen.UISettings;
import com.cleanroommc.modularui.value.sync.IntSyncValue;
import com.cleanroommc.modularui.value.sync.PanelSyncManager;
import com.cleanroommc.modularui.value.sync.StringSyncValue;
import com.cleanroommc.modularui.widgets.ListWidget;
import gregtech.api.enums.ItemList;
import gregtech.api.enums.Textures.BlockIcons;
import gregtech.api.interfaces.ITexture;
import gregtech.api.interfaces.tileentity.IGregTechTileEntity;
import gregtech.api.render.TextureFactory;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import mcp.mobius.waila.api.IWailaConfigHandler;
import mcp.mobius.waila.api.IWailaDataAccessor;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.ChatComponentTranslation;
import net.minecraft.util.StatCollector;
import net.minecraft.world.World;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.common.util.ForgeDirection;

/** The receiver pulls from loaded, mutually bound outputs. No stock exists outside the two hatches. */
public final class WirelessVoidHatch extends VoidHatch {
    static final int STORAGE = 24_000, RATE = 2_400;
    private static final String MESSAGE = "erulindustry.voidlink.", STICK = "erulVoidEndpoint";
    private UUID key = UUID.randomUUID();
    private VoidEndpoint target;
    private final List<VoidEndpoint> sources = new ArrayList<>();
    private int cursor;

    WirelessVoidHatch(int id, boolean output) {
        super(id, output, 12, output ? "erulindustry.wireless_void_output" : "erulindustry.wireless_void_input",
            output ? "无线虚能输出仓" : "无线虚能输入仓", description(output));
    }

    private WirelessVoidHatch(String name, String[] desc, ITexture[][][] textures, boolean output) {
        super(name, desc, textures, output, 12);
    }

    @Override public WirelessVoidHatch newMetaEntity(IGregTechTileEntity base) {
        return new WirelessVoidHatch(mName, mDescriptionArray, mTextures, output);
    }

    @Override int capacity() { return STORAGE; }
    @Override boolean enabled() { return getBaseMetaTileEntity().isAllowedToWork(); }
    @Override int receive(int amount) { return 0; } // Space pipes cannot supply a wireless input.
    UUID key() { return key; }

    private VoidEndpoint address() { return new VoidEndpoint(getBaseMetaTileEntity(), key); }
    private UUID owner() { return getBaseMetaTileEntity().getOwnerUuid(); }
    private boolean allowed(EntityPlayer player) {
        return !(player instanceof FakePlayer) && VoidEndpoint.authorized(player.func_110124_au(), owner());
    }

    private String connect(EntityPlayer player, VoidEndpoint endpoint) {
        if (endpoint == null) return "pick_input";
        WirelessVoidHatch input = endpoint.resolve();
        if (input == null || input.output) return endpoint.loaded() ? "stale" : "unloaded";
        if (!input.allowed(player) || !VoidEndpoint.authorized(owner(), input.owner())) return "denied";
        if (target != null && !target.matches(input)) return "unlink_first";
        input.sources.removeIf(source -> source.at(getBaseMetaTileEntity()));
        input.sources.add(address());
        target = input.address();
        input.func_70296_d();
        func_70296_d();
        return "bound";
    }

    private void disconnect() {
        if (output && target != null) {
            WirelessVoidHatch input = target.resolve();
            if (input != null && input.sources.removeIf(source -> source.matches(this))) input.func_70296_d();
        }
        for (VoidEndpoint source : sources) {
            WirelessVoidHatch peer = source.resolve();
            if (peer != null && peer.target != null && peer.target.matches(this)) {
                peer.target = null;
                peer.func_70296_d();
            }
        }
        sources.clear();
        target = null;
        // Also invalidate unloaded peers and old data sticks. Keep stock and bandwidth counters intact.
        key = UUID.randomUUID();
        func_70296_d();
    }

    private String useStick(EntityPlayer player, ItemStack held) {
        if (!allowed(player)) return "denied";
        if (held.field_77994_a != 1) return "single";
        NBTTagCompound tag = held.func_77978_p();
        if (output) return connect(player, tag == null ? null : VoidEndpoint.read(tag.func_74775_l(STICK)));
        if (tag == null) tag = new NBTTagCompound();
        for (Object name : tag.func_150296_c()) {
            if (!STICK.equals(name) && !"GT.CraftingComponents".equals(name) && !"display".equals(name)) return "occupied";
        }
        tag.func_74782_a(STICK, address().save());
        held.func_77982_d(tag);
        func_70296_d();
        player.field_71071_by.func_70296_d();
        return "recorded";
    }

    @Override public boolean onRightclick(IGregTechTileEntity base, EntityPlayer player) {
        if (!base.isServerSide()) return true;
        ItemStack held = player.func_71045_bC();
        if (held != null && ItemList.Tool_DataStick.isStackEqual(held, false, true)) {
            String result = useStick(player, held);
            player.func_145747_a(new ChatComponentTranslation(MESSAGE + result));
        } else {
            openGui(player);
        }
        return true;
    }

    @Override public void onScrewdriverRightClick(ForgeDirection side, EntityPlayer player,
            float x, float y, float z, ItemStack tool) {
        if (!player.func_70093_af() || !getBaseMetaTileEntity().isServerSide()) return;
        boolean allowed = allowed(player);
        if (allowed) disconnect();
        player.func_145747_a(new ChatComponentTranslation(MESSAGE + (allowed ? "unbound" : "denied")));
    }

    @Override void service(long now) {
        if (output || sources.isEmpty() || !enabled() || !operational()) return;
        int burst = RATE * INTERVAL / 20 - traffic.recent(now, INTERVAL);
        int remaining = Math.min(Math.min(burst, RATE - traffic.total(now)), STORAGE - stored);
        // Rotate the first sender so a backlogged output cannot starve its neighbours.
        int count = sources.size();
        for (int i = 0; i < count && remaining > 0; i++) {
            cursor %= count;
            WirelessVoidHatch source = sources.get(cursor++).resolve();
            if (source == null || !source.output || source.stored <= 0 || !source.enabled()
                    || source.target == null || !source.target.matches(this)
                    || !VoidEndpoint.authorized(owner(), source.owner()) || !source.operational()) continue;
            int amount = Math.min(remaining, Math.min(source.stored, RATE - source.traffic.total(now)));
            if (amount <= 0) continue;
            source.traffic.record(now, amount);
            traffic.record(now, amount);
            source.change(-amount);
            change(amount);
            remaining -= amount;
        }
    }

    @Override public void saveNBTData(NBTTagCompound tag) {
        super.saveNBTData(tag);
        tag.func_74778_a("voidKey", key.toString());
        traffic.save(tag);
        if (target != null) tag.func_74782_a("voidTarget", target.save());
        else tag.func_82580_o("voidTarget");
        NBTTagList entries = new NBTTagList();
        for (VoidEndpoint source : sources) entries.func_74742_a(source.save());
        tag.func_74782_a("voidSources", entries);
    }

    @Override public void loadNBTData(NBTTagCompound tag) {
        super.loadNBTData(tag);
        traffic.load(tag, RATE);
        sources.clear();
        target = null;
        try {
            key = UUID.fromString(tag.func_74779_i("voidKey"));
        } catch (IllegalArgumentException invalid) {
            key = UUID.randomUUID();
            return;
        }
        if (output) {
            target = VoidEndpoint.read(tag.func_74775_l("voidTarget"));
        } else {
            NBTTagList entries = tag.func_150295_c("voidSources", 10);
            for (int i = 0; i < entries.func_74745_c(); i++) {
                VoidEndpoint source = VoidEndpoint.read(entries.func_150305_b(i));
                if (source != null) sources.add(source);
            }
        }
    }

    private int rate() { return traffic.total(serverTick(getBaseMetaTileEntity())); }

    private String connectionState(VoidEndpoint endpoint) {
        WirelessVoidHatch peer = endpoint.resolve();
        if (peer == null) return endpoint.loaded() ? "stale" : "unloaded";
        WirelessVoidHatch source = output ? this : peer;
        WirelessVoidHatch input = output ? peer : this;
        if (!source.output || input.output || source.target == null || !source.target.matches(input)) return "stale";
        if (output && input.sources.stream().noneMatch(peerSource -> peerSource.matches(this))) return "stale";
        if (!VoidEndpoint.authorized(owner(), peer.owner())) return "denied";
        if (!peer.enabled() || !peer.operational()) return "peer_off";
        if (input.stored >= STORAGE) return "full";
        if (source.rate() >= RATE || input.rate() >= RATE) return "limit";
        if (source.stored == 0 && source.rate() == 0) return "empty";
        return "active";
    }

    private String state() {
        if (output ? target == null : sources.isEmpty()) return "unlinked";
        if (!enabled() || !operational()) return "offline";
        if (output) return connectionState(target);
        String result = "empty";
        for (VoidEndpoint source : sources) {
            result = connectionState(source);
            if ("active".equals(result) || "limit".equals(result) || "full".equals(result)) break;
        }
        return result;
    }

    private String connections(EntityPlayer player) {
        if (!allowed(player)) return "";
        if (output) return target == null ? "" : target.coordinates();
        StringBuilder lines = new StringBuilder();
        for (VoidEndpoint source : sources) {
            if (lines.length() > 0) lines.append('\n');
            lines.append(source.coordinates());
        }
        return lines.toString();
    }

    @Override protected boolean forceUseMui2() { return true; }
    @Override public ModularPanel buildUI(PosGuiData data, PanelSyncManager sync, UISettings settings) {
        IntSyncValue balance = new IntSyncValue(() -> stored);
        IntSyncValue speed = new IntSyncValue(this::rate);
        StringSyncValue status = new StringSyncValue(this::state);
        StringSyncValue links = new StringSyncValue(() -> connections(data.getPlayer()));
        sync.syncValue("stored", balance);
        sync.syncValue("rate", speed);
        sync.syncValue("status", status);
        sync.syncValue("links", links);
        ModularPanel panel = ModularPanel.defaultPanel(getGuiId(), 232, 158);
        panel.child(IKey.lang("gt.blockmachines." + mName + ".name").asWidget().pos(8, 7));
        ListWidget<IWidget, ?> lines = new ListWidget<>();
        lines.pos(8, 23).size(216, 128);
        lines.child(IKey.lang(MESSAGE + "balance", () -> new Object[]{balance.getIntValue()}).asWidget().widthRel(1));
        lines.child(IKey.lang(MESSAGE + (output ? "sent" : "received"), () -> new Object[]{speed.getIntValue()}).asWidget().widthRel(1));
        lines.child(IKey.lang(() -> MESSAGE + status.getStringValue()).asWidget().color(0xff235471).widthRel(1));
        lines.child(IKey.lang(MESSAGE + (output ? "target" : "sources")).asWidget().widthRel(1));
        lines.child(IKey.dynamic(links::getStringValue).asWidget().widthRel(1));
        lines.child(IKey.lang(MESSAGE + "bind").asWidget().widthRel(1));
        lines.child(IKey.lang(MESSAGE + "unbind").asWidget().widthRel(1));
        return panel.child(lines);
    }

    @Override public void getWailaNBTData(EntityPlayerMP player, TileEntity tile, NBTTagCompound tag,
            World world, int x, int y, int z) {
        super.getWailaNBTData(player, tile, tag, world, x, y, z);
        tag.func_74768_a("voidStock", stored);
        tag.func_74768_a("voidRate", rate());
        tag.func_74778_a("voidState", state());
    }

    @Override public void getWailaBody(ItemStack stack, List<String> lines, IWailaDataAccessor data, IWailaConfigHandler config) {
        super.getWailaBody(stack, lines, data, config);
        NBTTagCompound tag = data.getNBTData();
        if (!tag.func_74764_b("voidState")) return;
        lines.add(StatCollector.func_74837_a(MESSAGE + "balance", tag.func_74762_e("voidStock")));
        lines.add(StatCollector.func_74837_a(MESSAGE + (output ? "sent" : "received"), tag.func_74762_e("voidRate")));
        lines.add(StatCollector.func_74838_a(MESSAGE + tag.func_74779_i("voidState")));
    }

    private static String[] description(boolean output) {
        return new String[]{StatCollector.func_74838_a(MESSAGE + (output ? "dish" : "reactor")),
            StatCollector.func_74838_a(MESSAGE + "capacity"), StatCollector.func_74838_a(MESSAGE + "bind"),
            StatCollector.func_74838_a(MESSAGE + "unbind")};
    }
    @Override public String[] getDescription() { return description(output); }
    @Override public ITexture[] getTexturesInactive(ITexture base) {
        return new ITexture[]{base, TextureFactory.of(BlockIcons.OVERLAY_WIRELESS_CONTROLLER),
            TextureFactory.of(output ? BlockIcons.OVERLAY_PIPE_OUT : BlockIcons.OVERLAY_PIPE_IN)};
    }
    @Override public ITexture[] getTexturesActive(ITexture base) { return getTexturesInactive(base); }
}
