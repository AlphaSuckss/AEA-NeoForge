package dev.alphasucks.aea.dummy;

import dev.alphasucks.aea.AEA;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

import java.util.List;

/** The lines shown under a target dummy's damage number for one player. */
public record DummyLinesPayload(int dummy, List<Component> lines) implements CustomPacketPayload {
    public static final Type<DummyLinesPayload> TYPE = new Type<>(AEA.id("dummy_lines"));
    public static final StreamCodec<RegistryFriendlyByteBuf, DummyLinesPayload> CODEC = StreamCodec.composite(
        ByteBufCodecs.VAR_INT, DummyLinesPayload::dummy,
        ComponentSerialization.STREAM_CODEC.apply(ByteBufCodecs.list(8)), DummyLinesPayload::lines,
        DummyLinesPayload::new);

    @Override
    public Type<DummyLinesPayload> type() {
        return TYPE;
    }
}
