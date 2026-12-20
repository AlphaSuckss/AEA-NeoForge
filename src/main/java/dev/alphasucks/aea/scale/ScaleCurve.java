package dev.alphasucks.aea.scale;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Pehkui's easings, by number so they can be synced as a byte. 0 is {@code linear}, then {@code <kind>_in},
 * {@code <kind>_out} and {@code <kind>_in_out} for each kind.
 */
public final class ScaleCurve {
    private ScaleCurve() {}

    public static final int LINEAR = 0;
    private static final List<String> KINDS = List.of("quadratic", "cubic", "quartic", "quintic", "sine", "circular",
        "exponential", "elastic", "back", "bounce");
    private static final List<String> DIRECTIONS = List.of("in", "out", "in_out");
    /** The short names Apoli uses. */
    private static final Map<String, String> SHORT = Map.of("quad", "quadratic", "quart", "quartic", "quint", "quintic",
        "circ", "circular", "expo", "exponential");
    private static final List<String> NAMES = names();

    private static List<String> names() {
        List<String> out = new ArrayList<>();
        out.add("linear");
        for (String kind : KINDS) for (String direction : DIRECTIONS) out.add(kind + "_" + direction);
        return List.copyOf(out);
    }

    public static List<String> all() {
        return NAMES;
    }

    public static String name(int curve) {
        return curve > 0 && curve < NAMES.size() ? NAMES.get(curve) : "linear";
    }

    /** Takes Pehkui's names ({@code quadratic_in}) and Apoli's ({@code ease_in_quad}). -1 when there is no such easing. */
    public static int byName(String name) {
        String kind, direction;
        if (name.startsWith("ease_")) {
            int split = name.lastIndexOf('_');
            if (split < 5) return -1;
            kind = name.substring(split + 1);
            direction = name.substring(5, split);
        } else {
            int split = name.indexOf('_');
            if (split < 0) return NAMES.indexOf(name);
            kind = name.substring(0, split);
            direction = name.substring(split + 1);
        }
        return NAMES.indexOf(SHORT.getOrDefault(kind, kind) + "_" + direction);
    }

    /** Apoli's name for the easing. Apoli has no match for some of them. */
    public static String apoliName(int curve) {
        if (curve <= 0 || curve >= NAMES.size()) return "linear";
        String kind = KINDS.get((curve - 1) / 3);
        for (Map.Entry<String, String> e : SHORT.entrySet()) if (e.getValue().equals(kind)) kind = e.getKey();
        return "ease_" + DIRECTIONS.get((curve - 1) % 3) + "_" + kind;
    }

    public static float apply(int curve, float t) {
        if (curve <= 0 || curve >= NAMES.size() || t <= 0 || t >= 1) return t;
        int kind = (curve - 1) / 3;
        return (float) switch ((curve - 1) % 3) {
            case 0 -> in(kind, t);
            case 1 -> 1 - in(kind, 1 - t);
            default -> t < 0.5f ? in(kind, 2 * t) / 2 : 1 - in(kind, 2 - 2 * t) / 2;
        };
    }

    private static double in(int kind, double x) {
        return switch (kind) {
            case 0 -> x * x;
            case 1 -> x * x * x;
            case 2 -> x * x * x * x;
            case 3 -> x * x * x * x * x;
            case 4 -> 1 - Math.cos(x * Math.PI / 2);
            case 5 -> 1 - Math.sqrt(Math.max(0, 1 - x * x));
            case 6 -> x <= 0 ? 0 : Math.pow(2, 10 * (x - 1));
            case 7 -> Math.sin(6.5 * Math.PI * x) * Math.pow(2, 10 * (x - 1));
            case 8 -> x * x * x - x * Math.sin(x * Math.PI);
            default -> 1 - bounceOut(1 - x);
        };
    }

    private static double bounceOut(double x) {
        if (x < 4 / 11.0) return 121 * x * x / 16;
        if (x < 8 / 11.0) return 363 / 40.0 * x * x - 99 / 10.0 * x + 17 / 5.0;
        if (x < 9 / 10.0) return 4356 / 361.0 * x * x - 35442 / 1805.0 * x + 16061 / 1805.0;
        return 54 / 5.0 * x * x - 513 / 25.0 * x + 268 / 25.0;
    }
}
