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
        net.minecraft.item.ItemStack stack=event.itemStack;
        Item item=stack.func_77973_b();
        if(item==null)return;
        int id=stack.func_77960_j();
        boolean gt=item==Item.func_150898_a(gregtech.api.GregTechAPI.sBlockMachines);
        if(gt){
            gregtech.api.interfaces.metatileentity.IMetaTileEntity[] registry=gregtech.api.GregTechAPI.METATILEENTITIES;
            if(id<0 || id>=registry.length || registry[id]==null ||
               !registry[id].getClass().getName().startsWith("com.erul.industry."))return;
        }else if(!String.valueOf(Item.field_150901_e.func_148750_c(item)).startsWith("erulindustry:"))return;
        List<String> lines=event.toolTip;
        for(String line:lines)if(line.contains(SPONSOR))return;
        if((gt && id==31897)||item==Item.func_150898_a(NacModule.block)){
            if (net.minecraft.client.gui.GuiScreen.func_146272_n()) {
                lines.add("§6◆ §f"+local(NacModule.ID));
                lines.add("§6▸ §f"+local(NacModule.ID+".help"));
            } else lines.add("自动分配 NAC 生产订单并回收产物。§7 [Shift] 搭建");
        }
        if(!gt && item==Item.func_150898_a(NacModule.block))
            lines.add("§7无标签时潜行对空右键换成分配模块主机");
        lines.add(credit());
    }

    private static final String SPONSOR="「厄瑞重工」";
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
