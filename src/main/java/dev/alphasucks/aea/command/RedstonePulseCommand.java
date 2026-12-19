package dev.alphasucks.aea.command;

import com.google.gson.JsonObject;
import com.mojang.brigadier.arguments.BoolArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.exceptions.SimpleCommandExceptionType;
import com.mojang.serialization.JsonOps;
import dev.overgrown.apoli.action.BlockAction;
import dev.overgrown.apoli.condition.context.BlockCtx;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.coordinates.BlockPosArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;

import java.util.Locale;

/**
 * {@code /aea redstone pulse <pos> [receive|emit] [strength] [duration] [strong]}, defaulting to receive, 15, 4 ticks,
 * weak. It runs Apoli's {@code apoli:redstone_pulse} block action. For packs that keep a position elsewhere, such as at
 * a marker entity: {@code execute at @e[tag=linked] run aea redstone pulse ~ ~ ~}.
 */
public final class RedstonePulseCommand {
    private RedstonePulseCommand() {}

    private static final SimpleCommandExceptionType MISSING = new SimpleCommandExceptionType(
        Component.literal("This version of Apoli has no apoli:redstone_pulse block action"));
    private static final String[] MODES = {"receive", "emit"};

    public static LiteralArgumentBuilder<CommandSourceStack> command() {
        var pos = Commands.argument("pos", BlockPosArgument.blockPos()).executes(c -> run(c, "receive"));
        for (String mode : MODES) {
            pos.then(Commands.literal(mode).executes(c -> run(c, mode))
                .then(Commands.argument("strength", IntegerArgumentType.integer(1, 15)).executes(c -> run(c, mode))
                    .then(Commands.argument("duration", IntegerArgumentType.integer(1, 72000)).executes(c -> run(c, mode))
                        .then(Commands.argument("strong", BoolArgumentType.bool()).executes(c -> run(c, mode))))));
        }
        return Commands.literal("redstone").then(Commands.literal("pulse").then(pos));
    }

    private static int run(CommandContext<CommandSourceStack> c, String mode) throws CommandSyntaxException {
        BlockPos pos = BlockPosArgument.getLoadedBlockPos(c, "pos");
        int strength = arg(c, "strength", 15);
        int duration = arg(c, "duration", 4);
        boolean strong = hasArg(c, "strong") && BoolArgumentType.getBool(c, "strong");
        JsonObject json = new JsonObject();
        json.addProperty("type", "apoli:redstone_pulse");
        json.addProperty("mode", mode);
        json.addProperty("strength", strength);
        json.addProperty("duration", duration);
        json.addProperty("strong", strong);
        BlockAction action = BlockAction.CODEC.parse(JsonOps.INSTANCE, json).result().orElseThrow(MISSING::create);
        ServerLevel level = c.getSource().getLevel();
        action.run(new BlockCtx(pos, level.getBlockState(pos), level, c.getSource().getEntity()));
        c.getSource().sendSuccess(() -> Component.literal("Redstone pulse (" + mode.toLowerCase(Locale.ROOT) + ", "
            + strength + ", " + duration + " ticks" + (strong ? ", strong" : "") + ") at " + pos.toShortString()), false);
        return strength;
    }

    private static int arg(CommandContext<CommandSourceStack> c, String name, int fallback) {
        return hasArg(c, name) ? IntegerArgumentType.getInteger(c, name) : fallback;
    }

    private static boolean hasArg(CommandContext<CommandSourceStack> c, String name) {
        try {
            c.getArgument(name, Object.class);
            return true;
        } catch (IllegalArgumentException e) {
            return false;
        }
    }
}
