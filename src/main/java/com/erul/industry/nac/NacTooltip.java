package com.erul.industry.nac;

import cpw.mods.fml.common.eventhandler.EventPriority;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import java.util.List;
import com.gtnllib.config.GTNLLibConfig;
import com.gtnllib.text.TextEffects;
import net.minecraft.item.Item;
import net.minecraft.util.StatCollector;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.player.ItemTooltipEvent;

public final class NacTooltip {
    public static void register() {
        MinecraftForge.EVENT_BUS.register(new NacTooltip());
    }
    private static String local(String key) { return StatCollector.func_74838_a("erul.guide."+key); }
    @SubscribeEvent(priority=EventPriority.LOWEST)
    public void tooltip(ItemTooltipEvent event) {
        if (event.itemStack.func_77973_b()!=Item.func_150898_a(NacModule.block)) return;
        List<String> lines=event.toolTip;
        lines.add("§6◆ §f"+local(NacModule.ID));
        lines.add("§6▸ §f"+local(NacModule.ID+".help"));
        lines.add(credit());
    }

    private static final String SPONSOR="「厄-瑞寰宇联结重工复合体」";
    private static String credit() {
        String name=SPONSOR;
        try {
            if (GTNLLibConfig.enableTextEffects) name=Auric.NAME;
        } catch (LinkageError ignored) {
            // Older packs may lack GTNLLib's text API. Keep the plain gold line.
        }
        return "§6"+name+" §f"+local("sponsor")+"§r";
    }

    private static final class Auric {
        // Rim, body, glint, flash rim and flash glint. The shader animates a stable string.
        static final String NAME=TextEffects.apply(SPONSOR,TextEffects.BURNISHED_AURIC
            .withColors(0x80501C,0xFFE4A3,0xFFFFFA,0xAE863F,0xFFFFFF).withSpeed(1.3f));
    }
}
