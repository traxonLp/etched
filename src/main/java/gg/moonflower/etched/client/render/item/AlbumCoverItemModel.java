package gg.moonflower.etched.client.render.item;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.serialization.MapCodec;
import gg.moonflower.etched.common.component.AlbumCoverComponent;
import gg.moonflower.etched.core.registry.EtchedComponents;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.item.ItemModel;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.special.SpecialModelRenderer;
import net.minecraft.client.resources.model.ResolvableModel;
import net.minecraft.world.entity.ItemOwner;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.ApiStatus;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;
import org.joml.Matrix4fc;
import org.joml.Vector3fc;

import java.util.function.Consumer;

/**
 * Item model for album covers. Displays the cover of the first record inside the album.
 *
 * @author Ocelot
 */
@ApiStatus.Internal
public class AlbumCoverItemModel implements ItemModel {

    private static final ImageRenderer IMAGE_RENDERER = new ImageRenderer();

    private final Matrix4fc transformation;

    public AlbumCoverItemModel(Matrix4fc transformation) {
        this.transformation = new Matrix4f(transformation);
    }

    @Override
    public void update(ItemStackRenderState output, ItemStack item, ItemModelResolver resolver, ItemDisplayContext displayContext, @Nullable ClientLevel level, @Nullable ItemOwner owner, int seed) {
        output.appendModelIdentityElement(this);

        AlbumCoverItemRenderer.CoverModel cover = null;
        AlbumCoverComponent albumCover = item.get(EtchedComponents.ALBUM_COVER);
        if (albumCover != null) {
            ItemStack coverStack = albumCover.getCoverStack();
            if (!coverStack.isEmpty()) {
                cover = AlbumCoverItemRenderer.getCover(coverStack);
            }
        }

        if (cover instanceof AlbumCoverItemRenderer.ImageCoverModel(ImageCoverData data)) {
            AlbumCoverItemRenderer.BakedCover base = AlbumCoverItemRenderer.getBakedCover(AlbumCoverItemRenderer.DEFAULT_ALBUM_COVER);
            ItemStackRenderState.LayerRenderState layer = output.newLayer();
            output.appendModelIdentityElement(data);
            layer.setExtents(ImageCoverData::getExtents);
            layer.setLocalTransform(this.transformation);
            layer.setupSpecialModel(IMAGE_RENDERER, data);
            if (base != null) {
                base.properties().applyToLayer(layer, displayContext);
            }
            return;
        }

        AlbumCoverItemRenderer.BakedCover model = null;
        if (cover instanceof AlbumCoverItemRenderer.BakedCoverModel(net.minecraft.resources.Identifier id)) {
            model = AlbumCoverItemRenderer.getBakedCover(id);
        }
        if (model == null) {
            model = AlbumCoverItemRenderer.getBakedCover(AlbumCoverItemRenderer.DEFAULT_ALBUM_COVER);
        }
        if (model == null) {
            return;
        }

        output.appendModelIdentityElement(model);
        ItemStackRenderState.LayerRenderState layer = output.newLayer();
        if (item.hasFoil()) {
            layer.setFoilType(ItemStackRenderState.FoilType.STANDARD);
            output.setAnimated();
            output.appendModelIdentityElement(ItemStackRenderState.FoilType.STANDARD);
        }
        layer.setExtents(model.extents());
        layer.setLocalTransform(this.transformation);
        model.properties().applyToLayer(layer, displayContext);
        layer.prepareQuadList().addAll(model.quads().getAll());
        if (model.quads().hasMaterialFlag(2)) {
            output.setAnimated();
        }
    }

    public record Unbaked() implements ItemModel.Unbaked {

        public static final MapCodec<Unbaked> MAP_CODEC = MapCodec.unit(new Unbaked());

        @Override
        public MapCodec<? extends ItemModel.Unbaked> type() {
            return MAP_CODEC;
        }

        @Override
        public ItemModel bake(BakingContext context, Matrix4fc transformation) {
            return new AlbumCoverItemModel(transformation);
        }

        @Override
        public void resolveDependencies(ResolvableModel.Resolver resolver) {
        }
    }

    private static class ImageRenderer implements SpecialModelRenderer<ImageCoverData> {

        @Override
        public void submit(@Nullable ImageCoverData argument, PoseStack poseStack, SubmitNodeCollector submitNodeCollector, int lightCoords, int overlayCoords, boolean hasFoil, int outlineColor) {
            if (argument == null) {
                return;
            }
            submitNodeCollector.submitCustomGeometry(poseStack, RenderTypes.entityCutout(argument.getTexture()), (pose, buffer) -> argument.render(pose, buffer, lightCoords, overlayCoords));
        }

        @Override
        public void getExtents(Consumer<Vector3fc> output) {
            for (Vector3fc extent : ImageCoverData.getExtents()) {
                output.accept(extent);
            }
        }

        @Override
        public @Nullable ImageCoverData extractArgument(ItemStack stack) {
            return null;
        }
    }
}
