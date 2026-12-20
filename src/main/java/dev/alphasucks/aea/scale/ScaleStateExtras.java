package dev.alphasucks.aea.scale;

import dev.overgrown.apoli.scale.ScaleType;
import org.jetbrains.annotations.Nullable;

/** Added to Apoli's {@link dev.overgrown.apoli.scale.ScaleState}. */
public interface ScaleStateExtras {
    @Nullable ScaleSettings aea$settings();

    ScaleSettings aea$settingsOrCreate();

    void aea$setSettings(@Nullable ScaleSettings settings);

    /** The scale the running change started from. */
    float aea$from(ScaleType type);

    int aea$ticks(ScaleType type);
}
