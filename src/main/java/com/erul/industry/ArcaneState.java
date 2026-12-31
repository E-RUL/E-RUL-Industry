package com.erul.industry;

/** Wire bits are independent of optional providers, display order and recipe-map indices. */
final class ArcaneState {
    static final int FORMED = 1 << 21;
    static final int PROCESSES = FORMED - 1;

    private ArcaneState() {}

    static int process(String table) {
        if (table == null) return 0;
        switch (table) {
            case "erulindustry.recipe.magic.thaum_arcane": return 1;
            case "erulindustry.recipe.magic.thaum_crucible": return 1 << 1;
            case "erulindustry.recipe.magic.thaum_infusion": return 1 << 2;
            case "erulindustry.recipe.magic.thaum_smelting": return 1 << 3;
            case "erulindustry.recipe.magic.blood_altar": return 1 << 4;
            case "erulindustry.recipe.magic.blood_alchemy": return 1 << 5;
            case "erulindustry.recipe.magic.blood_binding": return 1 << 6;
            case "erulindustry.recipe.magic.botany_infusion": return 1 << 7;
            case "erulindustry.recipe.magic.botany_alchemy": return 1 << 8;
            case "erulindustry.recipe.magic.botany_conjuration": return 1 << 9;
            case "erulindustry.recipe.magic.botany_petals": return 1 << 10;
            case "erulindustry.recipe.magic.botany_runes": return 1 << 11;
            case "erulindustry.recipe.magic.botany_terra": return 1 << 12;
            case "erulindustry.recipe.magic.botany_elven": return 1 << 13;
            case "erulindustry.recipe.magic.botany_daisy": return 1 << 14;
            case "erulindustry.recipe.magic.botany_brew": return 1 << 15;
            case "erulindustry.recipe.magic.witch_distillery": return 1 << 16;
            case "erulindustry.recipe.magic.witch_spinning": return 1 << 17;
            case "erulindustry.recipe.magic.witch_kettle": return 1 << 18;
            case "erulindustry.recipe.magic.witch_cauldron": return 1 << 19;
            case "erulindustry.recipe.magic.witch_oven": return 1 << 20;
            default: return 0;
        }
    }
}
