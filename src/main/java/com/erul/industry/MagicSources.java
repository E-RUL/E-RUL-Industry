package com.erul.industry;

import WayofTime.alchemicalWizardry.api.items.interfaces.IBloodOrb;
import WayofTime.alchemicalWizardry.api.soulNetwork.LifeEssenceNetwork;
import WayofTime.alchemicalWizardry.api.soulNetwork.SoulNetworkHandler;
import com.emoniph.witchery.blocks.BlockAltar.TileEntityAltar;
import com.emoniph.witchery.util.Coord;
import cpw.mods.fml.common.FMLCommonHandler;
import gregtech.api.interfaces.tileentity.IGregTechTileEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.server.MinecraftServer;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.world.World;
import thaumcraft.api.aspects.Aspect;
import thaumcraft.api.visnet.VisNetHandler;
import thaumcraft.common.tiles.TileJarFillable;
import vazkii.botania.common.block.tile.mana.TilePool;

/** The optional APIs occur only in the corresponding nested class, loaded behind a mod check. */
final class MagicSources {
    static final class Arcane {
        static void fill(MagicHatch hatch, IGregTechTileEntity base, TileEntity front) {
            if (front instanceof TileJarFillable) {
                TileJarFillable jar = (TileJarFillable) front;
                if (jar.aspect != null && jar.amount > 0) {
                    String key = MagicCost.ESSENCE + jar.aspect.getTag();
                    int before = jar.amount;
                    int n = Math.min(before, hatch.room(key));
                    if (n > 0 && jar.takeFromContainer(jar.aspect, n)) {
                        hatch.deposit(key, Math.min(n, before - jar.amount));
                    }
                }
            }
            for (Aspect aspect : Aspect.getPrimalAspects()) {
                String key = MagicCost.VIS + aspect.getTag();
                int want = Math.min(100, hatch.room(key));
                if (want > 0) {
                    int amount = VisNetHandler.drainVis(base.getWorld(), base.getXCoord(), base.getYCoord(),
                        base.getZCoord(), aspect, want);
                    hatch.deposit(key, Math.min(want, amount));
                }
            }
        }
    }

    static final class Pool {
        static ItemStack flower() {
            return vazkii.botania.common.item.block.ItemBlockSpecialFlower.ofType("asgardandelion");
        }

        static void fill(MagicHatch hatch, TileEntity front) {
            if (!(front instanceof TilePool)) return;
            TilePool pool = (TilePool) front;
            int before = pool.getCurrentMana();
            int n = Math.min(Math.min(1000000, before), hatch.room(MagicCost.MANA));
            if (n <= 0) return;
            // The pack's survival-crafted everlasting pool is a genuine infinite source (meta 1).
            pool.recieveMana(-n);
            int paid = pool.func_145832_p() == 1 ? n : Math.min(n, before - pool.getCurrentMana());
            if (paid > 0) {
                pool.func_70296_d();
                hatch.deposit(MagicCost.MANA, paid);
            }
        }
    }

    static final class Coven {
        static void fill(MagicHatch hatch, TileEntity front) {
            if (!(front instanceof TileEntityAltar) || !((TileEntityAltar) front).isValid()) return;
            int room = hatch.room(MagicCost.ALTAR);
            if (room <= 0) return;
            // Any of the six altar blocks may touch the hatch. Resolve its real core without loading chunks.
            NBTTagCompound tag = new NBTTagCompound();
            front.func_145841_b(tag);
            Coord pos = Coord.createFrom(tag, "Core");
            World world = ((TileEntityAltar) front).getWorld();
            if (pos == null || !world.func_72899_e(pos.x, pos.y, pos.z)) return;
            TileEntity tile = pos.getBlockTileEntity(world);
            if (!(tile instanceof TileEntityAltar) || tile.func_145837_r()) return;
            TileEntityAltar altar = (TileEntityAltar) tile;
            NBTTagCompound core = new NBTTagCompound();
            altar.func_145841_b(core);
            if (!core.func_74764_b("Power")) return;
            float before = altar.getCurrentPower();
            int n = Math.min(65536, Math.min(room, (int) before));
            if (n > 0 && altar.consumePower(n)) {
                int paid = Math.min(n, Math.round(before - altar.getCurrentPower()));
                altar.func_70296_d();
                hatch.deposit(MagicCost.ALTAR, paid);
            }
        }
    }

    static final class Soul implements MagicLedger.Account {
        private final String owner;
        private final LifeEssenceNetwork network;

        static int tier(ItemStack stack) {
            if (stack == null || stack.field_77994_a != 1 || !(stack.func_77973_b() instanceof IBloodOrb)
                    || stack.func_77978_p() == null || stack.func_77978_p().func_74764_b("tenkeitechCatalystMarker")
                    || stack.func_77978_p().func_74764_b("erulJingweiCatalystMarker")
                    || SoulNetworkHandler.getOwnerName(stack).trim().isEmpty()) return 0;
            return ((IBloodOrb) stack.func_77973_b()).getOrbLevel();
        }

        Soul(ItemStack orb) {
            owner = SoulNetworkHandler.getOwnerName(orb);
            MinecraftServer server = FMLCommonHandler.instance().getMinecraftServerInstance();
            World world = server == null || server.field_71305_c.length == 0 ? null : server.field_71305_c[0];
            // Same backing data as syphonFromNetwork. Preview must not create a missing network.
            network = world == null ? null : (LifeEssenceNetwork) world.func_72943_a(LifeEssenceNetwork.class, owner);
        }

        void offer(MagicLedger ledger) {
            if (network != null) ledger.offer(MagicCost.LP, network, this);
        }

        @Override public int balance() { return network == null ? 0 : network.currentEssence; }
        @Override public boolean take(int amount) {
            return amount > 0 && balance() >= amount && SoulNetworkHandler.syphonFromNetwork(owner, amount) == amount;
        }
        @Override public void refund(int amount) {
            // Add only our debit. Replacing an old snapshot would undo other tickets on the same network.
            network.currentEssence = Math.addExact(network.currentEssence, amount);
            network.func_76185_a();
        }
    }
}
