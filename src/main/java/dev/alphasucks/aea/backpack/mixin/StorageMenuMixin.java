package dev.alphasucks.aea.backpack.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.alphasucks.aea.backpack.BackpackPower;
import dev.alphasucks.aea.backpack.OpenBackpack;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.p3pp3rf1y.sophisticatedbackpacks.common.gui.BackpackContainer;
import net.p3pp3rf1y.sophisticatedcore.common.gui.StorageContainerMenuBase;
import net.p3pp3rf1y.sophisticatedcore.upgrades.IUpgradeItem;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Read-only backpacks from aea:open_backpack can't be changed at all, and an aea:backpack power with "lock_upgrades"
 * keeps its upgrade slots as they are.
 */
@Mixin(value = StorageContainerMenuBase.class, remap = false)
public abstract class StorageMenuMixin extends AbstractContainerMenu {
    @Shadow protected abstract boolean isUpgradeSlot(int slot);
    @Shadow @Final protected Player player;

    private StorageMenuMixin(MenuType<?> type, int id) {
        super(type, id);
    }

    private boolean aea$lockedUpgrades(Player player) {
        if (!((Object) this instanceof BackpackContainer backpack)) return false;
        try {
            BackpackPower.Config cfg = BackpackPower.configOf(backpack.getBackpackContext().getBackpackWrapper(player).getBackpack());
            return cfg != null && cfg.lockUpgrades();
        } catch (RuntimeException e) {
            return false;
        }
    }

    @Inject(method = "clicked", at = @At("HEAD"), cancellable = true)
    private void aea$clicked(int slot, int button, ClickType type, Player player, CallbackInfo ci) {
        boolean readOnly = OpenBackpack.readOnly(this);
        if (!readOnly && !(slot >= 0 && isUpgradeSlot(slot) && aea$lockedUpgrades(player))) return;
        ci.cancel();
        if (!player.level().isClientSide) sendAllDataToRemote();
    }

    @Inject(method = "quickMoveStack", at = @At("HEAD"), cancellable = true)
    private void aea$quickMove(Player player, int slot, CallbackInfoReturnable<ItemStack> cir) {
        if (OpenBackpack.readOnly(this)) {
            cir.setReturnValue(ItemStack.EMPTY);
            return;
        }
        if (slot < 0 || slot >= slots.size()) return;
        boolean upgrade = isUpgradeSlot(slot) || getSlot(slot).getItem().getItem() instanceof IUpgradeItem<?>;
        if (upgrade && aea$lockedUpgrades(player)) cir.setReturnValue(ItemStack.EMPTY);
    }

    /** A double click gathers matching items from every slot, upgrade slots too. */
    @ModifyReturnValue(method = "canTakeItemForPickAll", at = @At("RETURN"))
    private boolean aea$pickAll(boolean original, ItemStack stack, Slot slot) {
        return original && !(isUpgradeSlot(slot.index) && aea$lockedUpgrades(player));
    }

    @Inject(method = "handlePacket", at = @At("HEAD"), cancellable = true)
    private void aea$packet(CompoundTag data, CallbackInfo ci) {
        if (OpenBackpack.readOnly(this)) ci.cancel();
    }
}
