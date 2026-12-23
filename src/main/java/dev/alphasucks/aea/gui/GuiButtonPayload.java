package dev.alphasucks.aea.gui;

import dev.alphasucks.aea.AEA;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Sent when the mouse or keyboard focus enters a GUI button (rightPress false) or the button is right clicked. */
public record GuiButtonPayload(int container, int button, boolean rightPress) implements CustomPacketPayload {
    public static final Type<GuiButtonPayload> TYPE = new Type<>(AEA.id("gui_button"));
    public static final StreamCodec<ByteBuf, GuiButtonPayload> CODEC = StreamCodec.composite(
        ByteBufCodecs.VAR_INT, GuiButtonPayload::container,
        ByteBufCodecs.VAR_INT, GuiButtonPayload::button,
        ByteBufCodecs.BOOL, GuiButtonPayload::rightPress,
        GuiButtonPayload::new);

    @Override
    public Type<GuiButtonPayload> type() {
        return TYPE;
    }
}
