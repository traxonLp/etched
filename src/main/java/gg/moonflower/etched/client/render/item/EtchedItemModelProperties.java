package gg.moonflower.etched.client.render.item;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import gg.moonflower.etched.common.component.DiscAppearanceComponent;
import gg.moonflower.etched.common.component.MusicLabelComponent;
import gg.moonflower.etched.common.item.BoomboxItem;
import gg.moonflower.etched.core.Etched;
import gg.moonflower.etched.core.registry.EtchedComponents;
import net.minecraft.client.color.item.ItemTintSource;
import net.minecraft.client.color.item.ItemTintSources;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.item.properties.conditional.ConditionalItemModelProperties;
import net.minecraft.client.renderer.item.properties.conditional.ConditionalItemModelProperty;
import net.minecraft.client.renderer.item.properties.numeric.RangeSelectItemModelProperties;
import net.minecraft.client.renderer.item.properties.numeric.RangeSelectItemModelProperty;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.ItemOwner;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.ApiStatus;
import org.jetbrains.annotations.Nullable;

/**
 * Custom item model properties and tint sources used by Etched item models.
 */
@ApiStatus.Internal
public final class EtchedItemModelProperties {

    private EtchedItemModelProperties() {
    }

    public static void init() {
        ConditionalItemModelProperties.ID_MAPPER.put(Etched.etchedPath("boombox_playing"), BoomboxPlaying.MAP_CODEC);
        RangeSelectItemModelProperties.ID_MAPPER.put(Etched.etchedPath("disc_pattern"), DiscPattern.MAP_CODEC);
        ItemTintSources.ID_MAPPER.put(Etched.etchedPath("music_label"), MusicLabelTint.MAP_CODEC);
        ItemTintSources.ID_MAPPER.put(Etched.etchedPath("disc_appearance"), DiscTint.MAP_CODEC);
    }

    /**
     * Whether the boombox is currently playing in the holder's hand.
     */
    public record BoomboxPlaying() implements ConditionalItemModelProperty {

        public static final MapCodec<BoomboxPlaying> MAP_CODEC = MapCodec.unit(new BoomboxPlaying());

        @Override
        public boolean get(ItemStack stack, @Nullable ClientLevel level, @Nullable LivingEntity owner, int seed, ItemDisplayContext displayContext) {
            if (owner == null) {
                return false;
            }
            InteractionHand hand = BoomboxItem.getPlayingHand(owner);
            return hand != null && stack == owner.getItemInHand(hand);
        }

        @Override
        public MapCodec<BoomboxPlaying> type() {
            return MAP_CODEC;
        }
    }

    /**
     * The ordinal of the label pattern of an etched music disc.
     */
    public record DiscPattern() implements RangeSelectItemModelProperty {

        public static final MapCodec<DiscPattern> MAP_CODEC = MapCodec.unit(new DiscPattern());

        @Override
        public float get(ItemStack stack, @Nullable ClientLevel level, @Nullable ItemOwner owner, int seed) {
            DiscAppearanceComponent discAppearance = stack.get(EtchedComponents.DISC_APPEARANCE);
            return discAppearance != null ? discAppearance.pattern().ordinal() : 0.0F;
        }

        @Override
        public MapCodec<DiscPattern> type() {
            return MAP_CODEC;
        }
    }

    public enum LabelLayer implements StringRepresentable {
        PRIMARY("primary"),
        SECONDARY("secondary");

        public static final Codec<LabelLayer> CODEC = StringRepresentable.fromEnum(LabelLayer::values);

        private final String name;

        LabelLayer(String name) {
            this.name = name;
        }

        @Override
        public String getSerializedName() {
            return this.name;
        }
    }

    public enum DiscLayer implements StringRepresentable {
        DISC("disc"),
        LABEL_PRIMARY("label_primary"),
        LABEL_SECONDARY("label_secondary");

        public static final Codec<DiscLayer> CODEC = StringRepresentable.fromEnum(DiscLayer::values);

        private final String name;

        DiscLayer(String name) {
            this.name = name;
        }

        @Override
        public String getSerializedName() {
            return this.name;
        }
    }

    /**
     * Tints a music label with the colors from its label component.
     */
    public record MusicLabelTint(LabelLayer layer) implements ItemTintSource {

        public static final MapCodec<MusicLabelTint> MAP_CODEC = LabelLayer.CODEC.fieldOf("layer").xmap(MusicLabelTint::new, MusicLabelTint::layer);

        @Override
        public int calculate(ItemStack stack, @Nullable ClientLevel level, @Nullable LivingEntity owner) {
            MusicLabelComponent label = stack.getOrDefault(EtchedComponents.MUSIC_LABEL, MusicLabelComponent.DEFAULT);
            return 0xFF000000 | (this.layer == LabelLayer.PRIMARY ? label.primaryColor() : label.secondaryColor());
        }

        @Override
        public MapCodec<MusicLabelTint> type() {
            return MAP_CODEC;
        }
    }

    /**
     * Tints an etched music disc with the colors from its appearance component.
     */
    public record DiscTint(DiscLayer layer) implements ItemTintSource {

        public static final MapCodec<DiscTint> MAP_CODEC = DiscLayer.CODEC.fieldOf("layer").xmap(DiscTint::new, DiscTint::layer);

        @Override
        public int calculate(ItemStack stack, @Nullable ClientLevel level, @Nullable LivingEntity owner) {
            DiscAppearanceComponent discAppearance = stack.getOrDefault(EtchedComponents.DISC_APPEARANCE, DiscAppearanceComponent.DEFAULT);
            return 0xFF000000 | switch (this.layer) {
                case DISC -> discAppearance.discColor();
                case LABEL_PRIMARY -> discAppearance.pattern().isColorable() ? discAppearance.labelPrimaryColor() : -1;
                case LABEL_SECONDARY -> discAppearance.pattern().isColorable() && discAppearance.pattern().isComplex() ? discAppearance.labelSecondaryColor() : -1;
            };
        }

        @Override
        public MapCodec<DiscTint> type() {
            return MAP_CODEC;
        }
    }
}
