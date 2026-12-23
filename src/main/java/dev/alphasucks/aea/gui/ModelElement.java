package dev.alphasucks.aea.gui;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.overgrown.apoli.codec.IdCodecs;
import dev.overgrown.apoli.codec.LoggedOptionalField;
import dev.overgrown.apoli.codec.SingleOrList;
import dev.overgrown.apoli.data.ModelAnimation;
import dev.overgrown.apoli.data.RenderMode;
import dev.overgrown.apoli.data.TextureRef;
import dev.overgrown.apoli.data.Vector;
import dev.overgrown.apoli.gui.GuiPlacement;
import dev.overgrown.apoli.power.builtin.CustomModelRenderPower.GeometryRender;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.ExtraCodecs;

import java.util.List;
import java.util.Optional;

/**
 * The aea:model GUI element: Bedrock geo models drawn in a box, like apoli:entity draws an entity. Layers take the
 * fields of apoli:custom_model_render in geometry mode.
 */
public record ModelElement(GuiPlacement placement, List<Layer> layers, boolean followMouse, float spin,
                           Optional<Float> scale) {

    public static final String TYPE = "aea:model";

    public record Layer(GeometryRender render) {
        public static final Codec<Layer> CODEC = RecordCodecBuilder.create(i -> i.group(
            IdCodecs.ID.fieldOf("model_location").forGetter(l -> l.render.model()),
            TextureRef.ID_CODEC.fieldOf("texture_location").forGetter(l -> l.render.texture()),
            RenderMode.CODEC.optionalFieldOf("render_type", RenderMode.TRANSLUCENT).forGetter(l -> l.render.mode()),
            Codec.FLOAT.optionalFieldOf("red", 1.0F).forGetter(l -> l.render.red()),
            Codec.FLOAT.optionalFieldOf("green", 1.0F).forGetter(l -> l.render.green()),
            Codec.FLOAT.optionalFieldOf("blue", 1.0F).forGetter(l -> l.render.blue()),
            Codec.FLOAT.optionalFieldOf("alpha", 1.0F).forGetter(l -> l.render.alpha()),
            Codec.FLOAT.optionalFieldOf("scale", 1.0F).forGetter(l -> l.render.scale()),
            LoggedOptionalField.of("animations", ModelAnimation.CODEC).forGetter(l -> l.render.animations()),
            LoggedOptionalField.of("scroll_speed", Codec.FLOAT, 0.0F).forGetter(l -> l.render.scrollSpeed()),
            LoggedOptionalField.of("offset", Vector.CODEC, Vector.ZERO).forGetter(l -> l.render.offset())
        ).apply(i, Layer::of));

        private static Layer of(ResourceLocation model, ResourceLocation texture, RenderMode mode, float red, float green,
                                float blue, float alpha, float scale, Optional<ModelAnimation> animations,
                                float scrollSpeed, Vector offset) {
            return new Layer(new GeometryRender(model, texture, mode, List.of(), red, green, blue, alpha, false, scale,
                false, animations, scrollSpeed, false, offset, true));
        }
    }

    public static final MapCodec<ModelElement> MAP_CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
        GuiPlacement.mapCodec(50, 50).forGetter(ModelElement::placement),
        SingleOrList.of(Layer.CODEC).fieldOf("layers").forGetter(ModelElement::layers),
        Codec.BOOL.optionalFieldOf("follow_mouse", true).forGetter(ModelElement::followMouse),
        LoggedOptionalField.of("spin", Codec.FLOAT, 0.0F).forGetter(ModelElement::spin),
        LoggedOptionalField.of("scale", ExtraCodecs.POSITIVE_FLOAT).forGetter(ModelElement::scale)
    ).apply(i, ModelElement::new));
}
