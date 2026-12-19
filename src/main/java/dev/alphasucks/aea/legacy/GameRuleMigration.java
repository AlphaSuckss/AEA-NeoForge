package dev.alphasucks.aea.legacy;

import dev.alphasucks.aea.AEA;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.world.level.storage.LevelResource;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.server.ServerAboutToStartEvent;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;

/**
 * Data pack gamerules are Apoli's now. Worlds that set them through AEA saved the values in aea_gamerules.dat; this
 * copies the ones Apoli doesn't have yet into apoli_gamerules.dat before the world loads, then sets the old file aside.
 */
public final class GameRuleMigration {
    private GameRuleMigration() {}

    public static void register() {
        NeoForge.EVENT_BUS.addListener((ServerAboutToStartEvent e) -> migrate(e.getServer().getWorldPath(LevelResource.ROOT).resolve("data")));
    }

    private static void migrate(Path dir) {
        Path old = dir.resolve("aea_gamerules.dat");
        if (!Files.isRegularFile(old)) return;
        Path target = dir.resolve("apoli_gamerules.dat");
        try {
            CompoundTag from = NbtIo.readCompressed(old, NbtAccounter.unlimitedHeap());
            CompoundTag to = Files.isRegularFile(target) ? NbtIo.readCompressed(target, NbtAccounter.unlimitedHeap()) : new CompoundTag();
            CompoundTag fromData = from.getCompound("data");
            CompoundTag toData = to.getCompound("data");
            int copied = 0;
            for (String key : fromData.getAllKeys()) {
                if (toData.contains(key)) continue;
                toData.putInt(key, fromData.getInt(key));
                copied++;
            }
            to.put("data", toData);
            if (!to.contains("DataVersion") && from.contains("DataVersion")) to.putInt("DataVersion", from.getInt("DataVersion"));
            NbtIo.writeCompressed(to, target);
            Files.move(old, dir.resolve("aea_gamerules.dat.migrated"), StandardCopyOption.REPLACE_EXISTING);
            AEA.LOGGER.info("[AEA] Moved {} data pack gamerule value(s) from aea_gamerules.dat to Apoli's apoli_gamerules.dat.", copied);
        } catch (Exception ex) {
            AEA.LOGGER.warn("[AEA] Could not move data pack gamerule values to Apoli; they are back at their defaults.", ex);
        }
    }
}
