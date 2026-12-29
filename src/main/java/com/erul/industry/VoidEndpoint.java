package com.erul.industry;

import gregtech.api.interfaces.tileentity.IGregTechTileEntity;
import gregtech.common.misc.spaceprojects.SpaceProjectManager;
import java.util.UUID;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.world.World;
import net.minecraftforge.common.DimensionManager;

/** A particular installed hatch. Coordinates alone never authorize a transfer. */
final class VoidEndpoint {
    private static final UUID NO_OWNER = new UUID(0, 0);
    private final int dimension, x, y, z;
    private final UUID owner, key;

    VoidEndpoint(IGregTechTileEntity base, UUID key) {
        dimension = base.getWorld().field_73011_w.field_76574_g;
        x = base.getXCoord();
        y = base.getYCoord();
        z = base.getZCoord();
        owner = base.getOwnerUuid();
        this.key = key;
    }

    private VoidEndpoint(NBTTagCompound tag) {
        dimension = tag.func_74762_e("dim");
        x = tag.func_74762_e("x");
        y = tag.func_74762_e("y");
        z = tag.func_74762_e("z");
        owner = UUID.fromString(tag.func_74779_i("owner"));
        key = UUID.fromString(tag.func_74779_i("key"));
    }

    static VoidEndpoint read(NBTTagCompound tag) {
        if (!tag.func_74764_b("dim") || !tag.func_74764_b("x") || !tag.func_74764_b("y") || !tag.func_74764_b("z")) return null;
        try {
            return new VoidEndpoint(tag);
        } catch (IllegalArgumentException invalid) {
            return null;
        }
    }

    NBTTagCompound save() {
        NBTTagCompound tag = new NBTTagCompound();
        tag.func_74768_a("dim", dimension);
        tag.func_74768_a("x", x);
        tag.func_74768_a("y", y);
        tag.func_74768_a("z", z);
        tag.func_74778_a("owner", owner.toString());
        tag.func_74778_a("key", key.toString());
        return tag;
    }

    static boolean authorized(UUID a, UUID b) {
        if (a == null || b == null || NO_OWNER.equals(a) || NO_OWNER.equals(b)) return false;
        if (a.equals(b)) return true;
        UUID team = SpaceProjectManager.spaceTeams.getOrDefault(a, a);
        return team != null && team.equals(SpaceProjectManager.spaceTeams.getOrDefault(b, b));
    }

    static boolean installed(IGregTechTileEntity tile) {
        World world = tile.getWorld();
        int x = tile.getXCoord(), y = tile.getYCoord(), z = tile.getZCoord();
        return world != null && world == DimensionManager.getWorld(world.field_73011_w.field_76574_g)
            && world.func_72899_e(x, y, z) && world.func_147438_o(x, y, z) == tile;
    }

    boolean at(IGregTechTileEntity base) {
        return dimension == base.getWorld().field_73011_w.field_76574_g && x == base.getXCoord()
            && y == base.getYCoord() && z == base.getZCoord();
    }

    boolean matches(WirelessVoidHatch hatch) {
        IGregTechTileEntity base = hatch.getBaseMetaTileEntity();
        return base != null && key.equals(hatch.key()) && owner.equals(base.getOwnerUuid()) && at(base);
    }

    boolean loaded() {
        World world = DimensionManager.getWorld(dimension);
        return world != null && world.func_72899_e(x, y, z);
    }

    WirelessVoidHatch resolve() {
        World world = DimensionManager.getWorld(dimension);
        if (world == null || !world.func_72899_e(x, y, z)) return null;
        TileEntity tile = world.func_147438_o(x, y, z);
        if (!(tile instanceof IGregTechTileEntity) || tile.func_145837_r()) return null;
        Object part = ((IGregTechTileEntity)tile).getMetaTileEntity();
        if (!(part instanceof WirelessVoidHatch)) return null;
        WirelessVoidHatch hatch = (WirelessVoidHatch)part;
        return hatch.getBaseMetaTileEntity() == tile && hatch.isValid() && matches(hatch) ? hatch : null;
    }

    String coordinates() {
        return "D" + dimension + "  (" + x + ", " + y + ", " + z + ")";
    }
}
