package com.erul.industry;

import gregtech.api.interfaces.metatileentity.IMetaTileEntity;
import gregtech.api.metatileentity.implementations.MTEMultiBlockBase;
import gregtech.api.recipe.RecipeMap;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.nbt.NBTTagString;
import net.minecraft.util.StatCollector;

/** Adapters for optional browsers. Only the terminal view is translated. An icon or
 * a positive ranking never authorizes a write, which goes through JingweiUploadSlots. */
public final class JingweiRoutes {
    private static final String MAPS = "erulUploadMaps";
    private JingweiRoutes() {}

    public static boolean visible(boolean original, Object port, ItemStack plate) {
        if (!original || !(port instanceof Jingwei)) return original;
        Jingwei master = (Jingwei)port;
        if (plate == null) { master.network.validate(); return true; }
        // TT normally turns a duplicate into a blank pattern. Do not enter that path.
        return master.uploadSlots.accepts(plate,false);
    }

    public static void controllers(Object port, Set<Integer> ids) {
        if (port instanceof Jingwei) {
            JingweiNetwork network = ((Jingwei)port).network;
            network.validate();
            ids.addAll(network.machineIds());
        }
    }

    // TT already transmits the detached terminal icon. Include the actual allowed map
    // keys there so a controller's NEI catalyst list cannot expose unavailable modes.
    public static ItemStack display(ItemStack icon, Object port, ItemStack plate) {
        if (!(port instanceof Jingwei) || icon == null) return icon;
        Jingwei master = (Jingwei)port;
        if (plate == null) master.network.validate();
        JingweiPattern test = plate == null ? null : master.uploadSlots.probe(plate,false);
        PatternRoute exact = test == null ? null : test.options.get(test.binding);
        ItemStack copy = icon.func_77946_l();
        if (copy.func_77978_p() == null) copy.func_77982_d(new NBTTagCompound());
        NBTTagList maps = new NBTTagList();
        for (RecipeMap<?> map : master.network.controllers().keySet())
            if (exact == null || exact.map == map) maps.func_74742_a(new NBTTagString(map.unlocalizedName));
        copy.func_77978_p().func_74782_a(MAPS,maps);
        return copy;
    }

    public static Object categories(Map<Integer,String> labels, List<?> entries,
            Map<Integer,Set<String>> names, Map<Integer,Set<String>> keys) {
        for (Object entry : entries) try {
            ItemStack icon = (ItemStack)entry.getClass().getField("terminalDisplayRep").get(entry);
            if (icon == null || icon.func_77978_p() == null || !icon.func_77978_p().func_150297_b(MAPS,9)) continue;
            int index = entry.getClass().getField("groupIndex").getInt(entry);
            NBTTagList maps = icon.func_77978_p().func_150295_c(MAPS,8);
            Set<String> text = new LinkedHashSet<>(), terms = new LinkedHashSet<>(), ids = new LinkedHashSet<>();
            for (int i=0; i<maps.func_74745_c(); i++) {
                String id = maps.func_150307_f(i);
                RecipeMap<?> map = RecipeMap.ALL_RECIPE_MAPS.get(id);
                String title = StatCollector.func_74838_a(map == null ? id : MegaStages.title(map));
                ids.add(id);
                terms.add(title);
                terms.add(id);
                text.add(title.equals(id) ? id : title + " (" + id + ")");
            }
            labels.put(index,String.join("\n",text));
            if (names != null) names.put(index,terms);
            if (keys != null) keys.put(index,ids);
        } catch (ReflectiveOperationException changed) { break; }
        return labels;
    }

    public static Object discover(List<?> original, Object discovery, Object port) {
        if (!(port instanceof Jingwei)) return original;
        Jingwei master = (Jingwei)port;
        List<Object> routes = new ArrayList<>();
        if (!master.operational()) return routes;
        master.network.validate();
        try {
            Method add = discovery.getClass().getDeclaredMethod("addRoute",List.class,RecipeMap.class,
                ItemStack.class,IMetaTileEntity.class,IMetaTileEntity.class,boolean.class,boolean.class);
            add.setAccessible(true);
            for (Map.Entry<RecipeMap<?>, MTEMultiBlockBase> entry : master.network.controllers().entrySet())
                add.invoke(null,routes,entry.getKey(),null,master,entry.getValue(),false,false);
        } catch (ReflectiveOperationException changed) { routes.clear(); }
        return routes;
    }

    // Resolve optional types only when their own match routine is running.
    public static Object evaluate(Object original, Object port, Object context) {
        if (!(port instanceof Jingwei) || context == null) return original;
        Jingwei master = (Jingwei)port;
        try {
            Class<?> type = context.getClass();
            Class<?> match = Class.forName(type.getPackage().getName()+".MatchResult",false,type.getClassLoader());
            Class<?> level = Class.forName(match.getName()+"$Level",false,type.getClassLoader());
            ItemStack plate = (ItemStack)type.getField("pattern").get(context);
            JingweiPattern test = master.uploadSlots.probe(plate,false);
            PatternRoute route = test == null ? null : test.options.get(test.binding);
            if (route == null || !master.uploadSlots.accepts(plate,false)) {
                String issue = test == null ? "invalid" : route != null ? "duplicate" :
                    test.options.isEmpty() ? test.issue : "conflict";
                return match.getMethod("of",level,String.class).invoke(null,level.getField("INCOMPATIBLE").get(null),
                    "erulindustry.jingwei."+issue);
            }
            MTEMultiBlockBase controller = master.network.controller(route);
            ItemStack icon = controller == null ? master.getSelfRep() : controller.getStackForm(1);
            return match.getConstructor(level,String.class,ItemStack.class,String.class,ItemStack.class,
                String.class,boolean.class,String.class,String.class).newInstance(level.getField("EXACT").get(null),
                "",null,MegaStages.title(route.map),icon,route.key,false,route.map.unlocalizedName,route.key);
        } catch (ReflectiveOperationException changed) { return original; }
    }

    private static void set(Object score, String name, Object value) throws ReflectiveOperationException {
        Field field = score.getClass().getDeclaredField(name);
        field.setAccessible(true);
        field.set(score,value);
    }
    private static void requireRecipeMatch(Object score) throws ReflectiveOperationException {
        try {
            set(score,"requiresRecipeMatch",true);
        } catch (NoSuchFieldException before078) {
            set(score,"chamberPoolRestricted",true);
        }
    }

    public static Object score(Object score, Object port, RecipeMap<?> requested, ItemStack plate) {
        if (!(port instanceof Jingwei) || score == null) return score;
        Jingwei master = (Jingwei)port;
        JingweiPattern test = master.uploadSlots.probe(plate,false);
        PatternRoute route = test == null ? null : test.options.get(test.binding);
        boolean match = route != null && (requested == null || requested == route.map)
            && master.uploadSlots.accepts(plate,false);
        try {
            Class<?> type = score.getClass();
            int keep = type.getField("HAS_SAME_OUTPUT").getInt(null);
            int flags = (int)type.getMethod("getFlags").invoke(score) & keep;
            if (match) flags |= type.getField("RECIPE_MATCH").getInt(null) | type.getField("SETUP_FITS").getInt(null);
            requireRecipeMatch(score);
            set(score,"machineSeen",true);
            set(score,"feedsUnformedMultiblock",false);
            set(score,"matchedMap",match ? route.map : null);
            set(score,"flags",flags);
            set(score,"reason",match ? "" : StatCollector.func_74838_a("erulindustry.jingwei." +
                (test == null ? "invalid" : test.options.isEmpty() ? test.issue : route == null ? "conflict" : "unmatched")));
            if (match) {
                MTEMultiBlockBase machine = master.network.controller(route);
                if (machine != null) {
                    set(score,"primaryMachine",machine.getBaseMetaTileEntity());
                    set(score,"icon",machine.getStackForm(1));
                }
            } else set(score,"freeSlots",0);
        } catch (ReflectiveOperationException changed) { /* Commit still requires an exact match. */ }
        return score;
    }
}
