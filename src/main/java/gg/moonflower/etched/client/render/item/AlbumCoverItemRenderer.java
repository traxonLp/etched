package gg.moonflower.etched.client.render.item;

import com.mojang.blaze3d.platform.NativeImage;
import gg.moonflower.etched.api.record.AlbumCover;
import gg.moonflower.etched.api.record.PlayableRecord;
import gg.moonflower.etched.core.Etched;
import net.fabricmc.fabric.api.client.model.loading.v1.ExtraModelKey;
import net.fabricmc.fabric.api.client.model.loading.v1.PreparableModelLoadingPlugin;
import net.fabricmc.fabric.api.client.model.loading.v1.SimpleUnbakedExtraModel;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.item.ItemModels;
import net.minecraft.client.resources.model.ModelBaker;
import net.minecraft.client.resources.model.ResolvedModel;
import net.minecraft.client.resources.model.geometry.QuadCollection;
import net.minecraft.client.resources.model.sprite.TextureSlots;
import net.minecraft.client.renderer.block.dispatch.BlockModelRotation;
import net.minecraft.client.renderer.item.CuboidItemModelWrapper;
import net.minecraft.client.renderer.item.ModelRenderProperties;
import net.minecraft.resources.FileToIdConverter;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.ApiStatus;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3fc;

import java.io.IOException;
import java.io.InputStream;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Supplier;

/**
 * Manages album cover models, textures and the cover cache.
 *
 * @author Ocelot
 */
@ApiStatus.Internal
public final class AlbumCoverItemRenderer {

    public static final String FOLDER_NAME = "item/" + Etched.MOD_ID + "_album_cover";

    public static final Identifier BLANK_ALBUM_COVER = Etched.etchedPath(FOLDER_NAME + "/blank");
    public static final Identifier DEFAULT_ALBUM_COVER = Etched.etchedPath(FOLDER_NAME + "/default");
    private static final Identifier ALBUM_COVER_OVERLAY = Etched.etchedPath("textures/item/album_cover_overlay.png");
    private static final FileToIdConverter COVER_MODELS = FileToIdConverter.json("models/" + FOLDER_NAME);

    private static final Map<Integer, CompletableFuture<CoverModel>> COVERS = new ConcurrentHashMap<>();
    private static volatile Map<Identifier, ExtraModelKey<BakedCover>> coverModels = Map.of();
    private static volatile NativeImage overlay;

    private AlbumCoverItemRenderer() {
    }

    public static void init() {
        ItemModels.ID_MAPPER.put(Etched.etchedPath("album_cover"), AlbumCoverItemModel.Unbaked.MAP_CODEC);
        PreparableModelLoadingPlugin.register((state, executor) -> CompletableFuture.supplyAsync(() -> load(state.resourceManager()), executor), (data, context) -> {
            Map<Identifier, ExtraModelKey<BakedCover>> keys = new HashMap<>();
            for (Identifier model : data.models()) {
                ExtraModelKey<BakedCover> key = ExtraModelKey.create(model::toString);
                context.addModel(key, new SimpleUnbakedExtraModel<>(model, AlbumCoverItemRenderer::bake));
                keys.put(model, key);
            }

            Minecraft.getInstance().execute(() -> {
                NativeImage old = overlay;
                overlay = data.overlay();
                coverModels = keys;
                clearCache();
                if (old != null) {
                    old.close();
                }
            });
        });
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> client.execute(AlbumCoverItemRenderer::clearCache));
    }

    private static LoadedData load(ResourceManager resourceManager) {
        Set<Identifier> models = new java.util.HashSet<>();
        for (Identifier file : COVER_MODELS.listMatchingResources(resourceManager).keySet()) {
            Identifier id = COVER_MODELS.fileToId(file);
            models.add(id.withPrefix(FOLDER_NAME + "/"));
        }
        models.add(BLANK_ALBUM_COVER);
        models.add(DEFAULT_ALBUM_COVER);
        return new LoadedData(models, getCoverOverlay(resourceManager));
    }

    private static BakedCover bake(ResolvedModel model, ModelBaker baker) {
        TextureSlots textureSlots = model.getTopTextureSlots();
        QuadCollection quads = model.bakeTopGeometry(textureSlots, baker, BlockModelRotation.IDENTITY);
        ModelRenderProperties properties = ModelRenderProperties.fromResolvedModel(baker, model, textureSlots);
        Vector3fc[] extents = CuboidItemModelWrapper.computeExtents(quads.getAll());
        return new BakedCover(quads, properties, () -> extents);
    }

    private static NativeImage getCoverOverlay(ResourceManager resourceManager) {
        try (InputStream stream = resourceManager.getResourceOrThrow(ALBUM_COVER_OVERLAY).open()) {
            return NativeImage.read(stream);
        } catch (IOException e) {
            Etched.LOGGER.error("Failed to load album cover overlay", e);

            NativeImage nativeImage = new NativeImage(16, 16, false);
            for (int k = 0; k < 16; ++k) {
                for (int l = 0; l < 16; ++l) {
                    if (k < 8 ^ l < 8) {
                        nativeImage.setPixel(l, k, 0xFFF800F8);
                    } else {
                        nativeImage.setPixel(l, k, 0xFF000000);
                    }
                }
            }
            return nativeImage;
        }
    }

    private static void clearCache() {
        COVERS.values().forEach(future -> future.thenAccept(model -> {
            if (model instanceof ImageCoverModel image) {
                Minecraft.getInstance().execute(image.data()::close);
            }
        }));
        COVERS.clear();
    }

    public static NativeImage getOverlayImage() {
        return overlay;
    }

    /**
     * Retrieves the baked album cover model with the specified id.
     *
     * @param model The id of the model in <code>models/</code>
     * @return The baked model or <code>null</code> if it does not exist
     */
    public static @Nullable BakedCover getBakedCover(Identifier model) {
        ExtraModelKey<BakedCover> key = coverModels.get(model);
        return key != null ? Minecraft.getInstance().getModelManager().getModel(key) : null;
    }

    /**
     * Retrieves the cover to display for the specified stack inside an album cover.
     *
     * @param coverStack The stack to retrieve a cover for
     * @return The cover model or <code>null</code> to use the default cover
     */
    public static @Nullable CoverModel getCover(ItemStack coverStack) {
        return COVERS.computeIfAbsent(ItemStack.hashItemAndComponents(coverStack), unused -> PlayableRecord.getAlbumCover(
                        coverStack.copy(),
                        Minecraft.getInstance().getProxy(),
                        Minecraft.getInstance().getResourceManager())
                .exceptionally(t -> {
                    Etched.LOGGER.error("Error retrieving album cover", t);
                    return AlbumCover.EMPTY;
                })
                .thenApply(AlbumCoverItemRenderer::createModel)).getNow(null);
    }

    private static @Nullable CoverModel createModel(AlbumCover cover) {
        if (cover instanceof AlbumCover.ModelAlbumCover(Identifier model)) {
            return new BakedCoverModel(model);
        }
        if (cover instanceof AlbumCover.ImageAlbumCover(NativeImage image)) {
            return new ImageCoverModel(new ImageCoverData(image));
        }
        return null;
    }

    private record LoadedData(Set<Identifier> models, NativeImage overlay) {
    }

    public record BakedCover(QuadCollection quads, ModelRenderProperties properties, Supplier<Vector3fc[]> extents) {
    }

    public sealed interface CoverModel {
    }

    public record BakedCoverModel(Identifier model) implements CoverModel {
    }

    public record ImageCoverModel(ImageCoverData data) implements CoverModel {
    }
}
