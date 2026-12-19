package dev.alphasucks.aea.dummy.client;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.alphasucks.aea.dummy.DummyLinesPayload;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FastColor;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * Client side of aeaDummyPowers. The lines arrive just before their damage number: they wait here until the number's
 * message is handled, then go to the particle it makes.
 */
public final class DummyClient {
    private static final int MAX_PENDING = 32;
    private static final float SCALE = 0.75F;
    private static final Int2ObjectOpenHashMap<List<Component>> PENDING = new Int2ObjectOpenHashMap<>();
    private static List<Component> next;

    private DummyClient() {}

    public static void accept(DummyLinesPayload payload) {
        if (PENDING.size() >= MAX_PENDING) PENDING.clear();
        PENDING.put(payload.dummy(), payload.lines());
    }

    public static void take(int dummy) {
        next = PENDING.isEmpty() ? null : PENDING.remove(dummy);
    }

    public static void clearNext() {
        next = null;
    }

    /** The lines for the particle being made now, once. */
    public static @Nullable List<Component> next() {
        List<Component> lines = next;
        next = null;
        return lines;
    }

    public static void draw(List<Component> lines, PoseStack pose, MultiBufferSource buffer, int light, float alpha) {
        if (alpha <= 0.02F) return;
        Font font = Minecraft.getInstance().font;
        int a = Math.max(4, (int) (alpha * 255)) << 24;
        pose.pushPose();
        pose.translate(0, 10, 0);
        pose.scale(SCALE, SCALE, SCALE);
        for (int i = 0; i < lines.size(); i++) {
            Component line = lines.get(i);
            float x = 0.5F - font.width(line) / 2F;
            font.drawInBatch(line, x, i * 10, a | 0xFFFFFF, true, pose.last().pose(), buffer,
                Font.DisplayMode.NORMAL, 0, light);
        }
        pose.popPose();
    }
}
