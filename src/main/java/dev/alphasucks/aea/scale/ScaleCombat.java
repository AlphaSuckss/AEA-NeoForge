package dev.alphasucks.aea.scale;

import dev.alphasucks.aea.AEA;
import dev.overgrown.apoli.scale.ScaleEffects;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModList;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.stream.Stream;

/**
 * The attack, defense and mining_speed scales, from both apoli:scale and /scale. Apoli for NeoForge has
 * ScaleEffects but nothing calls it, so these scales did nothing. Damage is applied after Apoli's modify_damage and
 * before armor, and break speed is multiplied, as Apoli for Fabric does it. Stays off with Pehkui installed, or when
 * the installed Apoli calls ScaleEffects itself, so nothing counts twice.
 */
public final class ScaleCombat {
    private ScaleCombat() {}

    private static final String EFFECTS = "dev/overgrown/apoli/scale/ScaleEffects";
    private static volatile boolean active;

    public static void register(IEventBus modBus) {
        modBus.addListener(FMLCommonSetupEvent.class, e -> {
            active = decide();
            if (active) AEA.LOGGER.info("[AEA] Applying the attack, defense and mining_speed scales, which this Apoli leaves unused.");
        });
        NeoForge.EVENT_BUS.addListener(EventPriority.LOW, LivingIncomingDamageEvent.class, ScaleCombat::onDamage);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOW, PlayerEvent.BreakSpeed.class, ScaleCombat::onBreakSpeed);
    }

    private static void onDamage(LivingIncomingDamageEvent event) {
        if (!active) return;
        LivingEntity target = event.getEntity();
        if (target.level().isClientSide()) return;
        LivingEntity attacker = event.getSource().getEntity() instanceof LivingEntity living ? living : null;
        if (ScaleEffects.untouched(attacker) && ScaleEffects.untouched(target)) return;
        float amount = event.getAmount();
        float scaled = ScaleEffects.damage(attacker, target, amount);
        if (scaled != amount) event.setAmount(scaled);
    }

    private static void onBreakSpeed(PlayerEvent.BreakSpeed event) {
        if (!active || ScaleEffects.untouched(event.getEntity())) return;
        event.setNewSpeed(ScaleEffects.miningSpeed(event.getEntity(), event.getNewSpeed()));
    }

    private static boolean decide() {
        if (ModList.get().isLoaded("pehkui")) return false;
        var info = ModList.get().getModFileById("apoli");
        if (info == null) return false;
        Path root = info.getFile().findResource("dev", "overgrown", "apoli");
        if (!Files.isDirectory(root)) return true;
        byte[] needle = EFFECTS.getBytes(StandardCharsets.UTF_8);
        try (Stream<Path> files = Files.walk(root)) {
            boolean called = files.filter(p -> p.toString().endsWith(".class") && !p.getFileName().toString().startsWith("ScaleEffects"))
                .anyMatch(p -> contains(p, needle));
            if (called) AEA.LOGGER.info("[AEA] This Apoli applies the attack, defense and mining_speed scales itself, so AEA leaves them to it.");
            return !called;
        } catch (IOException | RuntimeException e) {
            AEA.LOGGER.warn("[AEA] Couldn't check whether Apoli applies the attack and defense scales itself, so AEA applies them: {}", e.toString());
            return true;
        }
    }

    private static boolean contains(Path file, byte[] needle) {
        byte[] bytes;
        try {
            bytes = Files.readAllBytes(file);
        } catch (IOException e) {
            return false;
        }
        outer:
        for (int i = 0, end = bytes.length - needle.length; i <= end; i++) {
            for (int j = 0; j < needle.length; j++) if (bytes[i + j] != needle[j]) continue outer;
            return true;
        }
        return false;
    }
}
