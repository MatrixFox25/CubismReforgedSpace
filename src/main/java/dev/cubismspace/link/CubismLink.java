package dev.cubismspace.link;

import dev.cubism.cube.SeamLayout;
import dev.cubism.gravity.HeldFrame;
import dev.cubism.time.CubeTime;
import dev.cubism.worldgen.PlanetMap;
import dev.cubismspace.geometry.CubeFace;
import dev.cubismspace.geometry.PortalCube;
import dev.cubismspace.geometry.Surface;
import java.nio.ByteBuffer;
import java.util.concurrent.CompletableFuture;
import java.util.function.BiFunction;
import java.util.function.Consumer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix3f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** What this mod asks Cubism. No other class names a class of Cubism. */
public final class CubismLink {
	/** Cubism keeps this number to itself: the pull fades out over this many blocks past the exosphere. */
	static final double PULL_FADE = 120.0;

	/** The planet that a level holds, or null when the level is not a cube with a space around it, or is too large for portals. */
	public static @Nullable Planet planet(Level level) {
		SeamLayout layout = SeamLayout.of(level);
		return layout == null ? null : planet(layout);
	}

	static @Nullable Planet planet(SeamLayout layout) {
		return layout.hasSpace() && layout.radius <= PortalCube.MAX_PLANET_HALF ? new Planet(layout) : null;
	}

	/**
	 * Tells Cubism about entities that stand upright in a frame of their own. It then leaves their pull, view and movement alone.
	 *
	 * @param frame   the turn from that frame to the axes of the level, or null for all other entities
	 * @param release lets go of an entity, before Cubism moves it to another face or to near space
	 */
	public static void hold(BiFunction<Entity, Float, @Nullable Quaternionf> frame, Consumer<Entity> release) {
		HeldFrame.setHolder(new HeldFrame.Holder() {
			@Override
			public @Nullable Quaternionf frame(Entity entity, float partialTicks) {
				return frame.apply(entity, partialTicks);
			}

			@Override
			public void release(Entity entity) {
				release.accept(entity);
			}
		});
	}

	/** The direction from the planet to the sun, in the axes of the up face, at a time of the clock of the level. */
	public static Vector3f sunDirection(double ticks) {
		double[] sun = CubeTime.sunDirection(ticks);
		return new Vector3f((float) sun[0], (float) sun[1], (float) sun[2]);
	}

	/** The turn from the sky of vanilla, where the sun is at +Y, to the axes of the up face, as Cubism turns its stars. */
	public static Matrix3f skyTurn(double ticks) {
		Vector3f sun = sunDirection(ticks);
		// The sun goes around this axis. Cubism keeps it to itself, but two directions a quarter of a day apart give it.
		Vector3f axis = sunDirection(0.0).cross(sunDirection(CubeTime.DAY_TICKS / 4.0)).normalize();
		return new Matrix3f(sun.cross(axis, new Vector3f()), sun, axis);
	}

	/** A chunk of a level as a part of a face: its lowest corner, in blocks from the middle of the face. */
	public record FaceChunk(CubeFace face, int u, int v) {
	}

	/** A planet with its portals. Positions "from the center" have the axes of the up face, as the space dimension has. */
	public static final class Planet {
		private final SeamLayout layout;
		private final PortalCube portals;

		private Planet(SeamLayout layout) {
			this.layout = layout;
			this.portals = PortalCube.around(layout.radius, layout.gravity.exosphereRadius() + PULL_FADE);
		}

		public PortalCube portals() {
			return this.portals;
		}

		/** Half the width of the planet. */
		public int half() {
			return this.layout.radius;
		}

		/** Where a chunk lies on the planet, or null for a chunk of near space or of none. */
		public @Nullable FaceChunk faceChunk(ChunkPos chunk) {
			int region = this.layout.regionAt(chunk.getMinBlockX(), chunk.getMinBlockZ());
			if (region < 0 || region == SeamLayout.SPACE) {
				return null;
			}
			return new FaceChunk(CubeFace.values()[region], chunk.getMinBlockX() - this.layout.offsetX(region), chunk.getMinBlockZ());
		}

		/** The chunk that holds a place on a face. */
		public ChunkPos chunkAt(CubeFace face, int u, int v) {
			return new ChunkPos(this.layout.offsetX(face.ordinal()) + u >> 4, v >> 4);
		}

		/** The height over the surface, as in a {@link Surface}, of the top of a block at a stored Y of a face. */
		public int heightOfTop(int y) {
			return y + 1 - this.layout.surfaceY;
		}

		/**
		 * The ground that the generator of this level makes, coarse. Cubism makes it once for each world, in the background, and
		 * that can take minutes: never wait for it.
		 */
		public CompletableFuture<Surface> generatedSurface(ServerLevel level) {
			return PlanetMap.of(level).thenApply(this::surface);
		}

		private Surface surface(byte[] map) {
			double[] borders = PlanetMap.bounds(this.layout);
			int all = map.length / PlanetMap.BYTES_PER_CELL;
			short[] heights = new short[all];
			int[] colors = new int[all];
			ByteBuffer in = ByteBuffer.wrap(map);
			for (int k = 0; k < all; k++) {
				heights[k] = in.getShort();
				// The color and the byte after it, which tells whether the biome is cold.
				colors[k] = in.getInt() >>> 8;
			}
			return new Surface(this.layout.radius, borders, heights, colors);
		}

		/** The position from the center of a position in the near space of the planet, or null for one over a face. */
		public @Nullable Vec3 fromCenter(Vec3 stored) {
			if (!this.layout.inSpace(Mth.floor(stored.x), Mth.floor(stored.z))) {
				return null;
			}
			return this.layout.cubeOffset(SeamLayout.SPACE, stored.x, stored.y, stored.z);
		}

		/** The pull at a place in near space, 1 long where it is full and zero where it has ended, or null for a place over a face. */
		public @Nullable Vec3 nearSpacePull(Vec3 stored) {
			Vec3 from = this.fromCenter(stored);
			if (from == null) {
				return null;
			}
			Vec3 pull = this.layout.gravity.spacePull(from.x, from.y, from.z);
			return pull == null ? Vec3.ZERO : pull;
		}

		/** Where the level stores a position from the center. */
		public Vec3 stored(Vec3 fromCenter) {
			// The center of the planet is the middle of a block. This method of Cubism counts from the corner of that block.
			return this.layout.cubeToStorage(fromCenter.x + 0.5, fromCenter.y + 0.5, fromCenter.z + 0.5);
		}
	}

	private CubismLink() {
	}
}
