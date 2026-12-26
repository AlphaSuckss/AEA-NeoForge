package dev.alphasucks.aea.legacy;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;

import java.math.BigDecimal;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Calio 1.11 read power fields loosely: one object where a list goes, enum names in any case or as their number, and
 * numbers and booleans in quotes. Gson also read a list of one as its only value. Overgrown's codecs don't, so write those the strict way. The field names are the ones
 * Apoli 2.9.2 and Origins 1.10.2 declare with each type.
 */
final class LooseJson {
    private LooseJson() {}

    /** Fields that are lists in every type that has them. "actions" is handled apart: a choice's list was never loose. */
    private static final Set<String> LISTS = Set.of("conditions", "effects", "stacks", "modifiers", "food_modifiers",
        "saturation_modifiers", "status_effects", "events", "texts", "materials", "biomes");

    private static final Set<String> ENUMS = Set.of("action_result", "consume_animation", "container_type", "destruction_type",
        "draw_mode", "draw_phase", "equipment_slot", "fluid_handling", "inventory_type", "light_type", "operation",
        "precipitation", "process_mode", "render_type", "result_type", "shape", "shape_type", "side", "space", "spawn_strategy",
        "trigger");

    /** Enums packs wrote as a number. */
    private static final Map<String, List<String>> ORDINALS = Map.of(
        "draw_mode", List.of("nausea", "texture"),
        "draw_phase", List.of("below_hud", "above_hud"));

    private static final Set<String> COMMANDS = Set.of("command", "command_at_hit", "command_along_ray");

    private static final Set<String> NUMBERS = Set.of("alpha", "amount", "amplifier", "bar_index", "blue", "burn_duration", "chance",
        "change", "command_hit_offset", "command_step", "compare_to", "cooldown", "count", "damage", "damage_easy", "distance",
        "divergence", "duration", "duration_per_stack", "exhaustion", "fall_distance", "frequency", "green", "hunger", "interval",
        "limit", "loading_priority", "max", "max_amplifier", "max_duration", "max_stacks", "min", "min_amplifier", "min_duration",
        "min_stacks", "multiplier", "offset_x", "offset_y", "offset_z", "onset_delay", "order", "pitch", "points", "priority",
        "protection_effectiveness", "radius", "radius_on_use", "red", "result_from_on_stack", "round_to_digit", "saturation",
        "slot", "speed", "start_delay", "start_value", "strength", "tick_rate", "ticks", "velocity", "view_distance", "volume",
        "wait_time", "x", "y", "z");

    private static final Set<String> BOOLEANS = Set.of("active_by_default", "allow", "allow_holding", "always_edible", "blacklist",
        "check_ability", "check_state", "client", "command_along_ray_only_on_hit", "continuous", "create_fire", "cycle",
        "damage_self", "drop_on_death", "execute_chosen_when_orb", "explosive", "force", "hide_with_hud", "ignore_unbreaking",
        "ignore_x", "ignore_y", "ignore_z", "include_target", "inverted", "is_ambient", "meat", "merge_nbt", "only_when_harvested",
        "prevent_effects", "recoverable", "recurrent", "recursive", "render_armor", "render_elytra", "render_outline",
        "reset_repair_cost", "result_on_wrong_dimension", "retain_ownership", "retain_state", "scale_distance_to_dimension",
        "scale_reference_to_dimension", "server", "set_spawn_point", "should_render", "show_icon", "show_particles", "snack",
        "take_fall_damage", "throw_randomly", "toggleable", "unchoosable", "update_health", "use_teams",
        "visible_in_first_person", "visible_in_third_person", "visible_while_invisible");

    private static final Pattern NUMBER = Pattern.compile("-?\\d{1,18}(\\.\\d{1,18})?");

    /** @param type the object's type without its namespace, or "" */
    static void fix(JsonObject o, String type) {
        // The keys of a multiple are sub-power names, not fields.
        if (type.equals("multiple")) return;
        for (Map.Entry<String, JsonElement> e : o.entrySet()) {
            String k = e.getKey();
            JsonElement v = e.getValue();
            if (isList(o, k, type) && isSingle(v)) {
                JsonArray a = new JsonArray();
                a.add(v);
                e.setValue(a);
                continue;
            }
            if (v instanceof JsonArray a && a.size() == 1 && a.get(0).isJsonPrimitive()
                && (COMMANDS.contains(k) || NUMBERS.contains(k) || BOOLEANS.contains(k))) {
                v = a.get(0);
                e.setValue(v);
            }
            if (!(v instanceof JsonPrimitive p)) continue;
            if (ENUMS.contains(k)) {
                JsonElement r = enumName(k, p);
                if (r != null) e.setValue(r);
            } else if (NUMBERS.contains(k)) {
                if (p.isString() && NUMBER.matcher(p.getAsString()).matches()) e.setValue(new JsonPrimitive(new BigDecimal(p.getAsString())));
            } else if (BOOLEANS.contains(k)) {
                if (p.isString() && isBoolean(p.getAsString())) e.setValue(new JsonPrimitive(Boolean.parseBoolean(p.getAsString())));
            }
        }
    }

    private static boolean isList(JsonObject o, String key, String type) {
        if (key.equals("actions")) return type.equals("and") || type.equals("if_else_list");
        // Without a type, only a food component's "effects" is one of ours.
        return LISTS.contains(key) && (!type.isEmpty() || key.equals("effects") && o.has("hunger"));
    }

    private static boolean isBoolean(String s) {
        return s.equalsIgnoreCase("true") || s.equalsIgnoreCase("false");
    }

    private static boolean isSingle(JsonElement v) {
        return v.isJsonObject() || v instanceof JsonPrimitive p && p.isString();
    }

    private static JsonElement enumName(String field, JsonPrimitive p) {
        if (p.isNumber()) {
            List<String> names = ORDINALS.get(field);
            int i = p.getAsInt();
            return names == null || i < 0 || i >= names.size() ? null : new JsonPrimitive(names.get(i));
        }
        if (!p.isString()) return null;
        String s = p.getAsString();
        String lower = s.toLowerCase(Locale.ROOT);
        return lower.equals(s) ? null : new JsonPrimitive(lower);
    }
}
