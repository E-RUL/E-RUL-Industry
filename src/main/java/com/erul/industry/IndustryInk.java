package com.erul.industry;

import cpw.mods.fml.common.Loader;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import net.minecraft.util.ResourceLocation;

/** Color effects are client-only. The visible string is left to the vanilla font on older clients. */
@SideOnly(Side.CLIENT)
public enum IndustryInk {
    INDUSTRY(0, 0xe9bf81, 0xb47937, 0xfff8e6, '6'),
    WILDFIRE(1, 0xf88038, 0x9e2a18, 0xffe9a0, '6'),
    VOID(2, 0xad9bfa, 0x4c42a8, 0x91cefa, '9'),
    DEEP(3, 0xb1dbeb, 0x56748d, 0xf0fffa, 'b'),
    VEYR(4, 0xdc9d56, 0x775228, 0xffe487, '6'),
    DORN(4, 0x93cbcf, 0x315f76, 0xe3f6c0, 'b'),
    NYTH(4, 0xc595fc, 0x5a388e, 0xffc2dd, 'd'),
    MYR(4, 0x8ed6ee, 0x215b8a, 0x9cf0a5, '9'),
    HELION(4, 0xf2bebe, 0x674874, 0x8be0e6, 'd'),
    STELLAR(5, 0xe2d7ee, 0x463075, 0xdffbff, '5'),
    MEGA(6, 0xdceaf3, 0x6289b5, 0xffffff, 'b'),
    RESEARCH(7, 0xf8d795, 0xaf8037, 0xfffce7, '6'),
    ARCANA(8, 0xe5baef, 0x905aac, 0xffdc8d, 'd'),
    FAULT(9, 0xf39695, 0x8b2237, 0xffceaa, 'c');

    private final int mode, base, dark, shine;
    private final char color;
    private static boolean registered, broken;

    IndustryInk(int mode, int base, int dark, int shine, char color) {
        this.mode = mode;
        this.base = base;
        this.dark = dark;
        this.shine = shine;
        this.color = color;
    }
    static boolean panelEffects() {
        if (broken || !Loader.isModLoaded("gtnllib")) return false;
        try { return Lib.enabled(); }
        catch (LinkageError | RuntimeException unavailable) { return false; }
    }

    java.awt.Paint panelPaint(int x, int y, int w) {
        java.awt.Color start = new java.awt.Color(base);
        if (!panelEffects()) return start;
        return new java.awt.GradientPaint(x, y, start, x + Math.max(1, w * .58f), y, new java.awt.Color(shine), true);
    }

    private String id() { return Industry.ID + ":" + name().toLowerCase(java.util.Locale.ROOT); }

    void title(net.minecraftforge.event.entity.player.ItemTooltipEvent event) {
        if (event.toolTip.isEmpty() || event.entityPlayer == null || !net.minecraft.client.Minecraft.func_71410_x().func_152345_ab()
                || net.minecraft.client.Minecraft.func_71410_x().field_71462_r == null) return;
        String title = event.toolTip.get(0);
        String name = event.itemStack.func_82833_r();
        if (name.isEmpty() || name.indexOf('\n') >= 0 || name.indexOf('§') >= 0 || !title.contains(name)) return;
        event.toolTip.set(0, title.replace(name, format(name)));
    }

    public String format(String text) {
        if (!broken && Loader.isModLoaded("gtnllib") && net.minecraft.client.Minecraft.func_71410_x().func_152345_ab()) try {
            if (Lib.enabled()) {
                if (!registered) { Lib.register(); registered = true; }
                return Lib.format(this, text);
            }
        } catch (RuntimeException | LinkageError unavailable) {
            broken = true;
            org.apache.logging.log4j.LogManager.getLogger("erulindustry").debug("Text shader unavailable", unavailable);
        }
        return "§" + color + text + "§r";
    }

    private static final class Lib {
        static boolean enabled() {
            if (!com.gtnllib.config.GTNLLibConfig.enableTextEffects) return false;
            try { return org.lwjgl.opengl.GL11.glGetString(org.lwjgl.opengl.GL20.GL_SHADING_LANGUAGE_VERSION) != null; }
            catch (IllegalStateException noContext) { return false; }
        }
        static void register() {
            for (IndustryInk theme : values()) {
                ResourceLocation fragment = new ResourceLocation(Industry.ID, "shaders/text/ink.frag.glsl");
                com.gtnllib.client.text.TextEffectRegistry.register(theme.id(),
                    new com.gtnllib.client.text.effect.ShaderTextEffect(fragment, .3f, false,
                        theme.base, theme.dark, theme.shine, theme.mode << 16));
            }
        }
        static String format(IndustryInk theme, String text) {
            return com.gtnllib.text.TextEffects.apply(text,
                new com.gtnllib.text.TextEffectStyle(theme.id(), new it.unimi.dsi.fastutil.ints.IntArrayList(), 1f));
        }
    }
}
