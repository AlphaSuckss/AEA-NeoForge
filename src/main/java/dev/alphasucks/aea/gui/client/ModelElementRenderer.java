package dev.alphasucks.aea.gui.client;

import com.mojang.blaze3d.platform.Lighting;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.alphasucks.aea.gui.ModelElement;
import dev.overgrown.apoli.client.gui.GuiScreen;
import dev.overgrown.apoli.client.model.BedrockAnimation;
import dev.overgrown.apoli.client.model.CustomModel;
import dev.overgrown.apoli.client.render.AnimationPlayback;
import dev.overgrown.apoli.client.render.AnimationPlayer;
import dev.overgrown.apoli.client.render.CustomModelManager;
import dev.overgrown.apoli.client.render.GeometryRenderer;
import dev.overgrown.apoli.data.ModelAnimation;
import dev.overgrown.apoli.gui.GuiBox;
import dev.overgrown.apoli.power.builtin.CustomModelRenderPower.GeometryRender;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.LightTexture;
import org.joml.Vector3f;

import java.util.Arrays;
import java.util.List;
import java.util.Optional;

/** Draws an aea:model element: its layers, fitted to the box, turned toward the mouse and spun. */
public final class ModelElementRenderer {
    private static final float FILL = 0.9F;
    private static final float DEPTH = 50.0F;

    private ModelElementRenderer() {}

    /** What one element keeps between frames on one open screen. */
    public static final class State {
        private CustomModel measured;
        private final float[] bounds = new float[6];
        private int[] chosen = new int[0];
        private int[] startTick = new int[0];
    }

    public static void draw(GuiScreen screen, GuiGraphics graphics, GuiBox box, ModelElement element, State state,
                            int mouseX, int mouseY, float partialTick) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null) return;
        List<ModelElement.Layer> layers = element.layers();
        if (state.chosen.length != layers.size()) {
            state.chosen = new int[layers.size()];
            Arrays.fill(state.chosen, -1);
            state.startTick = new int[layers.size()];
        }
        CustomModel[] models = new CustomModel[layers.size()];
        CustomModel first = null;
        for (int i = 0; i < models.length; i++) {
            models[i] = CustomModelManager.get(layers.get(i).render(), false, player);
            if (first == null && models[i] != null) first = models[i];
        }
        if (first == null) return;
        if (state.measured != first) {
            measure(first, layers.get(indexOf(models, first)).render().scale(), state.bounds);
            state.measured = first;
        }

        float scale = screen.scaleOf(box);
        int x = screen.anchorX(box) + Math.round(box.offsetX() * scale);
        int y = screen.anchorY(box) + Math.round(box.offsetY() * scale);
        int width = Math.max(1, Math.round(box.width() * scale));
        int height = Math.max(1, Math.round(box.height() * scale));
        float[] b = state.bounds;
        float across = Math.max(b[3] - b[0], b[5] - b[2]);
        float tall = b[4] - b[1];
        float size = element.scale().isPresent() ? element.scale().get() * scale
            : Math.min(width * FILL / Math.max(across, 0.01F), height * FILL / Math.max(tall, 0.01F));
        float centerX = x + width / 2.0F;
        float centerY = y + height / 2.0F;

        float yaw = element.spin() * (player.tickCount + partialTick);
        float pitch = 0.0F;
        if (element.followMouse()) {
            yaw += (float) Math.atan((centerX - mouseX) / 40.0F) * 40.0F;
            pitch -= (float) Math.atan((centerY - mouseY) / 40.0F) * 20.0F;
        }

        graphics.enableScissor(x, y, x + width, y + height);
        PoseStack pose = graphics.pose();
        pose.pushPose();
        pose.translate(centerX, centerY, DEPTH);
        pose.scale(size, size, -size);
        pose.mulPose(Axis.XP.rotationDegrees(pitch));
        pose.mulPose(Axis.YP.rotationDegrees(yaw));
        pose.translate(-(b[0] + b[3]) / 2.0F, -(b[1] + b[4]) / 2.0F, -(b[2] + b[5]) / 2.0F);
        Lighting.setupForEntityInInventory();
        for (int i = 0; i < models.length; i++) {
            CustomModel model = models[i];
            if (model == null) continue;
            GeometryRender render = layers.get(i).render();
            GeometryRenderer.resetAll(model);
            animate(model, render, state, i, player, partialTick);
            GeometryRenderer.applyVisibility(model, List.of());
            GeometryRenderer.draw(render, model, pose, graphics.bufferSource(), LightTexture.FULL_BRIGHT, player);
        }
        graphics.flush();
        Lighting.setupFor3DItems();
        pose.popPose();
        graphics.disableScissor();
    }

    private static int indexOf(CustomModel[] models, CustomModel model) {
        for (int i = 0; i < models.length; i++) if (models[i] == model) return i;
        return 0;
    }

    private static void animate(CustomModel model, GeometryRender render, State state, int layer, LocalPlayer player,
                                float partialTick) {
        Optional<ModelAnimation> animations = render.animations();
        if (animations.isEmpty()) return;
        int chosen = animations.get().selectIndex(player);
        if (chosen < 0) {
            state.chosen[layer] = -1;
            return;
        }
        if (chosen != state.chosen[layer]) {
            state.chosen[layer] = chosen;
            state.startTick[layer] = player.tickCount;
        }
        ModelAnimation.Entry entry = animations.get().entries().get(chosen);
        BedrockAnimation animation = AnimationPlayer.animation(entry);
        if (animation == null) return;
        float elapsed = AnimationPlayback.elapsedSince(state.startTick[layer], player.tickCount, partialTick, entry.speed());
        float time = animation.timeFor(elapsed, entry.loop().orElse(null));
        if (time >= 0.0F) AnimationPlayer.apply(model, animation, time);
    }

    /** The model's box at rest, in blocks: min x, y, z then max x, y, z. */
    private static void measure(CustomModel model, float layerScale, float[] out) {
        GeometryRenderer.resetAll(model);
        GeometryRenderer.applyVisibility(model, List.of());
        out[0] = out[1] = out[2] = Float.POSITIVE_INFINITY;
        out[3] = out[4] = out[5] = Float.NEGATIVE_INFINITY;
        Vector3f corner = new Vector3f();
        model.root().visit(new PoseStack(), (at, path, index, cube) -> {
            for (int k = 0; k < 8; k++) {
                corner.set((k & 1) == 0 ? cube.minX : cube.maxX, (k & 2) == 0 ? cube.minY : cube.maxY,
                    (k & 4) == 0 ? cube.minZ : cube.maxZ).div(16.0F);
                at.pose().transformPosition(corner);
                out[0] = Math.min(out[0], corner.x);
                out[1] = Math.min(out[1], corner.y);
                out[2] = Math.min(out[2], corner.z);
                out[3] = Math.max(out[3], corner.x);
                out[4] = Math.max(out[4], corner.y);
                out[5] = Math.max(out[5], corner.z);
            }
        });
        if (out[0] > out[3]) {
            Arrays.fill(out, 0, 3, -0.5F);
            Arrays.fill(out, 3, 6, 0.5F);
        }
        for (int k = 0; k < 6; k++) out[k] *= layerScale;
    }
}
