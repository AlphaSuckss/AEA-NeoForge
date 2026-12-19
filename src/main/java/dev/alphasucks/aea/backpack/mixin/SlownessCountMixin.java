package dev.alphasucks.aea.backpack.mixin;

import dev.alphasucks.aea.backpack.BackpackPower;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import net.p3pp3rf1y.sophisticatedbackpacks.common.CommonEventHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Power backpacks don't count toward the mod's too-many-backpacks slowness. */
@Mixin(value = CommonEventHandler.class, remap = false)
public abstract class SlownessCountMixin {
    @Inject(method = "onWorldTick", at = @At("HEAD"))
    private void aea$start(LevelTickEvent.Post event, CallbackInfo ci) {
        BackpackPower.COUNTING.set(Boolean.TRUE);
    }

    @Inject(method = "onWorldTick", at = @At("RETURN"))
    private void aea$end(LevelTickEvent.Post event, CallbackInfo ci) {
        BackpackPower.COUNTING.set(Boolean.FALSE);
    }
}
