package com.erul.industry;

import static com.erul.industry.ConsoleReadout.*;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import gregtech.api.interfaces.tileentity.IGregTechTileEntity;
import gregtech.api.metatileentity.implementations.MTEHatch;
import gregtech.api.recipe.check.CheckRecipeResult;
import gregtech.api.recipe.check.CheckRecipeResultRegistry;
import gregtech.api.structure.error.PositionedStructureError;
import gregtech.api.structure.error.StructureError;
import gregtech.api.util.GTUtility;
import io.netty.buffer.Unpooled;
import java.io.IOException;
import java.util.Collections;
import java.util.List;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.inventory.Container;
import net.minecraft.inventory.ICrafting;
import net.minecraft.inventory.Slot;
import net.minecraft.item.ItemStack;
import net.minecraft.network.PacketBuffer;

/** GUI 5. GT retains all recipe, hatch, energy, circuit and structure state. */
final class IndustryConsole extends Container {
    static final int DISH = 31899, REACTOR = 31900, SIPHON = 31901, MOBIUS = 31902;
    static final int RESONATOR = 31906, INDUCER = 31907, MAGNET = 31908;
    static final int CHECK = 7, ENABLE = 8, DISABLE = 9, GT_PANEL = 10;

    final IndustryController<?> machine;
    final int id, inventoryStart;
    final ConsoleReadout display = new ConsoleReadout();
    private final EntityPlayer viewer;
    private final FaultList faults = new FaultList();
    private ConsoleReadout previous;
    private List<StructureError> errors = Collections.emptyList();
    private long nextSample, nextErrorRead;
    private int lastProgress = -1;
    private boolean advanced;
    long checkedUntil;

    static boolean supports(Object machine, int id) {
        return machine instanceof SubspacePlant && id >= DISH && id <= MOBIUS
            || machine instanceof UVController && (id == RESONATOR || id == INDUCER)
            || machine instanceof MagnetGenerator && id == MAGNET;
    }

    static Object server(EntityPlayer player, Object machine) {
        if (!(machine instanceof IndustryController)) return null;
        IndustryController<?> tile = (IndustryController<?>)machine;
        IGregTechTileEntity base = tile.getBaseMetaTileEntity();
        if (base == null || !supports(tile, base.getMetaTileID()) || base.getMetaTileEntity() != tile
                || player.field_70170_p != base.getWorld() || !tile.isValid()) return null;
        // MatrixMenu.Handler resolves the menu on both sides. Only the server owns GT access checks.
        if (base.isServerSide() && !base.func_70300_a(player)) return null;
        return new IndustryConsole(player, tile, base.getMetaTileID());
    }

    @SideOnly(Side.CLIENT)
    static Object client(Object menu) {
        return menu instanceof IndustryConsole ? new ConsoleScreen((IndustryConsole)menu) : null;
    }

    private IndustryConsole(EntityPlayer player, IndustryController<?> tile, int type) {
        viewer = player;
        machine = tile;
        id = type;
        inventoryStart = id == MAGNET || id == MOBIUS ? 1 : 0;
        if (inventoryStart != 0) {
            func_75146_a(new Slot(tile, tile.getControllerSlotIndex(), 190, 142) {
                @Override public boolean func_75214_a(ItemStack stack) {
                    return GTUtility.isAnyIntegratedCircuit(stack) && acceptsCircuit(id, stack.func_77960_j());
                }
                @Override public int func_75219_a() { return 1; }
            });
        }
        for (int row = 0; row < 4; row++) for (int col = 0; col < 9; col++) {
            int index = row == 3 ? col : 9 + row * 9 + col;
            func_75146_a(new Slot(player.field_71071_by, index, 14 + col * 18, 146 + row * 18 + (row == 3 ? 4 : 0)));
        }
    }

    static boolean acceptsCircuit(int id, int number) {
        if (id == MAGNET) return number == 20 || number == 21;
        return id == MOBIUS && number >= 1 && number <= ParticleRecipes.ENERGIES.length;
    }

    @Override public boolean func_75145_c(EntityPlayer player) {
        IGregTechTileEntity base = machine.getBaseMetaTileEntity();
        return player == viewer && base != null && base.getMetaTileEntity() == machine && machine.isValid()
            && player.field_70170_p == base.getWorld() && base.getMetaTileID() == id
            && (base.isClientSide() || base.func_70300_a(player));
    }

    private boolean viewing(EntityPlayer player) {
        return player.field_71070_bA == this && func_75145_c(player);
    }

    @Override public ItemStack func_75144_a(int index, int button, int mode, EntityPlayer player) {
        if (!viewing(player) || index >= inventoryStart + 36) return null;
        // Vanilla number keys put the entire hotbar stack into an empty custom slot in 1.7.10.
        if (mode == 2 && index == 0 && inventoryStart == 1 && button >= 0 && button < 9) {
            Slot circuit = func_75139_a(0);
            if (!circuit.func_75216_d()) {
                if (circuit.func_75214_a(player.field_71071_by.func_70301_a(button))) {
                    func_82846_b(player, inventoryStart + 27 + button);
                }
                return null;
            }
        }
        return super.func_75144_a(index, button, mode, player);
    }

    @Override public ItemStack func_82846_b(EntityPlayer player, int index) {
        if (!viewing(player) || index < 0 || index >= inventoryStart + 36) return null;
        Slot source = func_75139_a(index);
        if (!source.func_75216_d() || !source.func_82869_a(player)) return null;
        ItemStack stack = source.func_75211_c(), before = stack.func_77946_l();
        if (index < inventoryStart) {
            if (!func_75135_a(stack, inventoryStart, inventoryStart + 36, true)) return null;
        } else if (inventoryStart != 0 && func_75139_a(0).func_75214_a(stack)) {
            // 1.7.10 mergeItemStack ignores slot limits when filling an empty slot.
            if (func_75139_a(0).func_75216_d() || stack.field_77994_a < 1) return null;
            func_75139_a(0).func_75215_d(stack.func_77979_a(1));
        } else if (index < inventoryStart + 27) {
            if (!func_75135_a(stack, inventoryStart + 27, inventoryStart + 36, false)) return null;
        } else if (!func_75135_a(stack, inventoryStart, inventoryStart + 27, false)) return null;
        if (stack.field_77994_a == 0) source.func_75215_d(null);
        else source.func_75218_e();
        source.func_82870_a(player, stack);
        return before;
    }

    @Override public boolean func_75140_a(EntityPlayer player, int action) {
        if (player.field_70170_p.field_72995_K || !viewing(player) || player.field_71071_by.func_70445_o() != null) return false;
        IGregTechTileEntity base = machine.getBaseMetaTileEntity();
        switch (action) {
            case CHECK:
                long now = base.getWorld().func_82737_E();
                if (now < machine.nextConsoleCheck) return false;
                machine.nextConsoleCheck = now + 20;
                machine.checkStructure(true, base);
                faults.reset();
                readErrors(now);
                for (StructureError error : errors) {
                    if (faults.count == 6) break;
                    if (error instanceof PositionedStructureError) mark((PositionedStructureError)error);
                }
                break;
            case ENABLE:
                if (!base.isAllowedToWork()) base.enableWorking();
                break;
            case DISABLE:
                if (base.isAllowedToWork()) base.disableWorking();
                break;
            case GT_PANEL:
                machine.openGui(player);
                return true;
            default: return false;
        }
        nextSample = 0;
        return true;
    }

    private void readErrors(long now) {
        // Use GT's already completed scan. Replaying the hatch adders here would count receivers twice.
        List<StructureError> latest = machine.mMachine ? Collections.emptyList() : machine.getStructureErrorsSyncer().getValue();
        if (faults.count > 0 && !errors.equals(latest)) faults.reset();
        errors = latest;
        nextErrorRead = now + 20;
    }

    private void mark(PositionedStructureError error) {
        // GT 5.09.54.279 writes its absolute X/Y/Z first, followed by expected block names.
        PacketBuffer data = new PacketBuffer(Unpooled.buffer());
        try {
            error.serialize(data);
            faults.mark(1, data.readInt(), data.readInt(), data.readInt());
        } catch (IOException unreadable) {
            // The GT display string still contains the coordinate and block description.
        } finally {
            data.release();
        }
    }

    private String[] readings(int[] values, IGregTechTileEntity base, long now) {
        if (machine instanceof SubspacePlant) {
            SubspacePlant plant = (SubspacePlant)machine;
            if (id == DISH) values[PORT] = (int)plant.portCount(PlantStructure.Port.VOID_OUT);
            if (id == REACTOR) values[PORT] = (int)plant.portCount(PlantStructure.Port.VOID_IN);
            if (id == MOBIUS) values[PORT] = (int)plant.portCount(PlantStructure.Port.BEAM_IN);
            values[BEAM_OUT] = (int)plant.portCount(PlantStructure.Port.BEAM_OUT);
            if (id == SIPHON && machine.mMachine) values[COMBS] = PlantStructure.combs(base);
            return plant.consoleLines();
        }
        if (machine instanceof UVController) {
            VeilField field = VeilField.get(base.getWorld());
            int cx = base.getXCoord() >> 4, cz = base.getZCoord() >> 4;
            for (int cell = 0; cell < 9; cell++) {
                values[FIELD + cell] = field.level(cx + cell % 3 - 1, cz + cell / 3 - 1, now);
            }
            return ((UVController)machine).consoleLines();
        }
        MagnetGenerator magnet = (MagnetGenerator)machine;
        values[CORE] = magnet.core;
        values[COIL] = magnet.coil;
        values[RECOVERY] = magnet.recovery;
        values[LOAD] = magnet.consoleLoad();
        return magnet.consoleLines();
    }

    private ConsoleReadout sample(long now) {
        IGregTechTileEntity base = machine.getBaseMetaTileEntity();
        ConsoleReadout result = new ConsoleReadout();
        int[] values = result.values;
        values[ELAPSED] = machine.mProgresstime;
        values[DURATION] = machine.mMaxProgresstime;
        values[FLAGS] = (machine.mMachine ? FORMED : 0) | (base.isAllowedToWork() ? ENABLED : 0) | (base.isActive() ? ACTIVE : 0);
        if (machine instanceof MagnetGenerator) {
            if (((MagnetGenerator)machine).consoleProducing()) values[FLAGS] |= MOVING;
        } else if (machine.mMachine && base.isAllowedToWork() && values[DURATION] > 0 && advanced) {
            values[FLAGS] |= MOVING;
        }
        long power = values[DURATION] > 0 ? machine.lEUt : 0;
        values[POWER] = (int)power;
        values[POWER_HIGH] = (int)(power >>> 32);
        for (MTEHatch hatch : machine.getExoticAndNormalEnergyHatchList()) {
            if (!hatch.isValid()) continue;
            values[ENERGY]++;
            values[TIER] = Math.max(values[TIER], hatch.mTier);
        }
        values[ITEM_IN] = machine.mInputBusses.size();
        values[ITEM_OUT] = machine.mOutputBusses.size();
        values[FLUID_IN] = machine.mInputHatches.size();
        values[FLUID_OUT] = machine.mOutputHatches.size();
        result.line(STATUS, machine instanceof MagnetGenerator ? ((MagnetGenerator)machine).consoleStatus() : machine.shortStatus());
        if (!base.isAllowedToWork() && base.wasShutdown() && base.getLastShutDownReason() != null) {
            result.line(ALERT, base.getLastShutDownReason().getDisplayString());
        }
        int row = FIRST_LINE;
        for (String line : readings(values, base, now)) {
            if (row >= FIRST_ERROR) break;
            // A rift instability warning must stay visible even on a second telemetry sheet.
            if (line != null && line.startsWith("§c")) {
                result.line(ALERT, line);
                continue;
            }
            result.line(row, line);
            if (!result.text[row].isEmpty() && !result.text[row].equals(result.text[STATUS])) row++;
            else result.text[row] = "";
        }
        if (machine.mMachine) {
            if (faults.count != 0) faults.reset();
            errors = Collections.emptyList();
            CheckRecipeResult check = machine.getCheckRecipeResult();
            if (base.isAllowedToWork() && values[DURATION] <= 0 && check != null && !check.wasSuccessful()
                    && check != CheckRecipeResultRegistry.NO_RECIPE && check != CheckRecipeResultRegistry.NONE) {
                result.line(FIRST_ERROR, check.getDisplayString());
            }
        } else {
            if (now >= nextErrorRead) readErrors(now);
            for (int i = 0; i < Math.min(errors.size(), 6); i++) result.line(FIRST_ERROR + i, errors.get(i).getDisplayString());
        }
        System.arraycopy(faults.data, 0, values, FAULT, FaultList.SIZE);
        return result;
    }

    @Override public void func_75142_b() {
        if (!func_75145_c(viewer)) return;
        super.func_75142_b();
        if (field_75149_d.isEmpty() || viewer.field_70170_p.field_72995_K) return;
        long now = viewer.field_70170_p.func_82737_E();
        // A short repeated recipe can return to the same progress between instrument refreshes.
        if (lastProgress >= 0 && lastProgress != machine.mProgresstime) advanced = true;
        lastProgress = machine.mProgresstime;
        if (now < nextSample) return;
        nextSample = now + 5;
        ConsoleReadout current = sample(now);
        advanced = false;
        for (Object listener : field_75149_d) {
            ICrafting target = (ICrafting)listener;
            current.changes(previous, (key, value) -> target.func_71112_a(this, key, value));
        }
        previous = current;
    }

    @Override @SideOnly(Side.CLIENT) public void func_75137_b(int key, int value) {
        if (display.receive(key, value)) {
            System.arraycopy(display.values, FAULT, faults.data, 0, FaultList.SIZE);
            FaultOverlay.show(faults);
            checkedUntil = System.currentTimeMillis() + 1100;
        }
    }
}
