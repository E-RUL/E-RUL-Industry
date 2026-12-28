package com.erul.industry;

import static com.erul.industry.MagnetBlocks.*;
import static com.gtnewhorizon.structurelib.structure.StructureUtility.*;
import static gregtech.api.enums.HatchElement.*;
import static gregtech.api.util.GTStructureUtility.buildHatchAdder;
import static java.lang.Math.*;
import com.gtnewhorizon.structurelib.structure.IStructureDefinition;
import com.gtnewhorizon.structurelib.structure.StructureDefinition;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.block.Block;
import org.apache.commons.lang3.tuple.Pair;

final class MagnetShape {
    static final IStructureDefinition<MagnetGenerator> STRUCTURE = build();

    private static List<Pair<Block, Integer>> tiers(int start, int count) {
        List<Pair<Block, Integer>> parts = new ArrayList<>();
        for (int i = 0; i < 6; i++) parts.add(Pair.of(BLOCK, start + i * count / 6));
        return parts;
    }
    private static IStructureDefinition<MagnetGenerator> build() {
        return StructureDefinition.<MagnetGenerator>builder().addShape("main", layers())
            .addElement('A', buildHatchAdder(MagnetGenerator.class).atLeast(InputHatch, InputBus, ExoticDynamo.or(Dynamo))
                .casingIndex(skin).hint(1).buildAndChain(BLOCK, 0))
            .addElement('S', ofBlock(BLOCK, 1)).addElement('P', ofBlock(BLOCK, 2))
            .addElement('C', ofBlocksTiered((b, m) -> b == BLOCK && m >= 3 && m <= 5 ? m - 2 : null,
                tiers(3, 3), 0, (g, tier) -> g.coil = tier, g -> g.coil))
            .addElement('K', ofBlocksTiered((b, m) -> b == BLOCK && m >= 6 && m <= 11 ? m - 5 : null,
                tiers(6, 6), 0, (g, tier) -> g.core = tier, g -> g.core)).build();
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
            double radius = 5.5 + .5 * (z - 50);
            if (abs(r - radius) <= 1 && (rib < .85 || z % 3 != 1 || z == 63)) {
                if (z == 63 || z % 3 == 2) return 'S';
                return r < radius ? 'P' : 'A';
            }
        }
        return ' ';
    }
}
