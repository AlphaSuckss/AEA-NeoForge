package dev.alphasucks.aea.backpack;

import com.mojang.serialization.MapCodec;
import dev.alphasucks.aea.transfer.BackpackSelector;
import dev.overgrown.apoli.action.ActionType;
import dev.overgrown.apoli.action.builtin.entity.InventoryAction;
import dev.overgrown.apoli.action.builtin.entity.InventoryHelper;
import dev.overgrown.apoli.condition.ConditionType;
import dev.overgrown.apoli.condition.builtin.entity.InventoryCondition;
import dev.overgrown.apoli.condition.context.EntityCtx;
import dev.overgrown.apoli.condition.context.ItemCtx;
import dev.overgrown.apoli.data.InventoryType;
import dev.overgrown.apoli.data.ProcessMode;
import dev.overgrown.apoli.power.builtin.InventoryPower;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.Optional;

/**
 * aea:inventory and aea:inventory_action: Apoli's, with "backpack" as an inventory type and a "backpack" field saying
 * which ones (default "all"). Slot fields only apply to the player's inventory and powers.
 */
final class BackpackInventoryTypes {
    private BackpackInventoryTypes() {}

    static final class Condition implements ConditionType<EntityCtx, WithBackpackType.Parsed<InventoryCondition.Cfg>> {
        private final MapCodec<WithBackpackType.Parsed<InventoryCondition.Cfg>> codec;

        Condition(InventoryCondition apoli) {
            this.codec = new WithBackpackType<>(apoli.codec(), "inventory_types", true, BackpackSelector.ALL_BACKPACKS);
        }

        @Override
        public MapCodec<WithBackpackType.Parsed<InventoryCondition.Cfg>> codec() {
            return codec;
        }

        @Override
        public boolean test(WithBackpackType.Parsed<InventoryCondition.Cfg> parsed, EntityCtx ctx) {
            LivingEntity entity = ctx.living();
            if (entity == null) return false;
            InventoryCondition.Cfg cfg = parsed.base();
            int count = 0;
            if (parsed.has("inventory")) {
                count += entity instanceof Player player
                    ? InventoryHelper.walk(player.getInventory(), player, cfg.itemCondition(), cfg.slot(), cfg.slots(), cfg.processMode(), 0, (i, s) -> {})
                    : InventoryHelper.walkEntity(entity, cfg.itemCondition(), cfg.slot(), cfg.slots(), cfg.processMode(), 0, false, (a, s) -> {});
            }
            if (parsed.has("power") && cfg.power().isPresent()) {
                SimpleContainer container = InventoryPower.openContainer(entity, cfg.power().get());
                if (container != null) {
                    count += InventoryHelper.walk(container, entity, cfg.itemCondition(), cfg.slot(), cfg.slots(), cfg.processMode(), 0, (i, s) -> {});
                }
            }
            if (parsed.has("backpack")) {
                for (Packs.Found found : Packs.select(entity, parsed.backpack())) {
                    var wrapper = Packs.existing(found.stack());
                    if (wrapper.isEmpty()) continue;
                    var handler = wrapper.get().getInventoryHandler();
                    for (int i = 0; i < handler.getSlots(); i++) {
                        ItemStack in = handler.getStackInSlot(i);
                        if (in.isEmpty() || cfg.itemCondition().isPresent() && !cfg.itemCondition().get().test(new ItemCtx(in, entity.level(), entity))) continue;
                        count += cfg.processMode() == ProcessMode.ITEMS ? in.getCount() : 1;
                        if (count < 0) count = Integer.MAX_VALUE;
                    }
                }
            }
            return cfg.comparison().compare(count, cfg.compareTo());
        }
    }

    static final class Action implements ActionType<EntityCtx, WithBackpackType.Parsed<InventoryAction.Cfg>> {
        private final InventoryAction apoli;
        private final MapCodec<WithBackpackType.Parsed<InventoryAction.Cfg>> codec;

        Action(InventoryAction apoli) {
            this.apoli = apoli;
            this.codec = new WithBackpackType<>(apoli.codec(), "inventory_type", false, BackpackSelector.ALL_BACKPACKS);
        }

        @Override
        public MapCodec<WithBackpackType.Parsed<InventoryAction.Cfg>> codec() {
            return codec;
        }

        @Override
        public void run(WithBackpackType.Parsed<InventoryAction.Cfg> parsed, EntityCtx ctx) {
            InventoryAction.Cfg cfg = parsed.base();
            if (!parsed.has("backpack")) {
                apoli.run(parsed.has("power") ? with(cfg, InventoryType.POWER) : cfg, ctx);
                return;
            }
            LivingEntity entity = ctx.living();
            if (entity == null || entity.level().isClientSide()) return;
            cfg.entityAction().ifPresent(a -> a.run(ctx));
            ProcessMode mode = cfg.operation() == InventoryAction.Operation.MODIFY ? cfg.processMode() : ProcessMode.STACKS;
            for (Packs.Found found : Packs.select(entity, parsed.backpack())) {
                PackContainer pack = new PackContainer(Packs.wrapper(found.stack()).getInventoryHandler());
                walk(pack, cfg, mode, entity, (idx, stack) -> visit(cfg, pack, idx, stack, entity, ctx));
                pack.commit();
            }
        }

        /** Apoli's walk, except one slot is never visited more than {@link #MAX_PER_SLOT} times: backpack slots can hold billions. */
        private static void walk(PackContainer pack, InventoryAction.Cfg cfg, ProcessMode mode, LivingEntity entity,
                                 java.util.function.BiConsumer<Integer, ItemStack> visitor) {
            boolean empty = cfg.operation() == InventoryAction.Operation.REPLACE;
            int visited = 0;
            for (int idx = 0; idx < pack.getContainerSize(); idx++) {
                if (cfg.limit() > 0 && visited >= cfg.limit()) return;
                ItemStack stack = pack.getItem(idx);
                if (stack.isEmpty() && !empty) continue;
                if (cfg.itemCondition().isPresent() && !cfg.itemCondition().get().test(new ItemCtx(stack, entity.level(), entity))) continue;
                int times = mode == ProcessMode.ITEMS ? Math.min(stack.getCount(), MAX_PER_SLOT) : 1;
                for (int j = 0; j < times; j++) {
                    visitor.accept(idx, stack);
                    if (cfg.limit() > 0 && ++visited >= cfg.limit()) return;
                }
            }
        }

        private static final int MAX_PER_SLOT = 1024;

        private static void visit(InventoryAction.Cfg cfg, PackContainer pack, int idx, ItemStack stack, LivingEntity entity, EntityCtx ctx) {
            switch (cfg.operation()) {
                case MODIFY -> {
                    cfg.itemAction().ifPresent(a -> a.run(new ItemCtx(stack, ctx.level(), entity)));
                    pack.touch(idx);
                }
                case REPLACE -> {
                    if (cfg.stack().isEmpty()) return;
                    ItemStack replacement = cfg.stack().get().stack().copy();
                    if (cfg.mergeNbt() && replacement.getItem() != Items.AIR) replacement.applyComponents(stack.getComponentsPatch());
                    pack.setItem(idx, replacement);
                    cfg.itemAction().ifPresent(a -> a.run(new ItemCtx(replacement, ctx.level(), entity)));
                    pack.touch(idx);
                }
                case DROP -> {
                    int drop = Math.min(cfg.amount().orElse(stack.getCount()), stack.getCount());
                    ItemStack split = pack.removeItem(idx, drop);
                    cfg.itemAction().ifPresent(a -> a.run(new ItemCtx(split, ctx.level(), entity)));
                    if (entity instanceof Player player) player.drop(split, cfg.throwRandomly(), cfg.retainOwnership());
                    else entity.spawnAtLocation(split);
                }
            }
        }

        private static InventoryAction.Cfg with(InventoryAction.Cfg c, InventoryType type) {
            return new InventoryAction.Cfg(c.operation(), type, c.entityAction(), c.itemCondition(), c.slot(), c.slots(), c.power(),
                c.processMode(), c.limit(), c.itemAction(), c.stack(), c.mergeNbt(), c.throwRandomly(), c.retainOwnership(), c.amount());
        }
    }
}
