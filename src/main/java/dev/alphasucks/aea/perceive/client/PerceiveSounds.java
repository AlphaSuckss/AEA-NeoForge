package dev.alphasucks.aea.perceive.client;

import dev.alphasucks.aea.mixin.client.LivingEntitySoundsInvoker;
import dev.alphasucks.aea.mixin.client.MobSoundsInvoker;
import dev.alphasucks.aea.perceive.PerceiveAsPower;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.client.event.sound.PlaySoundEvent;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * aea:perceive_as "sounds": an entity's idle, hurt and death sounds are swapped for its stand-in's. Only sounds played
 * where a perceived entity stands are looked at.
 */
final class PerceiveSounds {
    private enum Kind { AMBIENT, HURT, DEATH }

    private PerceiveSounds() {}

    static void onPlaySound(PlaySoundEvent event) {
        if (!PerceiveClient.anySounds()) return;
        SoundInstance sound = event.getSound();
        ClientLevel level = Minecraft.getInstance().level;
        if (sound == null || level == null || sound.isRelative()) return;
        ResourceLocation id = sound.getLocation();
        AABB box = new AABB(sound.getX() - 0.5, sound.getY() - 0.5, sound.getZ() - 0.5,
            sound.getX() + 0.5, sound.getY() + 0.5, sound.getZ() + 0.5);
        List<Entity> near = level.getEntities((Entity) null, box, e -> e instanceof LivingEntity);
        for (int i = 0; i < near.size(); i++) {
            LivingEntity real = (LivingEntity) near.get(i);
            PerceiveAsPower.Config config = PerceiveClient.perceived(real);
            if (config == null || !config.sounds()) continue;
            Kind kind = kind(real, id);
            if (kind == null) continue;
            Entity standIn = PerceiveClient.standInOf(real, config);
            if (!(standIn instanceof LivingEntity living)) continue;
            SoundEvent replacement = sound(living, kind);
            event.setSound(replacement == null ? null : new SimpleSoundInstance(replacement, sound.getSource(),
                ((LivingEntitySoundsInvoker) living).aea$getSoundVolume(), living.getVoicePitch(),
                level.getRandom(), sound.getX(), sound.getY(), sound.getZ()));
            return;
        }
    }

    @Nullable
    private static Kind kind(LivingEntity real, ResourceLocation id) {
        for (Kind kind : Kind.values()) {
            SoundEvent made = sound(real, kind);
            if (made != null && made.getLocation().equals(id)) return kind;
        }
        return null;
    }

    @Nullable
    private static SoundEvent sound(LivingEntity entity, Kind kind) {
        try {
            return switch (kind) {
                case AMBIENT -> entity instanceof Mob mob ? ((MobSoundsInvoker) mob).aea$getAmbientSound() : null;
                case HURT -> ((LivingEntitySoundsInvoker) entity).aea$getHurtSound(entity.damageSources().generic());
                case DEATH -> ((LivingEntitySoundsInvoker) entity).aea$getDeathSound();
            };
        } catch (RuntimeException e) {
            return null;
        }
    }
}
