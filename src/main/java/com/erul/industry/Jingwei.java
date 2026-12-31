package com.erul.industry;

import static gregtech.api.enums.ItemList.*;
import static gregtech.api.enums.TierEU.RECIPE_EV;
import static gregtech.api.recipe.RecipeMaps.assemblerRecipes;

import appeng.api.AEApi;
import appeng.api.config.Actionable;
import appeng.api.config.SecurityPermissions;
import appeng.api.implementations.IPowerChannelState;
import appeng.api.networking.GridFlags;
import appeng.api.networking.IGridNode;
import appeng.api.networking.crafting.ICraftingPatternDetails;
import appeng.api.networking.crafting.ICraftingProvider;
import appeng.api.networking.crafting.ICraftingProviderHelper;
import appeng.api.networking.events.MENetworkCraftingPatternChange;
import appeng.api.networking.security.IActionHost;
import appeng.api.networking.security.ISecurityGrid;
import appeng.api.networking.security.MachineSource;
import appeng.api.storage.data.IAEFluidStack;
import appeng.api.storage.data.IAEItemStack;
import appeng.api.util.AECableType;
import appeng.api.util.DimensionalCoord;
import appeng.me.GridAccessException;
import appeng.me.helpers.AENetworkProxy;
import appeng.me.helpers.IGridProxyable;
import appeng.util.Platform;
import appeng.util.item.AEFluidStack;
import appeng.util.item.AEItemStack;
import com.mojang.authlib.GameProfile;
import cpw.mods.fml.common.FMLCommonHandler;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import gregtech.api.GregTechAPI;
import gregtech.api.enums.Materials;
import gregtech.api.interfaces.ITexture;
import gregtech.api.interfaces.tileentity.IGregTechTileEntity;
import gregtech.api.recipe.RecipeMap;
import java.util.*;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.inventory.InventoryCrafting;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.ChatComponentTranslation;
import net.minecraftforge.common.util.ForgeDirection;
import net.minecraftforge.fluids.FluidStack;

/** One AE channel and one authoritative ledger, regardless of the number of attached machines. */
public class Jingwei extends JingweiHatch implements IGridProxyable, IActionHost, IPowerChannelState, ICraftingProvider, JingweiUpload {
    static final int MAIN = 31916, MIRROR = 31917;
    private static ItemStack mainStack, mirrorStack;
    static long recipeEpoch;
    private static final Comparator<JingweiPattern> PRIORITY = Comparator
        .comparingInt((JingweiPattern p) -> p.priority).reversed().thenComparingInt(p -> p.slot);
    final NavigableMap<Integer, JingweiPattern> slots = new TreeMap<>();
    final Set<JingweiPattern> pending = new TreeSet<>(PRIORITY);
    final Set<JingweiMirror> mirrors = Collections.newSetFromMap(new WeakHashMap<JingweiMirror, Boolean>());
    final JingweiMarkers common = new JingweiMarkers(256);
    final JingweiMarkers shared = new JingweiMarkers(64, true);
    final JingweiStock escrow = new JingweiStock();
    final Set<RecipeMap<?>> known = new LinkedHashSet<>();
    final JingweiUploadSlots uploadSlots = new JingweiUploadSlots(this);
    final JingweiNetwork network = new JingweiNetwork(this);
    private int legacyCapacity;
    private final Map<ICraftingPatternDetails, JingweiPattern> advertised = new HashMap<>();
    private final Set<JingweiPattern> returns = new LinkedHashSet<>();
    private final MachineSource source = new MachineSource(this);
    private AENetworkProxy proxy;
    private boolean publish = true, indexDirty = true, initialized;
    boolean locked;
    int capacity = 1024;
    long version;
    String alias = "";
    String identity = UUID.randomUUID().toString();

    public static void register() {
        for (int id : new int[]{MAIN, MIRROR}) {
            if (GregTechAPI.METATILEENTITIES[id] != null) throw new IllegalStateException("Occupied Jingwei MTE " + id);
        }
        mainStack = new Jingwei(MAIN).getStackForm(1);
        mirrorStack = new JingweiMirror(MIRROR).getStackForm(1);
        JingweiUpload.register();
        JingweiMessage.register();
        if (FMLCommonHandler.instance().getSide().isClient()) JingweiScreen.register();
    }
    public static void recipes() {
        // Six normal EV assembler slots. Neither machine consumes a late-game crafting buffer.
        ItemStack iface = AEApi.instance().definitions().blocks().iface().maybeStack(1).get();
        if (EdenRecipes.recipe(Hatch_Input_Bus_EV.get(1), Hatch_Input_EV.get(1), Robot_Arm_EV.get(2),
                Electric_Pump_EV.get(2), Circuit_Nanoprocessor.get(4), iface.func_77946_l())
                .fluidInputs(Materials.SolderingAlloy.getMolten(576)).itemOutputs(mainStack.func_77946_l())
                .duration(600).eut(RECIPE_EV).addTo(assemblerRecipes).isEmpty()) {
            throw new IllegalStateException("Missing Jingwei assembler recipe");
        }
        if (EdenRecipes.recipe(Hull_EV.get(1), Conveyor_Module_EV.get(1), Sensor_EV.get(1),
                Emitter_EV.get(1), Circuit_Nanoprocessor.get(2), iface.func_77946_l())
                .fluidInputs(Materials.SolderingAlloy.getMolten(288)).itemOutputs(mirrorStack.func_77946_l())
                .duration(300).eut(RECIPE_EV).addTo(assemblerRecipes).isEmpty()) {
            throw new IllegalStateException("Missing Jingwei mirror assembler recipe");
        }
    }
    public static Object server(EntityPlayer player, Object machine) {
        if (!(machine instanceof JingweiHatch)) return null;
        JingweiHatch hatch = (JingweiHatch) machine;
        if (!player.field_70170_p.field_72995_K && !hatch.access(player)) return null;
        return new JingweiMenu(player, hatch);
    }
    @SideOnly(Side.CLIENT) public static Object client(Object menu) {
        return menu instanceof JingweiMenu ? new JingweiScreen((JingweiMenu) menu) : null;
    }
    public static void recipesChanged() { recipeEpoch++; }

    Jingwei(int id) { super(id, "jingwei", "ME 超集成样板总成"); }
    Jingwei(String name, String[] description, ITexture[][][] textures) { super(name, description, textures); }
    @Override public Jingwei newMetaEntity(IGregTechTileEntity base) {
        return new Jingwei(mName, mDescriptionArray, mTextures);
    }
    @Override Jingwei master() { return this; }
    long tick() { return getBaseMetaTileEntity().getWorld().func_82737_E(); }
    boolean operational() { return initialized && live() && isActive() && getBaseMetaTileEntity().isAllowedToWork(); }
    public boolean hasMirrors() {
        for (JingweiMirror mirror : new ArrayList<>(mirrors)) if (mirror != null && mirror.master() == this) return true;
        return false;
    }
    boolean permits(EntityPlayer player) {
        if (!isActive()) return owner(player);
        try {
            ISecurityGrid security = getProxy().getSecurity();
            return !security.isAvailable() ? owner(player) : security.hasPermission(player, SecurityPermissions.BUILD)
                && security.hasPermission(player, SecurityPermissions.EXTRACT)
                && security.hasPermission(player, SecurityPermissions.INJECT);
        } catch (GridAccessException offline) { return false; }
    }
    @Override public boolean onWireCutterRightClick(ForgeDirection side, ForgeDirection wrench, EntityPlayer player,
            float x, float y, float z, ItemStack tool) {
        if (!player.func_70093_af()) return super.onWireCutterRightClick(side, wrench, player, x, y, z, tool);
        IGregTechTileEntity base = getBaseMetaTileEntity();
        if (base.isServerSide() && access(player) && base.func_70300_a(player))
            cpw.mods.fml.common.network.internal.FMLNetworkHandler.openGui(player, Industry.instance, JingweiName.GUI,
                base.getWorld(), base.getXCoord(), base.getYCoord(), base.getZCoord());
        return true;
    }

    @Override public void onLeftclick(IGregTechTileEntity base, EntityPlayer player) {
        if (base.isServerSide() && JingweiMirror.stick(player.func_70694_bm()) && owner(player) && permits(player)) {
            JingweiMirror.write(this, player.func_70694_bm());
            player.func_145747_a(new ChatComponentTranslation("erulindustry.jingwei.saved"));
        } else super.onLeftclick(base, player);
    }

    @Override public AENetworkProxy getProxy() {
        if (proxy == null) {
            proxy = new AENetworkProxy(this, "jingwei", mainStack, true);
            proxy.setFlags(GridFlags.REQUIRE_CHANNEL);
            proxy.setIdlePowerUsage(8);
            proxy.setValidSides(EnumSet.range(ForgeDirection.DOWN, ForgeDirection.EAST));
        }
        return proxy;
    }
    @Override public IGridNode getGridNode(ForgeDirection side) { return getProxy().getNode(); }
    @Override public IGridNode getActionableNode() { return getProxy().getNode(); }
    @Override public DimensionalCoord getLocation() { return new DimensionalCoord((TileEntity) getBaseMetaTileEntity()); }
    @Override public AECableType getCableConnectionType(ForgeDirection side) { return AECableType.SMART; }
    @Override public boolean isPowered() { return proxy != null && proxy.isPowered(); }
    @Override public boolean isActive() { return proxy != null && proxy.isActive(); }
    @Override public void gridChanged() { publish = true; }
    @Override public void securityBreak() {
        getProxy().setValidSides(EnumSet.noneOf(ForgeDirection.class));
        publish = true;
    }
    @Override public ItemStack getCrafterIcon() { return getMachineCraftingIcon(); }
    @Override public boolean isBusy() { return locked || !operational(); }

    @Override public void onFirstTick(IGregTechTileEntity base) {
        super.onFirstTick(base);
        if (!base.isServerSide()) return;
        for (JingweiPattern slot : slots.values()) slot.decode(base.getWorld(), slot.multiplier);
        refreshCapacity();
        network.reset();
        initialized = true;
        getProxy().onReady();
        IGridNode node = getProxy().getNode();
        if (node != null && base.getOwnerUuid() != null) {
            node.setPlayerID(AEApi.instance().registries().players().getID(new GameProfile(base.getOwnerUuid(), base.getOwnerName())));
        }
        catalogue();
    }
    @Override public void onPostTick(IGregTechTileEntity base, long timer) {
        if (!base.isServerSide() || !initialized) return;
        if (timer % 10 == 0) refreshCapacity();
        network.update(tick());
        boolean enabled = operational();
        if (base.isActive() != enabled) {
            base.setActive(enabled);
            publish = true;
        }
        if (publish && isActive() && (timer % 5 == 0 || !network.factories())) {
            try {
                getProxy().getGrid().postEvent(new MENetworkCraftingPatternChange(this, getProxy().getNode()));
                publish = false;
            } catch (GridAccessException offline) { return; }
        }
        if (isActive() && timer % 20 == 0 && !locked && (!returns.isEmpty() || !escrow.empty())) retryRefunds();
    }
    void refreshCapacity() {
        IGregTechTileEntity base = getBaseMetaTileEntity();
        if (base == null || !base.isServerSide()) return;
        if (legacyCapacity > 1024 && ResearchHub.importSlots(base, legacyCapacity)) {
            legacyCapacity = 0;
            dirty();
        }
        int current = Math.min(4096, Math.max(1024, ResearchHub.slots(base)));
        if (capacity != current) {
            capacity = current;
            catalogue();
            schedule();
        }
    }
    // A transfer to a smaller team must never discard occupied slots or grant that team research.
    int visibleCapacity() { return slots.isEmpty() ? capacity : Math.max(capacity, slots.lastKey() + 1); }
    void dirty() { version++; func_70296_d(); }
    void refreshPlans() { publish = indexDirty = true; }
    void catalogue() {
        refreshPlans();
        dirty();
    }
    void commonChanged() {
        // Revoke issued tickets immediately. Rebuild in bounded batches, with active orders first.
        network.rescan();
        dirty();
        schedule();
    }
    void changed(JingweiPattern pattern) {
        pattern.revision++;
        if (pattern.stock.empty()) pending.remove(pattern);
        else pending.add(pattern);
        dirty();
    }
    void schedule() {
        wake();
        for (JingweiMirror mirror : new ArrayList<>(mirrors)) if (mirror != null && mirror.master() == this) mirror.wake();
    }
    private boolean offerable(JingweiPattern pattern) {
        if (pattern.slot >= capacity || !pattern.active()) return false;
        // NAC resolves legacy boards on dispatch. Other controllers need a live exact route.
        return network.nativeOnly() || pattern.current(this) && !pattern.binding.isEmpty()
            && pattern.options.containsKey(pattern.binding);
    }
    private void index() {
        if (!indexDirty) return;
        advertised.clear();
        for (JingweiPattern pattern : slots.values()) {
            if (!offerable(pattern)) continue;
            JingweiPattern other = advertised.get(pattern.details);
            if (other == null || PRIORITY.compare(pattern, other) < 0) advertised.put(pattern.details, pattern);
        }
        indexDirty = false;
    }
    @Override public void provideCrafting(ICraftingProviderHelper helper) {
        if (!operational()) return;
        network.validate();
        index();
        for (JingweiPattern pattern : advertised.values()) helper.addCraftingOption(this, pattern.details);
    }
    JingweiPattern dispatchTarget(ICraftingPatternDetails pattern) {
        JingweiPattern target = advertised.get(pattern);
        return target != null && target.automatic && target.multiplier == 1 && offerable(target)
            && target.current(this) && target.resolved() ? target : null;
    }

    @Override public boolean pushPattern(ICraftingPatternDetails pattern, InventoryCrafting table) {
        if (pattern == null || table == null || isBusy()) return false;
        network.validate();
        index();
        JingweiPattern target = advertised.get(pattern);
        if (target == null || !offerable(target)) return false;
        JingweiStock received = JingweiStock.delivered(table);
        if (received == null || !received.multipleOf(target.bill, 0) || !target.stock.accept(received)) return false;
        changed(target);
        schedule();
        return true;
    }

    boolean install(ItemStack stack) {
        return installAt(stack, -1) != null;
    }
    boolean canInstall(ItemStack stack, int index) {
        return insert(stack, index, true) != null;
    }
    JingweiPattern installAt(ItemStack stack, int index) {
        return insert(stack, index, false);
    }
    private JingweiPattern insert(ItemStack stack, int index, boolean simulate) {
        if (locked || stack == null || stack.func_77973_b() == null || stack.field_77994_a <= 0
                || slots.size() >= capacity || index < -1 || index >= capacity) return null;
        if (index == -1) {
            index = 0;
            while (slots.containsKey(index)) index++;
        } else if (slots.containsKey(index)) return null;
        IGregTechTileEntity base = getBaseMetaTileEntity();
        if (base == null || !base.isServerSide()) return null;
        JingweiPattern pattern = new JingweiPattern(index, stack);
        locked = true;
        try {
            if (!pattern.decode(base.getWorld(), 1)) return null;
            if (simulate) return pattern;
            network.changed(pattern);
            slots.put(index, pattern);
            stack.field_77994_a--;
        } finally { locked = false; }
        catalogue();
        return pattern;
    }
    ItemStack removeAt(int index, boolean simulate) {
        if (locked || index < 0 || index >= visibleCapacity()) return null;
        JingweiPattern pattern = slots.get(index);
        if (pattern == null || pattern.refunding || !pattern.stock.empty()) return null;
        ItemStack result = pattern.encoded.func_77946_l();
        if (!simulate) {
            pattern.revision++;
            slots.remove(index);
            pending.remove(pattern);
            catalogue();
            schedule();
        }
        return result;
    }
    void refund(JingweiPattern pattern) {
        if (pattern.stock.empty() || locked) return;
        pattern.refunding = true;
        pattern.revision++;
        returns.add(pattern);
        catalogue();
    }
    private void retryRefunds() {
        locked = true;
        try {
            if (!escrow.empty()) {
                escrow.refund(this);
                dirty();
            }
            int count = Math.min(8, returns.size());
            for (int i = 0; i < count; i++) {
                JingweiPattern pattern = returns.iterator().next();
                pattern.stock.refund(this);
                returns.remove(pattern);
                changed(pattern);
                if (pattern.stock.empty()) {
                    pattern.refunding = false;
                    catalogue();
                } else returns.add(pattern);
            }
        } finally { locked = false; }
    }

    long withdraw(ItemStack item, long amount, Actionable mode) {
        try {
            IAEItemStack request = AEItemStack.create(item).setStackSize(amount);
            IAEItemStack actual = Platform.poweredExtraction(getProxy().getEnergy(), getProxy().getStorage().getItemInventory(), request, source, mode);
            return actual == null ? 0 : actual.getStackSize();
        } catch (GridAccessException offline) { return 0; }
    }
    long withdraw(FluidStack fluid, long amount, Actionable mode) {
        try {
            IAEFluidStack request = AEFluidStack.create(fluid).setStackSize(amount);
            IAEFluidStack actual = Platform.poweredExtraction(getProxy().getEnergy(), getProxy().getStorage().getFluidInventory(), request, source, mode);
            return actual == null ? 0 : actual.getStackSize();
        } catch (GridAccessException offline) { return 0; }
    }
    long depositEssentia(String aspect, long amount) {
        if (!cpw.mods.fml.common.Loader.isModLoaded("thaumicenergistics") || !operational()) return 0;
        try { return EssentiaWorks.Network.insert(getProxy(), source, aspect, amount); }
        catch (GridAccessException offline) { return 0; }
    }

    long deposit(ItemStack item, long amount) {
        if (item == null || item.func_77973_b() == null || amount <= 0 || !live() || !isActive()) return 0;
        try {
            IAEItemStack request = AEItemStack.create(item).setStackSize(amount);
            IAEItemStack left = Platform.poweredInsert(getProxy().getEnergy(), getProxy().getStorage().getItemInventory(), request, source);
            return left == null ? amount : amount - left.getStackSize();
        } catch (GridAccessException offline) { return 0; }
    }
    long deposit(FluidStack fluid, long amount) {
        if (fluid == null || fluid.getFluid() == null || amount <= 0 || !live() || !isActive()) return 0;
        try {
            IAEFluidStack request = AEFluidStack.create(fluid).setStackSize(amount);
            IAEFluidStack left = Platform.poweredInsert(getProxy().getEnergy(), getProxy().getStorage().getFluidInventory(), request, source);
            return left == null ? amount : amount - left.getStackSize();
        } catch (GridAccessException offline) { return 0; }
    }

    private void save(NBTTagCompound tag) {
        // A paid job can still target an empty buffer after the last claim.
        tag.func_74778_a("JWId", identity);
        tag.func_74778_a("JWAlias", alias);
        // Never bake a team's entitlement into a portable machine. Only pre-0.23 grants migrate.
        tag.func_74768_a("JWCapacity", Math.max(1024, legacyCapacity));
        tag.func_74757_a("JWTeamCapacity", legacyCapacity <= 1024);
        NBTTagList entries = new NBTTagList();
        for (JingweiPattern pattern : slots.values()) entries.func_74742_a(pattern.save());
        tag.func_74782_a("JWPatterns", entries);
        tag.func_74782_a("JWCommon", common.save());
        tag.func_74782_a("JWShared", shared.save());
        tag.func_74782_a("JWReturn", escrow.save());
    }
    @Override public void saveNBTData(NBTTagCompound tag) {
        super.saveNBTData(tag);
        save(tag);
        getProxy().writeToNBT(tag);
    }
    @Override public void setItemNBT(NBTTagCompound tag) {
        super.setItemNBT(tag);
        save(tag);
    }
    @Override public void loadNBTData(NBTTagCompound tag) {
        super.loadNBTData(tag);
        alias = JingweiName.clean(tag.func_74779_i("JWAlias"));
        String savedId = tag.func_74779_i("JWId");
        if (!savedId.isEmpty()) identity = savedId;
        legacyCapacity = tag.func_74767_n("JWTeamCapacity") ? 0 : Math.min(4096, tag.func_74762_e("JWCapacity"));
        capacity = Math.max(1024, legacyCapacity);
        pending.clear();
        returns.clear();
        slots.clear();
        advertised.clear();
        network.reset();
        common.load(tag.func_74775_l("JWCommon"));
        shared.load(tag.func_74775_l("JWShared"));
        escrow.load(tag.func_74775_l("JWReturn"));
        NBTTagList entries = tag.func_150295_c("JWPatterns", 10);
        for (int i = 0; i < entries.func_74745_c(); i++) {
            JingweiPattern pattern = JingweiPattern.read(entries.func_150305_b(i));
            if (pattern == null || pattern.slot < 0 || pattern.slot >= 4096 || slots.containsKey(pattern.slot)) continue;
            slots.put(pattern.slot, pattern);
            if (!pattern.stock.empty()) pending.add(pattern);
            if (pattern.refunding) returns.add(pattern);
        }
        initialized = false;
        publish = indexDirty = true;
        getProxy().readFromNBT(tag);
    }
}
