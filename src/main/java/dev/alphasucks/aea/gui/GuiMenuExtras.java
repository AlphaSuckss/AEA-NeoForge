package dev.alphasucks.aea.gui;

import net.minecraft.server.level.ServerPlayer;

/** Added to Apoli's GuiMenu by GuiMenuMixin. */
public interface GuiMenuExtras {
    void aea$buttonAction(ServerPlayer clicker, int button, boolean rightPress);
}
