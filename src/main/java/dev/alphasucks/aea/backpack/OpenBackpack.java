package dev.alphasucks.aea.backpack;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.alphasucks.aea.transfer.BackpackSelector;
import dev.overgrown.apoli.action.ActionType;
import dev.overgrown.apoli.condition.context.BiEntityCtx;
import dev.overgrown.apoli.condition.context.EntityCtx;
import dev.overgrown.apoli.power.PowerContainer;
import dev.overgrown.apoli.power.PowerContainerImpl;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.p3pp3rf1y.sophisticatedbackpacks.common.gui.BackpackContainer;
import net.p3pp3rf1y.sophisticatedbackpacks.common.gui.BackpackContext;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.WeakHashMap;

/**
 * aea:open_backpack. As an entity action the player opens one of their own backpacks; as a bi-entity action the actor
 * opens the target player's, whatever the mod's settings for opening other players' backpacks say. With "read_only"
 * nothing can be taken out, put in or changed. "max_distance" closes another player's backpack once they're further away.
 */
public final class OpenBackpack {
    private OpenBackpack() {}

    private static final Map<AbstractContainerMenu, Boolean> READ_ONLY = Collections.synchronizedMap(new WeakHashMap<>());

    public static boolean readOnly(AbstractContainerMenu menu) {
        return !READ_ONLY.isEmpty() && READ_ONLY.containsKey(menu);
    }

    public record Self(BackpackSelector backpack, boolean readOnly) {}

    public record Other(BackpackSelector backpack, boolean readOnly, Optional<Double> maxDistance) {}

    static final class SelfAction implements ActionType<EntityCtx, Self> {
        @Override
        public MapCodec<Self> codec() {
            return RecordCodecBuilder.mapCodec(i -> i.group(
                BackpackSelector.CODEC.optionalFieldOf("backpack", BackpackSelector.ANY).forGetter(Self::backpack),
                Codec.BOOL.optionalFieldOf("read_only", false).forGetter(Self::readOnly)
            ).apply(i, Self::new));
        }

        @Override
        public void run(Self cfg, EntityCtx ctx) {
            if (!(ctx.entity() instanceof ServerPlayer player)) return;
            List<Packs.Found> found = Packs.select(player, cfg.backpack);
            if (found.isEmpty()) return;
            Packs.Found f = found.get(0);
            open(player, player, f, new BackpackContext.Item(f.handler(), f.identifier(), f.slot()), cfg.readOnly);
        }
    }

    static final class OtherAction implements ActionType<BiEntityCtx, Other> {
        @Override
        public MapCodec<Other> codec() {
            return RecordCodecBuilder.mapCodec(i -> i.group(
                BackpackSelector.CODEC.optionalFieldOf("backpack", BackpackSelector.ANY).forGetter(Other::backpack),
                Codec.BOOL.optionalFieldOf("read_only", false).forGetter(Other::readOnly),
                Codec.doubleRange(0, 1024).optionalFieldOf("max_distance").forGetter(Other::maxDistance)
            ).apply(i, Other::new));
        }

        @Override
        public void run(Other cfg, BiEntityCtx ctx) {
            if (!(ctx.actor() instanceof ServerPlayer player) || !(ctx.target() instanceof Player owner) || owner == player) return;
            if (owner.level() != player.level() || player.distanceTo(owner) > trackRange(player)) return;
            List<Packs.Found> found = Packs.select(owner, cfg.backpack);
            if (found.isEmpty()) return;
            Packs.Found f = found.get(0);
            BackpackContext context = cfg.maxDistance.isPresent()
                ? new Remote(f.handler(), f.identifier(), f.slot(), owner, cfg.maxDistance.get())
                : new BackpackContext.AnotherPlayer(f.handler(), f.identifier(), f.slot(), owner);
            open(player, owner, f, context, cfg.readOnly);
        }
    }

    /** How far another player can be and still be known to the viewer's game, which the backpack screen needs. */
    private static double trackRange(ServerPlayer player) {
        return Math.max(16, (player.server.getPlayerList().getViewDistance() - 1) * 16);
    }

    private record Pending(ServerPlayer player, Player owner, Packs.Found found, BackpackContext context, boolean readOnly) {}

    private static final List<Pending> PENDING = new ArrayList<>();

    static void register() {
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, ServerTickEvent.Post.class, e -> openPending(e.getServer()));
    }

    /**
     * A power's backpack opens at the end of the tick, once Apoli has sent its owner's powers: the screen looks the
     * backpack up on the client, which doesn't have a power that was only just granted.
     */
    private static void open(ServerPlayer player, Player owner, Packs.Found found, BackpackContext context, boolean readOnly) {
        if (BackpackPower.isPowerHandler(found.handler())) PENDING.add(new Pending(player, owner, found, context, readOnly));
        else open(player, context, readOnly);
    }

    private static void openPending(MinecraftServer server) {
        if (PENDING.isEmpty()) return;
        List<Pending> now = new ArrayList<>(PENDING);
        PENDING.clear();
        for (Pending p : now) {
            if (p.player.server != server || !p.player.isAlive() || p.player.hasDisconnected() || p.owner.isRemoved()) continue;
            if (PowerContainer.of(p.owner) instanceof PowerContainerImpl powers && powers.isStructureDirty()) {
                PENDING.add(p);
                continue;
            }
            for (Packs.Found f : Packs.all(p.owner)) {
                if (f.stack() != p.found.stack()) continue;
                open(p.player, p.context, p.readOnly);
                break;
            }
        }
    }

    private static void open(ServerPlayer player, BackpackContext context, boolean readOnly) {
        player.openMenu(new SimpleMenuProvider((id, inv, p) -> {
            BackpackContainer menu = new BackpackContainer(id, p, context);
            if (readOnly) READ_ONLY.put(menu, Boolean.TRUE);
            return menu;
        }, context.getDisplayName(player)), buf -> context.toBuffer(buf, player));
    }

    /** Another player's backpack that stays open up to a set distance instead of the mod's usual reach. */
    private static final class Remote extends BackpackContext.AnotherPlayer {
        private final Player owner;
        private final double maxSqr;

        Remote(String handler, String identifier, int slot, Player owner, double max) {
            super(handler, identifier, slot, owner);
            this.owner = owner;
            this.maxSqr = max * max;
        }

        @Override
        public boolean canInteractWith(Player player) {
            return owner.isAlive() && player.level() == owner.level() && player.distanceToSqr(owner) <= maxSqr
                && (!(player instanceof ServerPlayer sp) || player.distanceTo(owner) <= trackRange(sp));
        }
    }
}
