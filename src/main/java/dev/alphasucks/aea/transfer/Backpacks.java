package dev.alphasucks.aea.transfer;

import net.minecraft.world.entity.LivingEntity;

import java.util.List;

/** The bridge to Sophisticated Backpacks. Without the mod there are no backpacks, and backpack locations are empty. */
public final class Backpacks {
    private Backpacks() {}

    public interface Hook {
        List<ItemStore> stores(LivingEntity entity, BackpackSelector selector);
    }

    private static Hook hook;

    public static void install(Hook h) {
        hook = h;
    }

    public static boolean present() {
        return hook != null;
    }

    public static List<ItemStore> stores(LivingEntity entity, BackpackSelector selector) {
        return hook == null ? List.of() : hook.stores(entity, selector);
    }
}
