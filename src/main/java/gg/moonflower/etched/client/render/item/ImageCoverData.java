package gg.moonflower.etched.client.render.item;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import gg.moonflower.etched.core.Etched;
import it.unimi.dsi.fastutil.floats.FloatArrayList;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.Identifier;
import org.jetbrains.annotations.ApiStatus;
import org.joml.Vector3f;
import org.joml.Vector3fc;

import java.util.UUID;

/**
 * An album cover generated from a downloaded image. Geometry is generated like vanilla "generated" item models.
 *
 * @author Ocelot
 */
@ApiStatus.Internal
public final class ImageCoverData implements AutoCloseable {

    private static final float MIN_Z = 7.5F / 16.0F;
    private static final float MAX_Z = 8.5F / 16.0F;
    private static final Vector3fc[] EXTENTS = {
            new Vector3f(0, 0, MIN_Z), new Vector3f(1, 0, MIN_Z), new Vector3f(0, 1, MIN_Z), new Vector3f(1, 1, MIN_Z),
            new Vector3f(0, 0, MAX_Z), new Vector3f(1, 0, MAX_Z), new Vector3f(0, 1, MAX_Z), new Vector3f(1, 1, MAX_Z)
    };

    private final Identifier texture;
    private NativeImage image;
    // x, y, z, u, v, nx, ny, nz for each vertex
    private final float[] sideVertices;
    private boolean uploaded;

    public ImageCoverData(NativeImage image) {
        this.texture = Etched.etchedPath("album_cover/" + UUID.randomUUID());
        this.image = image;
        this.sideVertices = generateSides(image);
    }

    public static Vector3fc[] getExtents() {
        return EXTENTS;
    }

    private static boolean isTransparent(NativeImage image, int x, int y) {
        return x < 0 || y < 0 || x >= image.getWidth() || y >= image.getHeight() || ((image.getPixel(x, y) >>> 24) & 0xFF) == 0;
    }

    private static float[] generateSides(NativeImage image) {
        int width = image.getWidth();
        int height = image.getHeight();
        float xScale = 1.0F / width;
        float yScale = 1.0F / height;
        FloatArrayList vertices = new FloatArrayList();

        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                if (isTransparent(image, x, y)) {
                    continue;
                }

                float u0 = (x + 0.1F) * xScale;
                float u1 = (x + 0.9F) * xScale;
                float v0 = (y + 0.1F) * yScale;
                float v1 = (y + 0.9F) * yScale;
                float left = x * xScale;
                float right = (x + 1) * xScale;
                float top = 1.0F - y * yScale;
                float bottom = 1.0F - (y + 1) * yScale;

                // Up
                if (isTransparent(image, x, y - 1)) {
                    addQuad(vertices, left, top, right, top, u0, v0, u1, v1, 0, 1, 0);
                }
                // Down
                if (isTransparent(image, x, y + 1)) {
                    addQuad(vertices, right, bottom, left, bottom, u0, v0, u1, v1, 0, -1, 0);
                }
                // Left
                if (isTransparent(image, x - 1, y)) {
                    addQuad(vertices, left, bottom, left, top, u0, v0, u1, v1, -1, 0, 0);
                }
                // Right
                if (isTransparent(image, x + 1, y)) {
                    addQuad(vertices, right, top, right, bottom, u0, v0, u1, v1, 1, 0, 0);
                }
            }
        }

        return vertices.toFloatArray();
    }

    private static void addQuad(FloatArrayList vertices, float x0, float y0, float x1, float y1, float u0, float v0, float u1, float v1, float nx, float ny, float nz) {
        addVertex(vertices, x0, y0, MAX_Z, u0, v0, nx, ny, nz);
        addVertex(vertices, x1, y1, MAX_Z, u1, v0, nx, ny, nz);
        addVertex(vertices, x1, y1, MIN_Z, u1, v1, nx, ny, nz);
        addVertex(vertices, x0, y0, MIN_Z, u0, v1, nx, ny, nz);
    }

    private static void addVertex(FloatArrayList vertices, float x, float y, float z, float u, float v, float nx, float ny, float nz) {
        vertices.add(x);
        vertices.add(y);
        vertices.add(z);
        vertices.add(u);
        vertices.add(v);
        vertices.add(nx);
        vertices.add(ny);
        vertices.add(nz);
    }

    /**
     * @return The texture to render with. Uploads the texture if it hasn't been yet
     */
    public Identifier getTexture() {
        if (!this.uploaded && this.image != null) {
            this.uploaded = true;
            Minecraft.getInstance().getTextureManager().register(this.texture, new DynamicTexture(this.texture::toString, this.image));
            this.image = null; // Owned by the texture now
        }
        return this.texture;
    }

    public void render(PoseStack.Pose pose, VertexConsumer buffer, int lightCoords, int overlayCoords) {
        // South
        vertex(buffer, pose, 0, 0, MAX_Z, 0, 1, 0, 0, 1, lightCoords, overlayCoords);
        vertex(buffer, pose, 1, 0, MAX_Z, 1, 1, 0, 0, 1, lightCoords, overlayCoords);
        vertex(buffer, pose, 1, 1, MAX_Z, 1, 0, 0, 0, 1, lightCoords, overlayCoords);
        vertex(buffer, pose, 0, 1, MAX_Z, 0, 0, 0, 0, 1, lightCoords, overlayCoords);
        // North
        vertex(buffer, pose, 0, 1, MIN_Z, 0, 0, 0, 0, -1, lightCoords, overlayCoords);
        vertex(buffer, pose, 1, 1, MIN_Z, 1, 0, 0, 0, -1, lightCoords, overlayCoords);
        vertex(buffer, pose, 1, 0, MIN_Z, 1, 1, 0, 0, -1, lightCoords, overlayCoords);
        vertex(buffer, pose, 0, 0, MIN_Z, 0, 1, 0, 0, -1, lightCoords, overlayCoords);

        float[] sides = this.sideVertices;
        for (int i = 0; i < sides.length; i += 8) {
            vertex(buffer, pose, sides[i], sides[i + 1], sides[i + 2], sides[i + 3], sides[i + 4], sides[i + 5], sides[i + 6], sides[i + 7], lightCoords, overlayCoords);
        }
    }

    private static void vertex(VertexConsumer buffer, PoseStack.Pose pose, float x, float y, float z, float u, float v, float nx, float ny, float nz, int lightCoords, int overlayCoords) {
        buffer.addVertex(pose, x, y, z)
                .setColor(-1)
                .setUv(u, v)
                .setOverlay(overlayCoords)
                .setLight(lightCoords)
                .setNormal(pose, nx, ny, nz);
    }

    @Override
    public void close() {
        if (this.image != null) {
            this.image.close();
            this.image = null;
        }
        if (this.uploaded) {
            Minecraft.getInstance().getTextureManager().release(this.texture);
        }
    }
}
