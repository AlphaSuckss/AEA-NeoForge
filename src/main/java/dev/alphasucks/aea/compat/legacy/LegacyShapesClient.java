package dev.alphasucks.aea.compat.legacy;

import dev.overgrown.apoli.client.disguise.ClientDisguiseManager;
import dev.overgrown.apoli.entity.disguise.DisguiseData;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.player.Player;

/** Client half of {@link LegacyShapes}: only loaded on the client. */
final class LegacyShapesClient {
    private LegacyShapesClient() {}

    static boolean flies(Player p) {
        DisguiseData d = ClientDisguiseManager.get(p.getId());
        return d != null && !d.isPlayerDisguise() && BuiltInRegistries.ENTITY_TYPE.getOptional(d.entityTypeId()).map(t -> t.is(LegacyShapes.FLYING)).orElse(false);
    }
}
