package com.erul.industry;

import gregtech.api.logic.ProcessingLogic;
import gregtech.api.metatileentity.implementations.MTEMultiBlockBase;
import gregtech.api.recipe.RecipeMap;
import gregtech.api.recipe.check.SingleRecipeCheck;
import gregtech.api.util.GTRecipe;
import gregtech.api.util.GTUtility;
import gregtech.common.tileentities.machines.multi.nanochip.MTENanochipAssemblyComplex;
import java.lang.reflect.Method;
import java.util.*;
import net.minecraft.item.ItemStack;

/** One controller's routable pools. A NEI catalogue alone is never a routing contract. */
final class JingweiPools {
    static final int DENIED = -2, DIRECT = -1;
    private static final RecipeMap<?>[] NONE = new RecipeMap<?>[0];
    private static final JingweiPools CLOSED = new JingweiPools(NONE, null, null);
    final RecipeMap<?>[] maps;
    private final int[] circuits;
    private final SingleRecipeCheck lock;

    private JingweiPools(RecipeMap<?>[] maps, int[] circuits, SingleRecipeCheck lock) {
        this.maps = maps;
        this.circuits = circuits;
        this.lock = lock;
    }

    boolean same(JingweiPools other) {
        return other != null && lock == other.lock && Arrays.equals(maps, other.maps)
            && Arrays.equals(circuits, other.circuits);
    }

    // Resolve methods once per class, never cache a tile, recipe table or mode globally.
    private static final class Selector {
        final Method circuit, index, table, mode, resize;
        Selector(Class<?> type) {
            circuit = method(type, "getCircuit", ItemStack[].class);
            index = method(type, "getCircuitID", ItemStack.class);
            table = method(type, "getRecipeMap", int.class);
            mode = method(type, "getModeFromCircuit", ItemStack[].class);
            resize = method(type, "applyBatchOutputSize");
        }
        private static Method method(Class<?> type, String name, Class<?>... parameters) {
            for (Class<?> c = type; c != null && c != MTEMultiBlockBase.class; c = c.getSuperclass()) {
                try {
                    Method method = c.getDeclaredMethod(name, parameters);
                    method.setAccessible(true);
                    return method;
                } catch (NoSuchMethodException absent) { /* inherited */ }
            }
            return null;
        }
        boolean indexed() {
            return circuit != null && index != null && table != null && circuit.getReturnType() == ItemStack.class
                && index.getReturnType() == int.class && table.getReturnType() == RecipeMap.class;
        }
        boolean byMode() { return mode != null && mode.getReturnType() == int.class; }

        RecipeMap<?> select(MTEMultiBlockBase host, ItemStack[] inputs, List<RecipeMap<?>> choices)
                throws ReflectiveOperationException {
            if (indexed()) {
                Object selected = circuit.invoke(host, (Object)inputs);
                if (selected == null) return null;
                int id = (Integer)index.invoke(host, selected);
                return id < 0 ? null : (RecipeMap<?>)table.invoke(host, id);
            }
            int id = (Integer)mode.invoke(host, (Object)inputs);
            return id < 0 || id >= choices.size() ? null : choices.get(id);
        }
    }
    private static final ClassValue<Selector> SELECTORS = new ClassValue<Selector>() {
        @Override protected Selector computeValue(Class<?> type) { return new Selector(type); }
    };

    static JingweiPools read(MTEMultiBlockBase host) {
        if (host instanceof MTENanochipAssemblyComplex) return CLOSED;
        try {
            SingleRecipeCheck check = host.isRecipeLockingEnabled() ? host.getSingleRecipeCheck() : null;
            ProcessingLogic logic = host instanceof JingweiNative.Host ? ((JingweiNative.Host)host).erul$logic() : null;
            if (host instanceof JingweiNative.Cross) {
                if (!(logic instanceof JingweiNative.CrossProcessor) || !(logic instanceof JingweiNative.Deferred))
                    return CLOSED;
                Map<RecipeMap<?>, Integer> choices = new LinkedHashMap<>();
                for (RecipeMap<?> map : host.getAvailableRecipeMaps())
                    if (map != null && RecipeMap.ALL_RECIPE_MAPS.get(map.unlocalizedName) == map
                            && (check == null || check.getRecipeMap() == map)) choices.put(map, DIRECT);
                return new JingweiPools(choices.keySet().toArray(NONE), null, check);
            }
            RecipeMap<?> current = host.getRecipeMap();
            if (current != null) return check != null && check.getRecipeMap() != current ? CLOSED
                : new JingweiPools(new RecipeMap<?>[]{current}, null, check);

            // A null current table is common for input-selected machines. Query the native
            // selector for this mode only. Never call nextMachineMode/setMachineMode here.
            Selector api = SELECTORS.get(host.getClass());
            if (!api.indexed() && !api.byMode() || !(logic instanceof JingweiNative.Processor)) return CLOSED;
            if (api.indexed() && !(logic instanceof JingweiNative.Independent)) return CLOSED;
            // Some batch modes replace every declared output with INT_MAX after process().
            if (api.resize != null && host.isBatchModeEnabled()) return CLOSED;
            List<RecipeMap<?>> available = api.indexed() ? Collections.emptyList()
                : new ArrayList<>(host.getAvailableRecipeMaps());
            Map<RecipeMap<?>, Integer> choices = new LinkedHashMap<>();
            for (int n = 20; n <= 22; n++) {
                RecipeMap<?> map = api.select(host, new ItemStack[]{GTUtility.getIntegratedCircuit(n)}, available);
                if (map != null && (check == null || check.getRecipeMap() == map)) choices.putIfAbsent(map, n);
            }
            return new JingweiPools(choices.keySet().toArray(NONE),
                choices.values().stream().mapToInt(Integer::intValue).toArray(), check);
        } catch (ReflectiveOperationException | RuntimeException | LinkageError incompatible) {
            return CLOSED;
        }
    }

    int selector(RecipeMap<?> map) {
        for (int i = 0; i < maps.length; i++) if (maps[i] == map) return circuits == null ? DIRECT : circuits[i];
        return DENIED;
    }

    int permit(PatternRoute route) {
        int n = selector(route.map);
        if (n == DENIED || lock != null && lock.getRecipe() != route.recipe) return DENIED;
        if (route.selector >= 0 && n != route.selector) return DENIED;
        if (n >= 0) {
            for (ItemStack[] part : new ItemStack[][]{route.items, route.supplyItems, route.tools})
                for (ItemStack stack : part) {
                    int actual = routingNumber(stack);
                    if (actual >= 0 && actual != n) return DENIED;
                }
        }
        return n;
    }

    static int routingNumber(ItemStack stack) {
        int n = stack.func_77960_j();
        return n >= 20 && n <= 22 && stack.func_77973_b() == GTUtility.getIntegratedCircuit(0).func_77973_b()
            && stack.func_77978_p() == null ? n : DENIED;
    }
}
