package dev.alphasucks.aea.scale;

import dev.overgrown.apoli.scale.ScaleEasing;
import dev.overgrown.apoli.scale.ScaleState;
import dev.overgrown.apoli.scale.ScaleType;
import dev.overgrown.apoli.scale.ScaleTypeCodec;
import dev.overgrown.apoli.scale.ScaleTypes;
import dev.overgrown.apoli.scale.Scales;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

/**
 * What Pehkui keeps per entity and scale type besides the scale itself: the delay, easing, persistence and modifiers
 * set with {@code /scale}. Kept on Apoli's {@link ScaleState} and saved with the entity.
 */
public final class ScaleSettings {
    public static final String NBT = "aea:scale_settings";
    private static final String MULTIPLIER = "_multiplier", DIVISOR = "_divisor";
    private static final ScaleType[] NONE = new ScaleType[0];

    private static final class Entry {
        @Nullable Integer delay;
        @Nullable Integer easing;
        @Nullable Boolean persist;
        /** Null while the type has its own modifiers. */
        @Nullable Set<String> modifiers;
        ScaleType[] multipliers = NONE, divisors = NONE;

        boolean isEmpty() {
            return delay == null && easing == null && persist == null && modifiers == null;
        }
    }

    private final Map<String, Entry> entries = new TreeMap<>();
    /** The entries with changed modifiers, by type index. Null when there are none. */
    private Entry @Nullable [] changed;
    /** The easing of each type's running change, by type index. */
    private byte[] curves;
    private byte nextCurve;
    private byte[] visited;

    // ---- access ----

    public static @Nullable ScaleSettings of(Entity entity) {
        ScaleState state = Scales.stateOf(entity);
        return state == null ? null : ((ScaleStateExtras) (Object) state).aea$settings();
    }

    public static ScaleSettings orCreate(Entity entity) {
        return ((ScaleStateExtras) (Object) Scales.stateOrCreate(entity)).aea$settingsOrCreate();
    }

    /** One key for every spelling of a type: {@code pehkui:width}, {@code apoli:width} and {@code width}. */
    private static String key(ResourceLocation id) {
        ScaleType type = ScaleTypeCodec.resolve(id);
        return type != null ? type.id().toString() : "pehkui:" + id.getPath();
    }

    private @Nullable Entry get(ResourceLocation id) {
        return entries.get(key(id));
    }

    private Entry edit(ResourceLocation id) {
        return entries.computeIfAbsent(key(id), k -> new Entry());
    }

    private void prune() {
        entries.values().removeIf(Entry::isEmpty);
        changed = null;
        entries.forEach((id, e) -> {
            ScaleType type = e.modifiers == null ? null : ScaleTypes.get(ResourceLocation.parse(id));
            if (type == null) return;
            if (changed == null) changed = new Entry[ScaleTypes.count()];
            changed[type.index()] = e;
        });
    }

    public boolean isEmpty() {
        return entries.isEmpty();
    }

    public @Nullable Integer delay(ResourceLocation id) {
        Entry e = get(id);
        return e == null ? null : e.delay;
    }

    public void setDelay(ResourceLocation id, @Nullable Integer ticks) {
        edit(id).delay = ticks;
        prune();
    }

    public @Nullable Integer easing(ResourceLocation id) {
        Entry e = get(id);
        return e == null ? null : e.easing;
    }

    public void setEasing(ResourceLocation id, @Nullable Integer curve) {
        edit(id).easing = curve;
        prune();
    }

    public @Nullable Boolean persist(ResourceLocation id) {
        Entry e = get(id);
        return e == null ? null : e.persist;
    }

    public void setPersist(ResourceLocation id, @Nullable Boolean persist) {
        edit(id).persist = persist;
        prune();
    }

    /** Back to defaults for one type, keeping whether it persists, like Pehkui's reset. */
    public void reset(ResourceLocation id) {
        Entry e = get(id);
        if (e == null) return;
        e.delay = null;
        e.easing = null;
        setModifiers(id, null);
    }

    public void resetAll() {
        for (Entry e : entries.values()) {
            e.delay = null;
            e.easing = null;
            e.modifiers = null;
        }
        prune();
    }

    // ---- modifiers ----

    /** Whether {@code width_multiplier}, {@code motion_divisor} and so on names a modifier. */
    public static boolean isModifier(String name) {
        return name.equals("identity") || name.equals("reach" + MULTIPLIER) || parent(name) != null;
    }

    private static @Nullable ScaleType parent(String modifier) {
        String path = modifier.endsWith(MULTIPLIER) ? modifier.substring(0, modifier.length() - MULTIPLIER.length())
            : modifier.endsWith(DIVISOR) ? modifier.substring(0, modifier.length() - DIVISOR.length()) : "";
        return path.isEmpty() ? null : ScaleTypeCodec.resolve(ResourceLocation.fromNamespaceAndPath("pehkui", path));
    }

    public static Set<String> defaultModifiers(ResourceLocation id) {
        Set<String> out = new LinkedHashSet<>();
        ScaleType type = ScaleTypeCodec.resolve(id);
        if (type == null) return out;
        for (ScaleType t : type.multipliers()) out.add(t.id().getPath() + MULTIPLIER);
        for (ScaleType t : type.divisors()) out.add(t.id().getPath() + DIVISOR);
        return out;
    }

    public static Set<String> modifiers(@Nullable ScaleSettings settings, ResourceLocation id) {
        Entry e = settings == null ? null : settings.get(id);
        return e == null || e.modifiers == null ? defaultModifiers(id) : new LinkedHashSet<>(e.modifiers);
    }

    public void setModifiers(ResourceLocation id, @Nullable Set<String> modifiers) {
        Entry e = edit(id);
        e.modifiers = modifiers == null || modifiers.equals(defaultModifiers(id)) ? null : modifiers;
        List<ScaleType> multipliers = new ArrayList<>(), divisors = new ArrayList<>();
        if (e.modifiers != null) {
            ScaleType self = ScaleTypeCodec.resolve(id);
            for (String name : e.modifiers) {
                ScaleType parent = parent(name);
                if (parent != null && parent != self) (name.endsWith(DIVISOR) ? divisors : multipliers).add(parent);
            }
        }
        e.multipliers = multipliers.toArray(NONE);
        e.divisors = divisors.toArray(NONE);
        prune();
    }

    /** Replaces Apoli's finished scales when a type has changed modifiers. {@code own} holds each type's own scale. */
    public void recompute(float[] own, float[] out) {
        if (changed == null) return;
        if (visited == null || visited.length != out.length) visited = new byte[out.length];
        Arrays.fill(visited, (byte) 0);
        for (int i = 0; i < out.length; i++) resolve(i, own, out);
    }

    private float resolve(int i, float[] own, float[] out) {
        if (visited[i] == 2) return out[i];
        if (visited[i] == 1) return own[i]; // Two types that modify each other: stop at the type's own scale.
        visited[i] = 1;
        ScaleType type = ScaleTypes.byIndex(i);
        Entry e = changed[i];
        float v = own[i];
        for (ScaleType t : e != null ? e.multipliers : type.multipliers()) v *= resolve(t.index(), own, out);
        for (ScaleType t : e != null ? e.divisors : type.divisors()) {
            float f = resolve(t.index(), own, out);
            if (f != 0) v /= f;
        }
        visited[i] = 2;
        return out[i] = ScaleState.clamp(v);
    }

    // ---- easing ----

    /** Changes a scale over {@code ticks} with one of Pehkui's easings, including those Apoli doesn't have. */
    public static void change(Entity entity, ScaleType type, float value, int ticks, int curve) {
        if (curve > 0 && ticks > 0) orCreate(entity).nextCurve = (byte) curve;
        ScaleEasing easing = ScaleEasing.LINEAR;
        String name = ScaleCurve.apoliName(curve);
        for (ScaleEasing e : ScaleEasing.values()) if (e.getSerializedName().equals(name)) easing = e;
        Scales.set(entity, type, value, Math.max(0, ticks), easing);
    }

    public void onSet(int index) {
        if (nextCurve != 0 && curves == null) curves = new byte[ScaleTypes.count()];
        if (curves != null) curves[index] = nextCurve;
        nextCurve = 0;
    }

    /** The easing of the running change, or 0 to use Apoli's. */
    public int curve(int index) {
        return curves == null ? 0 : curves[index];
    }

    // ---- saving and syncing ----

    public CompoundTag save() {
        CompoundTag out = new CompoundTag();
        entries.forEach((id, e) -> {
            CompoundTag tag = new CompoundTag();
            if (e.delay != null) tag.putInt("delay", e.delay);
            if (e.easing != null) tag.putString("easing", ScaleCurve.name(e.easing));
            if (e.persist != null) tag.putBoolean("persist", e.persist);
            if (e.modifiers != null) {
                ListTag list = new ListTag();
                for (String m : e.modifiers) list.add(StringTag.valueOf(m));
                tag.put("modifiers", list);
            }
            out.put(id, tag);
        });
        return out;
    }

    public void load(CompoundTag saved) {
        entries.clear();
        for (String key : saved.getAllKeys()) {
            ResourceLocation id = ResourceLocation.tryParse(key);
            if (id == null) continue;
            CompoundTag tag = saved.getCompound(key);
            Entry e = edit(id);
            if (tag.contains("delay", Tag.TAG_ANY_NUMERIC)) e.delay = tag.getInt("delay");
            if (tag.contains("easing", Tag.TAG_STRING)) e.easing = Math.max(0, ScaleCurve.byName(tag.getString("easing")));
            if (tag.contains("persist", Tag.TAG_ANY_NUMERIC)) e.persist = tag.getBoolean("persist");
            if (tag.contains("modifiers", Tag.TAG_LIST)) {
                Set<String> modifiers = new LinkedHashSet<>();
                for (Tag m : tag.getList("modifiers", Tag.TAG_STRING)) modifiers.add(m.getAsString());
                setModifiers(id, modifiers);
            }
        }
        prune();
    }

    /** Clients only need what changes how the scale looks: the modifiers, and the easings in use. */
    public static void write(FriendlyByteBuf buf, @Nullable ScaleSettings settings, short @Nullable [] running) {
        List<Map.Entry<String, Entry>> modified = new ArrayList<>();
        if (settings != null) for (Map.Entry<String, Entry> e : settings.entries.entrySet()) if (e.getValue().modifiers != null) modified.add(e);
        buf.writeCollection(modified, (b, e) -> {
            b.writeUtf(e.getKey());
            b.writeCollection(e.getValue().modifiers, FriendlyByteBuf::writeUtf);
        });
        int count = 0;
        boolean easings = settings != null && settings.curves != null && running != null;
        if (easings) for (int i = 0; i < running.length; i++) if (running[i] != 0 && settings.curves[i] != 0) count++;
        buf.writeVarInt(count);
        if (count > 0) for (int i = 0; i < running.length; i++) {
            if (running[i] == 0 || settings.curves[i] == 0) continue;
            buf.writeVarInt(i);
            buf.writeByte(settings.curves[i]);
        }
    }

    public static @Nullable ScaleSettings read(FriendlyByteBuf buf) {
        if (!buf.isReadable()) return null;
        ScaleSettings out = new ScaleSettings();
        for (int n = buf.readVarInt(); n > 0; n--) {
            ResourceLocation id = ResourceLocation.tryParse(buf.readUtf());
            Set<String> modifiers = buf.readCollection(LinkedHashSet::new, FriendlyByteBuf::readUtf);
            if (id != null) out.setModifiers(id, modifiers);
        }
        for (int n = buf.readVarInt(); n > 0; n--) {
            int index = buf.readVarInt();
            byte curve = buf.readByte();
            if (out.curves == null) out.curves = new byte[ScaleTypes.count()];
            if (index >= 0 && index < out.curves.length) out.curves[index] = curve;
        }
        return out.isEmpty() && out.curves == null ? null : out;
    }

    public ScaleSettings copy() {
        ScaleSettings out = new ScaleSettings();
        out.load(save());
        return out;
    }
}
