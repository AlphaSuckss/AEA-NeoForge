package dev.alphasucks.aea.gui;

import com.google.common.collect.MapMaker;
import com.mojang.datafixers.util.Pair;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.DynamicOps;
import com.mojang.serialization.MapLike;
import dev.overgrown.apoli.action.EntityAction;
import dev.overgrown.apoli.gui.GuiElement;
import dev.overgrown.apoli.gui.GuiMenu;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import org.jetbrains.annotations.Nullable;

import java.util.Map;
import java.util.Optional;

/**
 * AEA's additions to Apoli's GUI menus. GuiElement is sealed, so an aea:model element is read as an apoli:tooltip
 * with the same placement (which draws nothing and still shows its tooltip), and the model is kept beside it. Button
 * actions are kept beside the apoli:button they were read with.
 */
public final class GuiExtras {
    private GuiExtras() {}

    public record ButtonActions(Optional<EntityAction> onHover, Optional<EntityAction> onRightPress) {}

    private static final Map<GuiElement, ModelElement> MODELS = new MapMaker().weakKeys().makeMap();
    private static final Map<GuiElement, ButtonActions> BUTTONS = new MapMaker().weakKeys().makeMap();

    public static void register(IEventBus modBus) {
        modBus.addListener(RegisterPayloadHandlersEvent.class, e -> e.registrar("1").optional()
            .playToServer(GuiButtonPayload.TYPE, GuiButtonPayload.CODEC, (payload, ctx) -> ctx.enqueueWork(() -> {
                if (ctx.player() instanceof ServerPlayer player && player.containerMenu instanceof GuiMenu menu
                    && menu.containerId == payload.container()) {
                    ((GuiMenuExtras) (Object) menu).aea$buttonAction(player, payload.button(), payload.rightPress());
                }
            })));
    }

    @Nullable
    public static ModelElement model(GuiElement element) {
        return element instanceof GuiElement.Tooltip ? MODELS.get(element) : null;
    }

    @Nullable
    public static ButtonActions buttonActions(GuiElement element) {
        return element instanceof GuiElement.Button ? BUTTONS.get(element) : null;
    }

    /** Reads an aea:model element, or returns null for any other type so Apoli reads it. */
    @Nullable
    public static <T> DataResult<Pair<GuiElement, T>> readModel(DynamicOps<T> ops, T input) {
        MapLike<T> map = ops.getMap(input).result().orElse(null);
        if (map == null) return null;
        T type = map.get("type");
        if (type == null || !ModelElement.TYPE.equals(ops.getStringValue(type).result().orElse(null))) return null;
        return ModelElement.MAP_CODEC.decode(ops, map).map(model -> {
            GuiElement stand = new GuiElement.Tooltip(model.placement());
            MODELS.put(stand, model);
            return Pair.of(stand, input);
        });
    }

    /** Adds action_on_hover and action_on_right_press to an apoli:button Apoli has just read. */
    public static <T> DataResult<Pair<GuiElement, T>> readButtonActions(DynamicOps<T> ops, T input,
                                                                         DataResult<Pair<GuiElement, T>> read) {
        Optional<Pair<GuiElement, T>> done = read.result();
        if (done.isEmpty() || !(done.get().getFirst() instanceof GuiElement.Button button)) return read;
        MapLike<T> map = ops.getMap(input).result().orElse(null);
        if (map == null) return read;
        DataResult<Optional<EntityAction>> hover = action(ops, map, "action_on_hover");
        DataResult<Optional<EntityAction>> right = action(ops, map, "action_on_right_press");
        return hover.apply2((onHover, onRightPress) -> {
            if (onHover.isPresent() || onRightPress.isPresent()) BUTTONS.put(button, new ButtonActions(onHover, onRightPress));
            return done.get();
        }, right);
    }

    private static <T> DataResult<Optional<EntityAction>> action(DynamicOps<T> ops, MapLike<T> map, String field) {
        T raw = map.get(field);
        if (raw == null) return DataResult.success(Optional.empty());
        return EntityAction.CODEC.parse(ops, raw).map(Optional::of)
            .mapError(message -> "In \"" + field + "\" of an apoli:button: " + message);
    }
}
