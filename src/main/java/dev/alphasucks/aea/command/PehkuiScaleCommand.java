package dev.alphasucks.aea.command;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.StringReader;
import com.mojang.brigadier.arguments.BoolArgumentType;
import com.mojang.brigadier.arguments.DoubleArgumentType;
import com.mojang.brigadier.arguments.FloatArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.builder.ArgumentBuilder;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.exceptions.DynamicCommandExceptionType;
import com.mojang.brigadier.exceptions.SimpleCommandExceptionType;
import dev.alphasucks.aea.scale.ScaleCurve;
import dev.alphasucks.aea.scale.ScaleSettings;
import dev.alphasucks.aea.scale.ScaleStateExtras;
import dev.overgrown.apoli.scale.ScaleState;
import dev.overgrown.apoli.scale.ScaleType;
import dev.overgrown.apoli.scale.ScaleTypeCodec;
import dev.overgrown.apoli.scale.ScaleTypes;
import dev.overgrown.apoli.scale.Scales;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.commands.arguments.NbtPathArgument;
import net.minecraft.commands.arguments.ResourceLocationArgument;
import net.minecraft.commands.arguments.selector.EntitySelectorParser;
import net.minecraft.commands.arguments.selector.options.EntitySelectorOptions;
import net.minecraft.core.Holder;
import net.minecraft.nbt.CollectionTag;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.NumericTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.nbt.TagParser;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.commands.data.EntityDataAccessor;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Pehkui's {@code /scale} command, backed by Overgrown's Apoli scale system. Only registered when Pehkui
 * itself is not installed, so 1.20.1 packs that call {@code scale set pehkui:height 0.5 @s} keep working.
 * Every form Pehkui has is here except {@code debug}: one line that doesn't parse stops a whole function.
 */
public final class PehkuiScaleCommand {
    private PehkuiScaleCommand() {}

    private static final int DEFAULT_DELAY = 20;
    private static final ResourceLocation BASE = pehkui("base");

    /** Pehkui types Apoli's scale system has no equivalent for, changed through vanilla attributes. */
    private static final List<String> ATTRIBUTE_TYPES = List.of("reach", "block_reach", "entity_reach", "health", "attack_speed");
    private static final List<String> MODIFIERS = List.of("identity", "base_multiplier", "base_divisor", "motion_multiplier",
        "motion_divisor", "width_multiplier", "height_multiplier", "reach_multiplier");

    private static final DynamicCommandExceptionType UNKNOWN_TYPE = unknown("scale type");
    private static final DynamicCommandExceptionType UNKNOWN_OPERATION = unknown("scale operation");
    private static final DynamicCommandExceptionType UNKNOWN_EASING = unknown("easing");
    private static final DynamicCommandExceptionType UNKNOWN_MODIFIER = unknown("scale modifier");
    private static final SimpleCommandExceptionType MANY_TAGS =
        new SimpleCommandExceptionType(Component.translatable("commands.data.get.multiple"));
    private static final DynamicCommandExceptionType NOT_A_NUMBER =
        new DynamicCommandExceptionType(path -> Component.translatableEscape("commands.data.get.invalid", path));

    private static DynamicCommandExceptionType unknown(String what) {
        return new DynamicCommandExceptionType(id -> Component.literal("Unknown " + what + ": " + id));
    }

    private static ResourceLocation pehkui(String path) {
        return ResourceLocation.fromNamespaceAndPath("pehkui", path);
    }

    private static List<Holder<Attribute>> attributesFor(String path) {
        return switch (path) {
            case "reach" -> List.of(Attributes.BLOCK_INTERACTION_RANGE, Attributes.ENTITY_INTERACTION_RANGE);
            case "block_reach" -> List.of(Attributes.BLOCK_INTERACTION_RANGE);
            case "entity_reach" -> List.of(Attributes.ENTITY_INTERACTION_RANGE);
            case "health" -> List.of(Attributes.MAX_HEALTH);
            case "attack_speed" -> List.of(Attributes.ATTACK_SPEED);
            default -> List.of();
        };
    }

    // ---- command tree ----

    public static void register(CommandDispatcher<CommandSourceStack> d) {
        LiteralArgumentBuilder<CommandSourceStack> root = Commands.literal("scale").requires(s -> s.hasPermission(2));
        for (Op op : Op.values()) root.then(operation(Commands.literal(op.id()), c -> op));
        root.then(randomize())
            .then(read("get", PehkuiScaleCommand::baseScale))
            .then(read("compute", PehkuiScaleCommand::finalScale))
            .then(typeOrTargets(Commands.literal("reset"), PehkuiScaleCommand::reset))
            .then(modifier())
            .then(delay())
            .then(easing())
            .then(persist())
            .then(nbt())
            // Last, for "pehkui:set" and the like.
            .then(operation(Commands.argument("operation", ResourceLocationArgument.id()), c -> Op.from(c, "operation")));
        d.register(root);
    }

    private interface OpSource {
        Op get(CommandContext<CommandSourceStack> c) throws CommandSyntaxException;
    }

    /** {@code type} is null when the command didn't name one. */
    private interface Action {
        int run(CommandContext<CommandSourceStack> c, @Nullable ResourceLocation type, Collection<? extends Entity> targets) throws CommandSyntaxException;
    }

    private interface Reading {
        float of(Entity entity, ResourceLocation type);
    }

    private static RequiredArgumentBuilder<CommandSourceStack, ResourceLocation> typeArgument() {
        return Commands.argument("scale_type", ResourceLocationArgument.id()).suggests((c, b) -> {
            List<ResourceLocation> ids = new ArrayList<>();
            for (ScaleType type : ScaleTypes.all()) ids.add(type.id().getNamespace().equals("apoli") ? pehkui(type.id().getPath()) : type.id());
            for (String path : ATTRIBUTE_TYPES) ids.add(pehkui(path));
            return SharedSuggestionProvider.suggestResource(ids, b);
        });
    }

    private static RequiredArgumentBuilder<CommandSourceStack, ResourceLocation> named(String name, Collection<String> paths) {
        return Commands.argument(name, ResourceLocationArgument.id())
            .suggests((c, b) -> SharedSuggestionProvider.suggestResource(paths.stream().map(PehkuiScaleCommand::pehkui), b));
    }

    private static List<Entity> self(CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
        return List.of(c.getSource().getEntityOrException());
    }

    private static Collection<? extends Entity> targets(CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
        return EntityArgument.getEntities(c, "targets");
    }

    private static <T extends ArgumentBuilder<CommandSourceStack, T>> T withTargets(T node, Action action, boolean typed) {
        return node.executes(c -> action.run(c, typed ? type(c) : null, self(c)))
            .then(Commands.argument("targets", EntityArgument.entities())
                .executes(c -> action.run(c, typed ? type(c) : null, targets(c))));
    }

    /** {@code [type] [targets]}, each of them optional. */
    private static LiteralArgumentBuilder<CommandSourceStack> typeOrTargets(LiteralArgumentBuilder<CommandSourceStack> node, Action action) {
        return withTargets(node
            .then(typeArgument()
                .executes(c -> typeOrName(c, action))
                .then(Commands.argument("targets", EntityArgument.entities()).executes(c -> action.run(c, type(c), targets(c))))),
            action, false);
    }

    /** A single lowercase word reads as a type, but it can also be a player's name. */
    private static int typeOrName(CommandContext<CommandSourceStack> c, Action action) throws CommandSyntaxException {
        ResourceLocation id = ResourceLocationArgument.getId(c, "scale_type");
        if (known(id)) return action.run(c, id, self(c));
        List<? extends Entity> named = id.getNamespace().equals("minecraft")
            ? new EntitySelectorParser(new StringReader(id.getPath()), true).parse().findEntities(c.getSource()) : List.of();
        if (named.isEmpty()) throw UNKNOWN_TYPE.create(id);
        return action.run(c, null, named);
    }

    private static <T extends ArgumentBuilder<CommandSourceStack, T>> T operation(T node, OpSource op) {
        return node
            .then(withTargets(Commands.argument("value", FloatArgumentType.floatArg()), (c, type, targets) -> apply(c, op.get(c), BASE, targets), false))
            .then(typeArgument()
                .then(withTargets(Commands.argument("value", FloatArgumentType.floatArg()), (c, type, targets) -> apply(c, op.get(c), type, targets), true)));
    }

    private static ArgumentBuilder<CommandSourceStack, ?> randomize() {
        List<String> ops = new ArrayList<>();
        for (Op op : Op.values()) ops.add(op.id());
        return Commands.literal("randomize")
            .then(typeArgument()
                .then(named("minOperation", ops)
                    .then(Commands.argument("minValue", FloatArgumentType.floatArg())
                        .then(named("maxOperation", ops)
                            .then(withTargets(Commands.argument("maxValue", FloatArgumentType.floatArg()), PehkuiScaleCommand::applyRandom, true))))));
    }

    /** {@code [type] [entity] [factor]}, each of them optional. */
    private static ArgumentBuilder<CommandSourceStack, ?> read(String name, Reading reading) {
        return Commands.literal(name)
            .executes(c -> show(c, reading, BASE, self(c), 1))
            .then(Commands.argument("scalingFactor", DoubleArgumentType.doubleArg())
                .executes(c -> show(c, reading, BASE, self(c), factor(c))))
            .then(typeArgument()
                .executes(c -> typeOrName(c, (x, type, targets) -> show(c, reading, type, targets, 1)))
                .then(Commands.argument("scalingFactor", DoubleArgumentType.doubleArg())
                    .executes(c -> typeOrName(c, (x, type, targets) -> show(c, reading, type, targets, factor(c)))))
                .then(Commands.argument("entity", EntityArgument.entity())
                    .executes(c -> show(c, reading, type(c), entity(c), 1))
                    .then(Commands.argument("scalingFactor", DoubleArgumentType.doubleArg())
                        .executes(c -> show(c, reading, type(c), entity(c), factor(c))))))
            .then(Commands.argument("entity", EntityArgument.entity())
                .executes(c -> show(c, reading, BASE, entity(c), 1))
                .then(Commands.argument("scalingFactor", DoubleArgumentType.doubleArg())
                    .executes(c -> show(c, reading, BASE, entity(c), factor(c)))));
    }

    private static List<Entity> entity(CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
        return List.of(EntityArgument.getEntity(c, "entity"));
    }

    private static double factor(CommandContext<CommandSourceStack> c) {
        return DoubleArgumentType.getDouble(c, "scalingFactor");
    }

    private static ArgumentBuilder<CommandSourceStack, ?> modifier() {
        return Commands.literal("modifier")
            .then(Commands.literal("get").then(typeArgument()
                .executes(c -> say(c, modifierList(null, type(c))))
                .then(Commands.argument("entity", EntityArgument.entity())
                    .executes(c -> say(c, modifierList(ScaleSettings.of(EntityArgument.getEntity(c, "entity")), type(c)))))))
            .then(Commands.literal("add").then(typeArgument()
                .then(withTargets(named("scale_modifier", MODIFIERS), (c, type, targets) -> changeModifiers(c, type, targets, true), true))))
            .then(Commands.literal("remove").then(typeArgument()
                .then(withTargets(named("scale_modifier", MODIFIERS), (c, type, targets) -> changeModifiers(c, type, targets, false), true))))
            .then(Commands.literal("reset").then(withTargets(typeArgument(), (c, type, targets) -> {
                for (Entity e : targets) {
                    ScaleSettings settings = ScaleSettings.of(e);
                    if (settings == null) continue;
                    settings.setModifiers(type, null);
                    changed(e);
                }
                return targets.size();
            }, true)));
    }

    private static ArgumentBuilder<CommandSourceStack, ?> delay() {
        return Commands.literal("delay")
            .then(Commands.literal("set")
                // Before scale_type: a bare number also reads as an id.
                .then(withTargets(Commands.argument("ticks", IntegerArgumentType.integer()), PehkuiScaleCommand::setDelay, false))
                .then(typeArgument().then(withTargets(Commands.argument("ticks", IntegerArgumentType.integer()), PehkuiScaleCommand::setDelay, true))))
            .then(typeOrTargets(Commands.literal("get"), (c, type, targets) -> {
                ResourceLocation id = orBase(type);
                int ticks = delayFor(one(targets), id);
                say(c, id + " delay of " + one(targets).getName().getString() + " is " + ticks + " ticks");
                return ticks;
            }))
            .then(typeOrTargets(Commands.literal("reset"), (c, type, targets) -> {
                for (Entity e : targets) {
                    ScaleSettings settings = ScaleSettings.of(e);
                    if (settings != null) settings.setDelay(orBase(type), null);
                }
                return targets.size();
            }));
    }

    private static ArgumentBuilder<CommandSourceStack, ?> easing() {
        return Commands.literal("easing")
            .then(Commands.literal("set").then(typeArgument()
                .then(withTargets(named("easing", ScaleCurve.all()), (c, type, targets) -> {
                    ResourceLocation id = ResourceLocationArgument.getId(c, "easing");
                    int curve = ScaleCurve.byName(id.getPath());
                    if (curve < 0) throw UNKNOWN_EASING.create(id);
                    for (Entity e : targets) ScaleSettings.orCreate(e).setEasing(type, curve);
                    return targets.size();
                }, true))))
            .then(typeOrTargets(Commands.literal("get"), (c, type, targets) -> {
                Integer curve = easingFor(one(targets), orBase(type));
                return say(c, orBase(type) + " easing of " + one(targets).getName().getString() + " is "
                    + (curve == null ? "default (pehkui:linear)" : "pehkui:" + ScaleCurve.name(curve)));
            }))
            .then(typeOrTargets(Commands.literal("reset"), (c, type, targets) -> {
                for (Entity e : targets) {
                    ScaleSettings settings = ScaleSettings.of(e);
                    if (settings != null) settings.setEasing(orBase(type), null);
                }
                return targets.size();
            }));
    }

    private static ArgumentBuilder<CommandSourceStack, ?> persist() {
        Action set = (c, type, targets) -> setPersist(type, targets, BoolArgumentType.getBool(c, "enabled"));
        return Commands.literal("persist")
            .then(Commands.literal("set")
                // Before scale_type: "true" also reads as an id.
                .then(withTargets(Commands.argument("enabled", BoolArgumentType.bool()), set, false))
                .then(typeArgument().then(withTargets(Commands.argument("enabled", BoolArgumentType.bool()), set, true))))
            .then(typeOrTargets(Commands.literal("get"), (c, type, targets) -> {
                ResourceLocation id = orBase(type);
                ScaleSettings settings = ScaleSettings.of(one(targets));
                Boolean persist = settings == null ? null : settings.persist(id);
                return say(c, id + " persistence of " + one(targets).getName().getString() + " is "
                    + (persist == null ? "default (" + (ScaleTypeCodec.resolve(id) != null) + ")" : persist));
            }))
            .then(typeOrTargets(Commands.literal("reset"), (c, type, targets) -> setPersist(type, targets, null)));
    }

    private static ArgumentBuilder<CommandSourceStack, ?> nbt() {
        return Commands.literal("nbt").then(Commands.literal("get")
            .executes(c -> showNbt(c, c.getSource().getEntityOrException(), null, null))
            .then(Commands.argument("entity", EntityArgument.entity())
                .executes(c -> showNbt(c, EntityArgument.getEntity(c, "entity"), null, null))
                .then(Commands.argument("path", NbtPathArgument.nbtPath())
                    .executes(c -> showNbt(c, EntityArgument.getEntity(c, "entity"), NbtPathArgument.getPath(c, "path"), null))
                    .then(Commands.argument("scale", DoubleArgumentType.doubleArg())
                        .executes(c -> showNbt(c, EntityArgument.getEntity(c, "entity"), NbtPathArgument.getPath(c, "path"),
                            DoubleArgumentType.getDouble(c, "scale")))))));
    }

    // ---- arguments ----

    private static boolean pehkuiNamespace(ResourceLocation id) {
        return id.getNamespace().equals("pehkui") || id.getNamespace().equals("minecraft");
    }

    private static boolean known(ResourceLocation id) {
        return ScaleTypeCodec.resolve(id) != null
            || pehkuiNamespace(id) && ATTRIBUTE_TYPES.contains(id.getPath());
    }

    private static ResourceLocation type(CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
        ResourceLocation id = ResourceLocationArgument.getId(c, "scale_type");
        if (!known(id)) throw UNKNOWN_TYPE.create(id);
        return id;
    }

    private static ResourceLocation orBase(@Nullable ResourceLocation type) {
        return type == null ? BASE : type;
    }

    private static Entity one(Collection<? extends Entity> targets) throws CommandSyntaxException {
        if (targets.size() != 1) throw EntityArgument.ERROR_NOT_SINGLE_ENTITY.create();
        return targets.iterator().next();
    }

    private static List<ResourceLocation> allTypes() {
        List<ResourceLocation> out = new ArrayList<>();
        for (ScaleType type : ScaleTypes.all()) out.add(type.id());
        for (String path : ATTRIBUTE_TYPES) out.add(pehkui(path));
        return out;
    }

    private static int say(CommandContext<CommandSourceStack> c, String message) {
        c.getSource().sendSuccess(() -> Component.literal(message), false);
        return 1;
    }

    enum Op {
        SET, ADD, SUBTRACT, MULTIPLY, DIVIDE, POWER;

        String id() {
            return name().toLowerCase(Locale.ROOT);
        }

        static Op from(CommandContext<CommandSourceStack> c, String argument) throws CommandSyntaxException {
            ResourceLocation id = ResourceLocationArgument.getId(c, argument);
            if (pehkuiNamespace(id)) for (Op op : values()) if (op.id().equals(id.getPath())) return op;
            throw UNKNOWN_OPERATION.create(id);
        }

        float apply(float current, float v) {
            float out = switch (this) {
                case SET -> v;
                case ADD -> current + v;
                case SUBTRACT -> current - v;
                case MULTIPLY -> current * v;
                case DIVIDE -> v == 0 ? current : current / v;
                case POWER -> (float) Math.pow(current, v);
            };
            return Float.isFinite(out) ? out : current;
        }
    }

    // ---- scales ----

    /** The type's own scale, without what it takes from other types. */
    private static float baseScale(Entity e, ResourceLocation id) {
        ScaleType type = ScaleTypeCodec.resolve(id);
        return type != null ? Scales.base(e, type) : attributeScale(e, id);
    }

    private static float finalScale(Entity e, ResourceLocation id) {
        ScaleType type = ScaleTypeCodec.resolve(id);
        return type != null ? Scales.value(e, type) : attributeScale(e, id);
    }

    /** What the type is changing to, or its own scale when nothing is running. */
    private static float targetScale(Entity e, ResourceLocation id) {
        ScaleType type = ScaleTypeCodec.resolve(id);
        if (type == null) return attributeScale(e, id);
        ScaleState state = Scales.stateOf(e);
        return state == null ? ScaleState.DEFAULT : state.target(type);
    }

    private static ResourceLocation modifierId(ResourceLocation id) {
        return ResourceLocation.fromNamespaceAndPath("aea", "pehkui_" + id.getPath());
    }

    private static float attributeScale(Entity e, ResourceLocation id) {
        if (e instanceof LivingEntity living) for (Holder<Attribute> attribute : attributesFor(id.getPath())) {
            AttributeInstance instance = living.getAttribute(attribute);
            AttributeModifier modifier = instance == null ? null : instance.getModifier(modifierId(id));
            if (modifier != null) return (float) (1 + modifier.amount());
        }
        return 1;
    }

    private static void setAttributeScale(Entity e, ResourceLocation id, float value) {
        if (!(e instanceof LivingEntity living)) return;
        for (Holder<Attribute> attribute : attributesFor(id.getPath())) {
            AttributeInstance instance = living.getAttribute(attribute);
            if (instance == null) continue;
            instance.removeModifier(modifierId(id));
            if (value != 1) instance.addPermanentModifier(new AttributeModifier(modifierId(id), value - 1, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
            if (attribute == Attributes.MAX_HEALTH && living.getHealth() > living.getMaxHealth()) living.setHealth(living.getMaxHealth());
        }
    }

    private static void change(Entity e, ResourceLocation id, float value) {
        ScaleType type = ScaleTypeCodec.resolve(id);
        if (type == null) {
            setAttributeScale(e, id, ScaleState.clamp(value));
            return;
        }
        Integer curve = easingFor(e, id);
        ScaleSettings.change(e, type, ScaleState.clamp(value), delayFor(e, id), curve == null ? ScaleCurve.LINEAR : curve);
    }

    private static int apply(CommandContext<CommandSourceStack> c, Op op, ResourceLocation type, Collection<? extends Entity> targets) {
        float v = FloatArgumentType.getFloat(c, "value");
        for (Entity e : targets) change(e, type, op.apply(targetScale(e, type), v));
        return targets.size();
    }

    private static int applyRandom(CommandContext<CommandSourceStack> c, ResourceLocation type, Collection<? extends Entity> targets) throws CommandSyntaxException {
        Op minOp = Op.from(c, "minOperation"), maxOp = Op.from(c, "maxOperation");
        float minValue = FloatArgumentType.getFloat(c, "minValue"), maxValue = FloatArgumentType.getFloat(c, "maxValue");
        for (Entity e : targets) {
            float current = targetScale(e, type);
            float min = minOp.apply(current, minValue), max = maxOp.apply(current, maxValue);
            change(e, type, min + c.getSource().getLevel().getRandom().nextFloat() * (max - min));
        }
        return targets.size();
    }

    private static int show(CommandContext<CommandSourceStack> c, Reading reading, @Nullable ResourceLocation type, Collection<? extends Entity> targets, double factor) throws CommandSyntaxException {
        ResourceLocation id = orBase(type);
        float value = reading.of(one(targets), id);
        say(c, id + " scale of " + one(targets).getName().getString() + " is " + value);
        return (int) (value * factor);
    }

    /** At once, and with the delay, easing and modifiers back to their defaults too, like Pehkui. */
    private static int reset(CommandContext<CommandSourceStack> c, @Nullable ResourceLocation type, Collection<? extends Entity> targets) {
        for (Entity e : targets) {
            ScaleSettings settings = ScaleSettings.of(e);
            if (type == null) {
                if (settings != null) settings.resetAll();
                for (String path : ATTRIBUTE_TYPES) setAttributeScale(e, pehkui(path), 1);
                Scales.reset(e);
                continue;
            }
            if (settings != null) settings.reset(type);
            ScaleType resolved = ScaleTypeCodec.resolve(type);
            if (resolved == null) setAttributeScale(e, type, 1);
            else if (Scales.stateOf(e) != null) ScaleSettings.change(e, resolved, 1, 0, ScaleCurve.LINEAR);
        }
        return targets.size();
    }

    // ---- settings ----

    private static void changed(Entity e) {
        ScaleState state = Scales.stateOf(e);
        if (state != null) Scales.onChanged(e, state);
    }

    private static int changeModifiers(CommandContext<CommandSourceStack> c, ResourceLocation type, Collection<? extends Entity> targets, boolean add) throws CommandSyntaxException {
        ResourceLocation id = ResourceLocationArgument.getId(c, "scale_modifier");
        if (!pehkuiNamespace(id) || !ScaleSettings.isModifier(id.getPath())) throw UNKNOWN_MODIFIER.create(id);
        for (Entity e : targets) {
            Set<String> modifiers = new LinkedHashSet<>(ScaleSettings.modifiers(ScaleSettings.of(e), type));
            if (!(add ? modifiers.add(id.getPath()) : modifiers.remove(id.getPath()))) continue;
            ScaleSettings.orCreate(e).setModifiers(type, modifiers);
            changed(e);
        }
        return targets.size();
    }

    private static String modifierList(@Nullable ScaleSettings settings, ResourceLocation type) {
        Set<String> modifiers = ScaleSettings.modifiers(settings, type);
        return modifiers.isEmpty() ? "N/A" : "pehkui:" + String.join(", pehkui:", modifiers);
    }

    private static int setDelay(CommandContext<CommandSourceStack> c, @Nullable ResourceLocation type, Collection<? extends Entity> targets) {
        int ticks = IntegerArgumentType.getInteger(c, "ticks");
        for (Entity e : targets) ScaleSettings.orCreate(e).setDelay(orBase(type), ticks);
        return targets.size();
    }

    private static int delayFor(Entity e, ResourceLocation id) {
        ScaleSettings settings = ScaleSettings.of(e);
        Integer ticks = settings == null ? null : settings.delay(id);
        if (ticks == null && settings != null) ticks = settings.delay(BASE);
        return ticks == null ? DEFAULT_DELAY : ticks;
    }

    private static @Nullable Integer easingFor(Entity e, ResourceLocation id) {
        ScaleSettings settings = ScaleSettings.of(e);
        return settings == null ? null : settings.easing(id);
    }

    private static int setPersist(@Nullable ResourceLocation type, Collection<? extends Entity> targets, @Nullable Boolean persist) {
        for (Entity e : targets) {
            if (persist == null && ScaleSettings.of(e) == null) continue;
            for (ResourceLocation id : type == null ? allTypes() : List.of(type)) ScaleSettings.orCreate(e).setPersist(id, persist);
        }
        return targets.size();
    }

    /** Scales outlive death unless told not to. Ones kept as attributes don't, unless told to. The End keeps them all. */
    public static void onRespawn(ServerPlayer original, ServerPlayer player, boolean died) {
        if (!died) {
            for (String path : ATTRIBUTE_TYPES) setAttributeScale(player, pehkui(path), attributeScale(original, pehkui(path)));
            // The game capped it at the health without the extra hearts.
            if (attributeScale(original, pehkui("health")) != 1) player.setHealth(original.getHealth());
            return;
        }
        ScaleSettings settings = ScaleSettings.of(player);
        if (settings == null) return;
        boolean full = player.getHealth() >= player.getMaxHealth();
        for (ResourceLocation id : allTypes()) {
            Boolean persist = settings.persist(id);
            ScaleType type = ScaleTypeCodec.resolve(id);
            if (type == null) {
                if (Boolean.TRUE.equals(persist)) setAttributeScale(player, id, attributeScale(original, id));
            } else if (Boolean.FALSE.equals(persist)) {
                settings.reset(id);
                ScaleSettings.change(player, type, 1, 0, ScaleCurve.LINEAR);
            }
        }
        if (full) player.setHealth(player.getMaxHealth());
    }

    // ---- nbt ----

    /** The entity's scales, laid out the way Pehkui saves them. */
    private static CompoundTag nbtOf(Entity e) {
        CompoundTag types = new CompoundTag();
        ScaleSettings settings = ScaleSettings.of(e);
        ScaleStateExtras state = (ScaleStateExtras) (Object) Scales.stateOf(e);
        for (ResourceLocation id : allTypes()) {
            CompoundTag tag = new CompoundTag();
            ScaleType type = ScaleTypeCodec.resolve(id);
            float scale = baseScale(e, id), target = targetScale(e, id);
            boolean changing = type != null && state != null && scale != target;
            float initial = changing ? state.aea$from(type) : scale;
            if (scale != 1) tag.putFloat("scale", scale);
            if (initial != 1) tag.putFloat("initial", initial);
            if (target != 1) tag.putFloat("target", target);
            if (changing && state.aea$ticks(type) != 0) tag.putInt("ticks", state.aea$ticks(type));
            if (settings != null) {
                Integer delay = settings.delay(id), easing = settings.easing(id);
                Boolean persist = settings.persist(id);
                if (delay != null && delay != DEFAULT_DELAY) tag.putInt("total_ticks", delay);
                if (persist != null) tag.putBoolean("persistent", persist);
                if (easing != null) tag.putString("easing", "pehkui:" + ScaleCurve.name(easing));
                Set<String> added = ScaleSettings.modifiers(settings, id);
                added.removeAll(ScaleSettings.defaultModifiers(id));
                if (!added.isEmpty()) {
                    ListTag list = new ListTag();
                    for (String modifier : added) list.add(StringTag.valueOf("pehkui:" + modifier));
                    tag.put("baseValueModifiers", list);
                }
            }
            if (!tag.isEmpty()) types.put("pehkui:" + id.getPath(), tag);
        }
        CompoundTag out = new CompoundTag();
        if (!types.isEmpty()) out.put("pehkui:scale_data_types", types);
        return out;
    }

    /** Pehkui's {@code @s[pehkui.scale_nbt={...}]}, the {@code nbt} option for scales. */
    public static void registerSelector() {
        EntitySelectorOptions.register("pehkui.scale_nbt", parser -> {
            boolean inverted = parser.shouldInvertValue();
            CompoundTag wanted = new TagParser(parser.getReader()).readStruct();
            parser.addPredicate(e -> NbtUtils.compareNbt(wanted, nbtOf(e), true) != inverted);
        }, parser -> true, Component.literal("Entities with scale NBT"));
    }

    /** Works like {@code /data get entity}. */
    private static int showNbt(CommandContext<CommandSourceStack> c, Entity e, @Nullable NbtPathArgument.NbtPath path, @Nullable Double scale) throws CommandSyntaxException {
        EntityDataAccessor accessor = new EntityDataAccessor(e);
        Tag tag = nbtOf(e);
        if (path != null) {
            List<Tag> found = path.get(tag);
            if (found.size() != 1) throw MANY_TAGS.create();
            tag = found.get(0);
        }
        if (scale != null) {
            if (!(tag instanceof NumericTag number)) throw NOT_A_NUMBER.create(path.toString());
            int result = Mth.floor(number.getAsDouble() * scale);
            c.getSource().sendSuccess(() -> accessor.getPrintSuccess(path, scale, result), false);
            return result;
        }
        Tag shown = tag;
        c.getSource().sendSuccess(() -> accessor.getPrintSuccess(shown), false);
        if (tag instanceof NumericTag number) return Mth.floor(number.getAsDouble());
        if (tag instanceof CollectionTag<?> list) return list.size();
        if (tag instanceof CompoundTag compound) return compound.size();
        return tag.getAsString().length();
    }
}
