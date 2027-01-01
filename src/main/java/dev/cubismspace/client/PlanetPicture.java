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
import dev.cubismspace.link.CubismClientLink;
import dev.cubismspace.link.CubismLink;
import dev.cubismspace.picture.ClientPictures;
import dev.cubismspace.picture.SurfaceRequest;
import dev.cubismspace.picture.TilePayload;
import java.util.List;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;
import org.joml.FrustumIntersection;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.lwjgl.opengl.GL11;

/** Draws a planet from far away: its ground as tiles, lit by the sun, and the air around it. Only the render thread uses it. */
public final class PlanetPicture {
	/** How far over the surface the air shows, in blocks. The shader of the air has the same number. */
	private static final float AIR = 256.0F;

	/** Where on the way from the ground to a portal a client asks for the planet, and where it starts and ends to show instead of Cubism's. */
	private static final double ASK_FROM = 0.25;
	private static final double FADE_FROM = 0.45;
	private static final double FADE_TO = 0.85;
	private static final long ASK_AGAIN = 5_000;

	private static @Nullable PlanetTiles tiles;
	private static @Nullable VertexBuffer box;
	private static String shown = "";
	private static long asked;

	static final ClientPictures RECEIVER = new ClientPictures() {
		@Override
		public void surface(Surface next) {
			if (tiles != null && tiles.half() == next.half()) {
				tiles.coarse(next);
			} else {
				close();
				tiles = new PlanetTiles(next);
			}
		}

		@Override
		public void tile(TilePayload tile) {
			if (tiles != null) {
				tiles.receive(tile);
			}
		}
	};

	/** In the near space of Cubism this takes over on the way up, and is all there is where the portals stand. */
	static final CubismClientLink.NearSpaceView NEAR_SPACE = new CubismClientLink.NearSpaceView() {
		@Override
		public float share(CubismLink.Planet planet, double height) {
			double part = height / (planet.portals().half() - planet.half());
			if (part < ASK_FROM) {
				return 0.0F;
			}
			if (tiles == null) {
				ask();
				return 0.0F;
			}
			return tiles.ready() ? (float) Mth.smoothstep(Mth.clamp((part - FADE_FROM) / (FADE_TO - FADE_FROM), 0.0, 1.0)) : 0.0F;
		}

		@Override
		public void draw(Matrix4f view, Matrix4f projection, Vec3 camera, Vector3f sun, float share) {
			PlanetPicture.draw(view, projection, camera, sun, share);
		}
	};

	private static void ask() {
		ClientPacketListener connection = Minecraft.getInstance().getConnection();
		long now = Util.getMillis();
		if (connection != null && now - asked > ASK_AGAIN && connection.hasChannel(SurfaceRequest.TYPE)) {
			asked = now;
			PacketDistributor.sendToServer(new SurfaceRequest());
		}
	}

	/** Forgets the planet of the server that the player leaves. */
	public static void clear() {
		// The event for this can come from another thread.
		Minecraft.getInstance().execute(PlanetPicture::close);
	}

	private static void close() {
		if (tiles != null) {
			tiles.close();
			tiles = null;
		}
	}

	/** What the last frame drew, for measurements. */
	public static String describe() {
		return shown;
	}

	/**
	 * Draws over the sky, and leaves the depth buffer empty for the blocks.
	 *
	 * @param camera  the place from the center of the planet
	 * @param opacity less than 1 where the picture takes the place of another one
	 */
	static void draw(Matrix4f view, Matrix4f projection, Vec3 camera, Vector3f sun, float opacity) {
		ShaderInstance ground = PlanetShaders.ground;
		ShaderInstance air = PlanetShaders.air;
		if (tiles == null || ground == null || air == null) {
			return;
		}
		float reach = (tiles.half() + AIR) * (float) Math.sqrt(3.0);
		float distance = (float) camera.length();
		Matrix4f farther = withDepth(projection, Math.max(distance - reach, 0.5F), distance + reach);
		Matrix4f place = new Matrix4f(view).translate((float) -camera.x, (float) -camera.y, (float) -camera.z);

		if (opacity < 1.0F) {
			RenderSystem.enableBlend();
			RenderSystem.defaultBlendFunc();
		} else {
			RenderSystem.disableBlend();
		}
		RenderSystem.enableCull();
		RenderSystem.enableDepthTest();
		RenderSystem.depthFunc(GL11.GL_LEQUAL);
		RenderSystem.depthMask(true);
		uniforms(ground, camera, sun, opacity);
		ground.setDefaultUniforms(VertexFormat.Mode.QUADS, place, farther, Minecraft.getInstance().getWindow());
		ground.apply();
		List<VertexBuffer> meshes = tiles.choose(camera, new FrustumIntersection(new Matrix4f(farther).mul(place)));
		if (opacity < 1.0F) {
			// The depth alone first, or hills would show through the ones in front of them.
			RenderSystem.colorMask(false, false, false, false);
			drawAll(meshes);
			RenderSystem.colorMask(true, true, true, true);
		}
		drawAll(meshes);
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
		uniforms(air, camera, sun, opacity);
		box.bind();
		box.drawWithShader(place.scale(tiles.half() + AIR), farther, air);
		VertexBuffer.unbind();
		RenderSystem.defaultBlendFunc();
		RenderSystem.disableBlend();
		RenderSystem.enableDepthTest();
		RenderSystem.depthMask(true);
		// All blocks are nearer than the planet.
		RenderSystem.clear(GL11.GL_DEPTH_BUFFER_BIT, Minecraft.ON_OSX);
	}

	private static void drawAll(List<VertexBuffer> meshes) {
		for (VertexBuffer mesh : meshes) {
			mesh.bind();
			mesh.draw();
		}
	}

	private static void uniforms(ShaderInstance shader, Vec3 camera, Vector3f sun, float opacity) {
		shader.safeGetUniform("Opacity").set(opacity);
		shader.safeGetUniform("Half").set((float) tiles.half());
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
