package dev.cubismspace.link;

import dev.cubism.cube.SeamLayout;
import dev.cubismspace.geometry.PortalCube;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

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

		/** The position from the center of a position in the near space of the planet, or null for one over a face. */
		public @Nullable Vec3 fromCenter(Vec3 stored) {
			if (!this.layout.inSpace(Mth.floor(stored.x), Mth.floor(stored.z))) {
				return null;
			}
			return this.layout.cubeOffset(SeamLayout.SPACE, stored.x, stored.y, stored.z);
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
