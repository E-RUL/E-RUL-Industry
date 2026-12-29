package com.erul.industry;

import static com.erul.industry.MagnetBlocks.*;
import static com.gtnewhorizon.structurelib.structure.StructureUtility.*;
import static gregtech.api.enums.HatchElement.*;
import static gregtech.api.util.GTStructureUtility.buildHatchAdder;
import static java.lang.Math.*;
import com.gtnewhorizon.structurelib.structure.IStructureDefinition;
import com.gtnewhorizon.structurelib.structure.StructureDefinition;
import com.gtnewhorizon.structurelib.StructureLibAPI;
import static com.gtnewhorizon.structurelib.alignment.constructable.ChannelDataAccessor.*;
import net.minecraft.item.ItemStack;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.block.Block;
import org.apache.commons.lang3.tuple.Pair;

final class MagnetShape {
    static final int[][] PORTS = {{10,0},{5,9},{-5,9},{-10,0},{-5,-9},{5,-9}};
    static final String CORE = "erulcore", COIL = "erulcoil", RETURN = "erulrecovery";
    static final IStructureDefinition<MagnetGenerator> STRUCTURE = build();

    private static List<Pair<Block, Integer>> tiers(String name, MagnetBlocks block, int start, int count) {
        StructureLibAPI.registerChannelDescription(name, Industry.ID, "erulindustry.channel." + name);
        List<Pair<Block, Integer>> parts = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            parts.add(Pair.of(block, start + i));
            StructureLibAPI.registerChannelItem(name, Industry.ID, i + 1, new ItemStack(block, 1, start + i));
        }
        return parts;
    }
    static ItemStack settings(ItemStack trigger) {
        ItemStack s = trigger.func_77946_l();
        int level = max(1, min(6, s.field_77994_a));
        if (!hasSubChannel(s, CORE)) setChannelData(s, CORE, level);
        if (!hasSubChannel(s, COIL)) setChannelData(s, COIL, (level + 1) / 2);
        if (!hasSubChannel(s, RETURN)) setChannelData(s, RETURN, max(1, level - 1));
        return s;
    }
    private static IStructureDefinition<MagnetGenerator> build() {
        return StructureDefinition.<MagnetGenerator>builder().addShape("main", layers())
            .addChannel(CORE, 1, 6).addChannel(COIL, 1, 3).addChannel(RETURN, 1, 5)
            .addElement('A', IndustryController.previewCasing(buildHatchAdder(MagnetGenerator.class)
                .atLeast(InputHatch, InputBus, ExoticDynamo.or(Dynamo)))
                .casingIndex(skin).hint(1).hint(() -> "流体输入仓、输入总线、一只动力仓").buildAndChain(BLOCK, 0))
            .addElement('S', ofBlock(BLOCK, 1)).addElement('P', ofBlock(BLOCK, 2))
            .addElement('C', withChannel(COIL, ofBlocksTiered((b, m) -> b == BLOCK && m >= 3 && m <= 5 ? m - 2 : null,
                tiers(COIL, BLOCK, 3, 3), 0, (g, tier) -> g.coil = tier, g -> g.coil)))
            .addElement('R', withChannel(RETURN, ofBlocksTiered((b, m) -> b == RECOVERY && m < 5 ? m + 1 : null,
                tiers(RETURN, RECOVERY, 0, 5), 0, (g, tier) -> g.recovery += tier, g -> 0)))
            .addElement('K', withChannel(CORE, ofBlocksTiered((b, m) -> b == BLOCK && m >= 6 && m <= 11 ? m - 5 : null,
                tiers(CORE, BLOCK, 6, 6), 0, (g, tier) -> g.core = tier, g -> g.core))).build();
    }

    static String[][] layers() {
        String[][] layers = new String[64][25];
        for (int z = 0; z < 64; z++) for (int y = -12; y <= 12; y++) {
            StringBuilder row = new StringBuilder();
            for (int x = -12; x <= 12; x++) row.append(cell(x, y, z));
            layers[z][12 - y] = row.toString();
        }
        return layers;
    }

    private static char cell(int x, int y, int z) {
        double r = hypot(x, y), a = atan2(y, x);
        double rib = abs(sin(3 * a)) * r / 3;
        if (z == 0 && x == 0 && y == 0) return '~';
        if (z == 0 && x == 0 && y == 1) return 'K';
        if (z <= 2 && r <= 4.5) return r > 3.6 ? 'S' : 'A';
        if (z < 20) {
            double shell = hypot(r, z - 10);
            if (z >= 8 && z <= 12 && r >= 6 && r < 12.5 && rib < 1.65)
                return r < 7.5 ? 'P' : z == 10 ? 'S' : 'A';
            if (shell >= 9 && shell <= 10.6 && (z < 6 || rib < 1.25 || z >= 15 || z == 10))
                return rib < .55 || z == 5 || z == 15 ? 'S' : 'A';
            if (z >= 16 && abs(r - (24 - z)) < 1) return z == 18 ? 'P' : 'S';
        } else if (z < 50) {
            int section = (z - 20) % 5;
            if (section < 2 && r >= 4.5 && r < 7.3) {
                if (r < 5.8) return 'C';
                return section == 0 && rib > .8 ? 'S' : 'A';
            }
            if (rib < .7 && r >= 6 && r < 7.5 && abs(x) > 1) return 'A';
        } else {
            if (z == 61) for (int[] port : PORTS) if (x == port[0] && y == port[1]) return 'R';
            double radius = 5.5 + .5 * (z - 50);
            if (abs(r - radius) <= 1 && (rib < .85 || z % 3 != 1 || z == 63)) {
                if (z == 63 || z % 3 == 2) return 'S';
                return r < radius ? 'P' : 'A';
            }
        }
        return ' ';
    }
}
