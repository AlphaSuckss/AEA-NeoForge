package dev.alphasucks.aea.mixin.common;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import dev.alphasucks.aea.scale.ExtraScales;
import dev.alphasucks.aea.scale.ScaleCurve;
import dev.alphasucks.aea.scale.ScaleSettings;
import dev.alphasucks.aea.scale.ScaleStateExtras;
import dev.overgrown.apoli.scale.ScaleEasing;
import dev.overgrown.apoli.scale.ScaleState;
import dev.overgrown.apoli.scale.ScaleType;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.entity.Entity;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ScaleState.class)
public abstract class ScaleStateMixin implements ScaleStateExtras {
    @Shadow private float[] from;
    @Shadow private short[] ticks;
    @Shadow private short[] total;
    @Shadow private float[] cache;
    @Shadow private float[] own;
    @Shadow @Final private Entity owner;

    @Unique private ScaleSettings aea$settings;

    @Override
    public @Nullable ScaleSettings aea$settings() {
        return aea$settings;
    }

    @Override
    public ScaleSettings aea$settingsOrCreate() {
        if (aea$settings == null) aea$settings = new ScaleSettings();
        return aea$settings;
    }

    @Override
    public void aea$setSettings(@Nullable ScaleSettings settings) {
        aea$settings = settings;
    }

    @Override
    public float aea$from(ScaleType type) {
        return from == null ? ScaleState.DEFAULT : from[type.index()];
    }

    @Override
    public int aea$ticks(ScaleType type) {
        return ticks == null ? 0 : ticks[type.index()];
    }

    /** Apoli skips saving, copying and syncing a default state. */
    @ModifyReturnValue(method = "isDefault", at = @At("RETURN"))
    private boolean aea$keepSettings(boolean original) {
        return original && (aea$settings == null || aea$settings.isEmpty());
    }

    @Inject(method = "set", at = @At("HEAD"))
    private void aea$setCurve(ScaleType type, float target, int overTicks, ScaleEasing ease, CallbackInfo ci) {
        if (aea$settings != null) aea$settings.onSet(type.index());
    }

    @WrapOperation(method = "tick", at = @At(value = "INVOKE", target = "Ldev/overgrown/apoli/scale/ScaleEasing;apply(F)F"))
    private float aea$applyCurve(ScaleEasing easing, float t, Operation<Float> original, @Local(ordinal = 0) int index) {
        int curve = aea$settings == null ? 0 : aea$settings.curve(index);
        return curve == 0 ? original.call(easing, t) : ScaleCurve.apply(curve, t);
    }

    @Inject(method = "storeCache", at = @At("HEAD"))
    private void aea$applyModifiers(long gameTime, int generation, float partial, boolean perTick, CallbackInfo ci) {
        if (aea$settings != null) aea$settings.recompute(own, cache);
        ExtraScales.onResolved(owner, cache);
    }

    @Inject(method = "save", at = @At("RETURN"))
    private void aea$saveSettings(CompoundTag tag, CallbackInfo ci) {
        if (aea$settings != null && !aea$settings.isEmpty()) tag.put(ScaleSettings.NBT, aea$settings.save());
    }

    @Inject(method = "copyFrom", at = @At("RETURN"))
    private void aea$copySettings(@Nullable ScaleState other, CallbackInfo ci) {
        ScaleSettings settings = other == null ? null : ((ScaleStateExtras) (Object) other).aea$settings();
        if (settings != null && !settings.isEmpty()) aea$settings = settings.copy();
    }

    @Inject(method = "write", at = @At("RETURN"))
    private void aea$writeSettings(FriendlyByteBuf buf, CallbackInfo ci) {
        ScaleSettings.write(buf, aea$settings, total);
    }

    @Inject(method = "read", at = @At("RETURN"))
    private void aea$readSettings(FriendlyByteBuf buf, CallbackInfo ci) {
        aea$settings = ScaleSettings.read(buf);
    }
}
