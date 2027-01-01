package dev.cubismspace.client;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexBuffer;
import com.mojang.blaze3d.vertex.VertexFormat;
import dev.cubismspace.geometry.Surface;
import dev.cubismspace.geometry.SurfaceMesh;
import dev.cubismspace.picture.ClientPictures;
import dev.cubismspace.picture.TilePayload;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.FrustumIntersection;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.lwjgl.opengl.GL11;

/** Draws a planet from far away: its ground as tiles, lit by the sun, and the air around it. Only the render thread uses it. */
public final class PlanetPicture {
	/** How far over the surface the air shows, in blocks. The shader of the air has the same number. */
	private static final float AIR = 256.0F;

	private static @Nullable Surface surface;
	private static @Nullable PlanetTiles tiles;
	private static @Nullable VertexBuffer box;
	private static String shown = "";

	static final ClientPictures RECEIVER = new ClientPictures() {
		@Override
		public void surface(Surface next) {
			close();
			surface = next;
			tiles = new PlanetTiles(next);
		}

		@Override
		public void tile(TilePayload tile) {
			if (tiles != null) {
				tiles.receive(tile);
			}
		}
	};

	/** Forgets the planet of the server that the player leaves. */
	static void clear() {
		// The event for this can come from another thread.
		Minecraft.getInstance().execute(PlanetPicture::close);
	}

	private static void close() {
		surface = null;
		if (tiles != null) {
			tiles.close();
			tiles = null;
		}
	}

	/** What the last frame drew, for measurements. */
	public static String describe() {
		return shown;
	}

	/** Draws over the sky, and leaves the depth buffer empty for the blocks. {@code camera} is the place from the center of the planet. */
	static void draw(Matrix4f view, Matrix4f projection, Vec3 camera, Vector3f sun) {
		ShaderInstance ground = PlanetShaders.ground;
		ShaderInstance air = PlanetShaders.air;
		if (surface == null || tiles == null || ground == null || air == null) {
			return;
		}
		float reach = (surface.half() + AIR) * (float) Math.sqrt(3.0);
		float distance = (float) camera.length();
		Matrix4f farther = withDepth(projection, Math.max(distance - reach, 0.5F), distance + reach);
		Matrix4f place = new Matrix4f(view).translate((float) -camera.x, (float) -camera.y, (float) -camera.z);

		RenderSystem.disableBlend();
		RenderSystem.enableCull();
		RenderSystem.enableDepthTest();
		RenderSystem.depthFunc(GL11.GL_LEQUAL);
		RenderSystem.depthMask(true);
		uniforms(ground, camera, sun);
		ground.setDefaultUniforms(VertexFormat.Mode.QUADS, place, farther, Minecraft.getInstance().getWindow());
		ground.apply();
		List<VertexBuffer> meshes = tiles.choose(camera, new FrustumIntersection(new Matrix4f(farther).mul(place)));
		for (VertexBuffer mesh : meshes) {
			mesh.bind();
			mesh.draw();
		}
		ground.clear();
		shown = tiles.describe(meshes);

		// The inner sides of a box around the air, so that there is one fragment for each ray. The shader finds the ground by itself.
		if (box == null) {
			box = box();
		}
		RenderSystem.disableDepthTest();
		RenderSystem.depthMask(false);
		RenderSystem.enableBlend();
		RenderSystem.blendFunc(GlStateManager.SourceFactor.ONE, GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA);
		uniforms(air, camera, sun);
		box.bind();
		box.drawWithShader(place.scale(surface.half() + AIR), farther, air);
		VertexBuffer.unbind();
		RenderSystem.defaultBlendFunc();
		RenderSystem.disableBlend();
		RenderSystem.enableDepthTest();
		RenderSystem.depthMask(true);
		// All blocks are nearer than the planet.
		RenderSystem.clear(GL11.GL_DEPTH_BUFFER_BIT, Minecraft.ON_OSX);
	}

	private static void uniforms(ShaderInstance shader, Vec3 camera, Vector3f sun) {
		shader.safeGetUniform("Half").set((float) surface.half());
		shader.safeGetUniform("Camera").set((float) camera.x, (float) camera.y, (float) camera.z);
		shader.safeGetUniform("Sun").set(sun);
	}

	/**
	 * The same projection with other near and far planes: that of the game ends after some hundred blocks. It can hold the
	 * swing of the view while walking, so its two depth terms are read from the matrix and not from their usual places.
	 */
	static Matrix4f withDepth(Matrix4f projection, float near, float far) {
		Vector3f z = new Vector3f(projection.m02(), projection.m12(), projection.m22());
		Vector3f w = new Vector3f(projection.m03(), projection.m13(), projection.m23());
		float a = -z.dot(w) / w.lengthSquared();
		float b = projection.m32() + a * projection.m33();
		float nextA = -(far + near) / (far - near);
		float nextB = -2.0F * far * near / (far - near);
		float fromZ = nextB / b;
		float fromW = fromZ * a - nextA;
		Matrix4f turn = new Matrix4f().m22(fromZ).m32(fromW);
		return turn.mul(projection);
	}

	/** A cube from -1 to 1 whose sides show from inside. */
	private static VertexBuffer box() {
		try (ByteBufferBuilder bytes = new ByteBufferBuilder(1024)) {
			BufferBuilder builder = new BufferBuilder(bytes, VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION);
			SurfaceMesh.build(Surface.plain(1), (corners, x, y, z, color) -> {
				if (Math.abs(x) + Math.abs(y) + Math.abs(z) == 1.0) {
					for (int k = corners.length / 3 - 1; k >= 0; k--) {
						builder.addVertex((float) corners[3 * k], (float) corners[3 * k + 1], (float) corners[3 * k + 2]);
					}
				}
			});
			return PlanetTiles.upload(builder.buildOrThrow());
		}
	}

	private PlanetPicture() {
	}
}
