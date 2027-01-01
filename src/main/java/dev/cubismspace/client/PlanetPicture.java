package dev.cubismspace.client;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.VertexBuffer;
import com.mojang.blaze3d.vertex.VertexFormat;
import dev.cubismspace.CubismSpace;
import dev.cubismspace.geometry.Surface;
import dev.cubismspace.geometry.SurfaceMesh;
import java.util.concurrent.CompletableFuture;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.lwjgl.opengl.GL11;

/** Draws a planet from far away: its ground as a mesh, lit by the sun, and the air around it. Only the render thread uses it. */
final class PlanetPicture {
	/** How far over the surface the air shows, in blocks. The shader of the air has the same number. */
	private static final float AIR = 256.0F;

	private static @Nullable Surface surface;
	private static @Nullable VertexBuffer mesh;
	private static @Nullable VertexBuffer box;

	static void set(Surface next) {
		surface = next;
		// The mesh takes some tens of milliseconds, too long for a frame. Until it is there, the last one shows.
		CompletableFuture.supplyAsync(() -> Built.of(next), Util.backgroundExecutor()).whenCompleteAsync((built, error) -> {
			if (error != null) {
				CubismSpace.LOGGER.error("Could not build the picture of the planet", error);
				return;
			}
			try (built) {
				if (surface == next) {
					close();
					mesh = upload(built.data);
				}
			}
		}, Minecraft.getInstance());
	}

	/** Forgets the planet of the server that the player leaves. */
	static void clear() {
		surface = null;
		// The event for this can come from another thread.
		Minecraft.getInstance().execute(() -> {
			if (surface == null) {
				close();
			}
		});
	}

	private static void close() {
		if (mesh != null) {
			mesh.close();
			mesh = null;
		}
	}

	/** Draws over the sky, and leaves the depth buffer empty for the blocks. {@code camera} is the place from the center of the planet. */
	static void draw(Matrix4f view, Matrix4f projection, Vec3 camera, Vector3f sun) {
		ShaderInstance ground = PlanetShaders.ground;
		ShaderInstance air = PlanetShaders.air;
		if (surface == null || mesh == null || ground == null || air == null) {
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
		mesh.bind();
		mesh.drawWithShader(place, farther, ground);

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

	private static VertexBuffer upload(MeshData data) {
		VertexBuffer buffer = new VertexBuffer(VertexBuffer.Usage.STATIC);
		buffer.bind();
		buffer.upload(data);
		VertexBuffer.unbind();
		return buffer;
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
			return upload(builder.buildOrThrow());
		}
	}

	/** The vertices of a mesh, and the memory that holds them. */
	private record Built(ByteBufferBuilder bytes, MeshData data) implements AutoCloseable {
		static Built of(Surface surface) {
			ByteBufferBuilder bytes = new ByteBufferBuilder(1 << 20);
			BufferBuilder builder = new BufferBuilder(bytes, VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR_NORMAL);
			SurfaceMesh.build(surface, (corners, x, y, z, color) -> {
				int count = corners.length / 3;
				// A fan of quads. The last one is a triangle when the corners are odd, with a corner twice.
				for (int k = 1; k + 1 < count; k += 2) {
					for (int corner : new int[] {0, k, k + 1, Math.min(k + 2, count - 1)}) {
						builder.addVertex((float) corners[3 * corner], (float) corners[3 * corner + 1], (float) corners[3 * corner + 2])
							.setColor(0xFF000000 | color).setNormal((float) x, (float) y, (float) z);
					}
				}
			});
			return new Built(bytes, builder.buildOrThrow());
		}

		@Override
		public void close() {
			this.data.close();
			this.bytes.close();
		}
	}

	private PlanetPicture() {
	}
}
