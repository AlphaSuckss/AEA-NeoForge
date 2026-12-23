package dev.alphasucks.aea.gui.mixin;

import dev.alphasucks.aea.gui.GuiExtras;
import dev.alphasucks.aea.gui.GuiMenuExtras;
import dev.overgrown.apoli.action.EntityAction;
import dev.overgrown.apoli.gui.GuiElement;
import dev.overgrown.apoli.gui.GuiLayout;
import dev.overgrown.apoli.gui.GuiMenu;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

/** Runs a button's action_on_hover and action_on_right_press on the server, with the same checks as a press. */
@Mixin(value = GuiMenu.class, remap = false)
public abstract class GuiMenuMixin implements GuiMenuExtras {
    @Shadow @Final private GuiLayout layout;
    @Shadow @Final private ServerPlayer owner;
    @Shadow @Final private long[] readyAt;
    @Shadow private boolean closing;

    @Shadow public abstract GuiElement.Button button(int ordinal);

    @Shadow public abstract boolean isVisible(int element);

    @Shadow public abstract boolean isEnabled(int element);

    @Shadow private boolean ready(int ordinal) {
        throw new AssertionError();
    }

    @Shadow private void runNamed(EntityAction action) {
        throw new AssertionError();
    }

    @Override
    public void aea$buttonAction(ServerPlayer clicker, int ordinal, boolean rightPress) {
        if (owner == null || clicker != owner || closing || ordinal < 0 || ordinal >= layout.buttonCount()) return;
        GuiElement.Button button = button(ordinal);
        GuiExtras.ButtonActions actions = GuiExtras.buttonActions(button);
        if (actions == null) return;
        int element = layout.buttonElement(ordinal);
        if (!isVisible(element)) return;
        if (!rightPress) {
            actions.onHover().ifPresent(this::runNamed);
            return;
        }
        if (actions.onRightPress().isEmpty() || !isEnabled(element) || !ready(ordinal)) return;
        readyAt[ordinal] = owner.level().getGameTime() + button.cooldown().evalInt(owner);
        runNamed(actions.onRightPress().get());
    }
}
