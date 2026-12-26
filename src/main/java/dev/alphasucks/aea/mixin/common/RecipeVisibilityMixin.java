package dev.alphasucks.aea.mixin.common;

import dev.alphasucks.aea.recipe.RecipeVisibility;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientboundUpdateRecipesPacket;
import net.minecraft.server.network.ServerCommonPacketListenerImpl;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** Every recipe list sent to a player passes here, on login and after {@code /reload} alike. */
@Mixin(ServerCommonPacketListenerImpl.class)
public abstract class RecipeVisibilityMixin {
    @ModifyVariable(method = "send(Lnet/minecraft/network/protocol/Packet;Lnet/minecraft/network/PacketSendListener;)V",
        at = @At("HEAD"), argsOnly = true)
    private Packet<?> aea$hideRecipes(Packet<?> packet) {
        return packet instanceof ClientboundUpdateRecipesPacket recipes && (Object) this instanceof ServerGamePacketListenerImpl connection
            ? RecipeVisibility.filter(connection, recipes) : packet;
    }
}
