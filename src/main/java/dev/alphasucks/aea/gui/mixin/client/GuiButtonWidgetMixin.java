package dev.alphasucks.aea.gui.mixin.client;

import dev.alphasucks.aea.gui.GuiButtonPayload;
import dev.alphasucks.aea.gui.GuiExtras;
import dev.overgrown.apoli.client.gui.GuiButtonWidget;
import dev.overgrown.apoli.gui.GuiElement;
import dev.overgrown.apoli.gui.GuiMenu;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.network.PacketDistributor;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Tells the server when a button with action_on_hover is hovered, and when one with action_on_right_press is right clicked. */
@Mixin(value = GuiButtonWidget.class, remap = false)
public abstract class GuiButtonWidgetMixin extends AbstractWidget {
    @Shadow @Final private GuiMenu menu;
    @Shadow @Final private int ordinal;
    @Shadow @Final private GuiElement.Button button;

    @Unique private boolean aea$hovered;

    private GuiButtonWidgetMixin(int x, int y, int width, int height, Component message) {
        super(x, y, width, height, message);
    }

    /** False on a server without AEA, which wouldn't know the payload. */
    @Unique
    private static boolean aea$canSend() {
        var connection = Minecraft.getInstance().getConnection();
        return connection != null && connection.hasChannel(GuiButtonPayload.TYPE);
    }

    @Inject(method = "sync", at = @At("TAIL"))
    private void aea$hidden(CallbackInfo ci) {
        if (!visible) aea$hovered = false;
    }

    @Inject(method = "draw", at = @At("HEAD"))
    private void aea$hover(GuiGraphics graphics, int mouseX, int mouseY, CallbackInfo ci) {
        GuiExtras.ButtonActions actions = GuiExtras.buttonActions(button);
        if (actions == null || actions.onHover().isEmpty()) return;
        boolean hovered = visible && (isMouseOver(mouseX, mouseY)
            || isFocused() && Minecraft.getInstance().getLastInputType().isKeyboard());
        if (hovered && !aea$hovered && aea$canSend()) {
            PacketDistributor.sendToServer(new GuiButtonPayload(menu.containerId, ordinal, false));
        }
        aea$hovered = hovered;
    }

    @Inject(method = "mouseClicked", at = @At("HEAD"), cancellable = true)
    private void aea$rightPress(double mouseX, double mouseY, int buttonIndex, CallbackInfoReturnable<Boolean> cir) {
        if (buttonIndex != 1) return;
        GuiExtras.ButtonActions actions = GuiExtras.buttonActions(button);
        if (actions == null || actions.onRightPress().isEmpty() || !isMouseOver(mouseX, mouseY) || !aea$canSend()) return;
        playDownSound(Minecraft.getInstance().getSoundManager());
        PacketDistributor.sendToServer(new GuiButtonPayload(menu.containerId, ordinal, true));
        cir.setReturnValue(true);
    }
}
