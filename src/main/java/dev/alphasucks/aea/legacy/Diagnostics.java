package dev.alphasucks.aea.legacy;

import com.google.gson.JsonElement;
import net.minecraft.resources.ResourceLocation;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/** Commands embedded in upgraded legacy JSON, kept so {@code /aea validate} can parse-check them. */
public final class Diagnostics {
    private Diagnostics() {}

    public static final Map<String, String> COMMANDS = new ConcurrentHashMap<>();
    public static final Map<ResourceLocation, JsonElement> POWERS = new ConcurrentHashMap<>();

    /** A reload starts over: what the last one saw is stale. */
    public static void clear() {
        COMMANDS.clear();
        POWERS.clear();
    }

    static void command(String command) {
        if (COMMANDS.size() < 20000) COMMANDS.putIfAbsent(command, "");
    }
}
