package com.erul.industry;

import com.erul.industry.MegaLayout.Kind;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import gregtech.api.interfaces.IIconContainer;
import gregtech.api.interfaces.ITexture;
import gregtech.api.render.TextureFactory;
import net.minecraft.client.renderer.texture.TextureMap;
import net.minecraft.util.IIcon;
import net.minecraft.util.ResourceLocation;

/** Per-controller inserts. Keep the icon holders alive across atlas reloads, including GT's item cache. */
@SideOnly(Side.CLIENT)
final class MegaFaces {
    private static final MegaFaces[] FACES = new MegaFaces[Kind.values().length];
    static {
        for (Kind kind : Kind.values()) FACES[kind.ordinal()] = new MegaFaces();
    }

    private final Lens idle = new Lens(), active = new Lens(), light = new Lens();

    private static final class Lens implements IIconContainer {
        private IIcon icon;
        @Override public IIcon getIcon() { return icon; }
        @Override public IIcon getOverlayIcon() { return null; }
        @Override public ResourceLocation getTextureFile() { return TextureMap.field_110575_b; }
    }

    static void stitch(TextureMap map) {
        for (Kind kind : Kind.values()) {
            String path = Industry.ID + ":mega_front/" + kind.key;
            MegaFaces face = FACES[kind.ordinal()];
            face.idle.icon = map.func_94245_a(path);
            face.active.icon = map.func_94245_a(path + "_active");
            face.light.icon = map.func_94245_a(path + "_glow");
        }
    }

    static ITexture[] front(Kind kind, boolean working) {
        MegaFaces face = FACES[kind.ordinal()];
        if (!working) return new ITexture[] { PulseTile.casing, TextureFactory.of(face.idle) };
        return new ITexture[] { PulseTile.casing, TextureFactory.of(face.active),
            TextureFactory.builder().addIcon(face.light).glow().build() };
    }
}
