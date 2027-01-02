package dev.cubismspace.link;

import dev.cubism.client.OpenSpace;
import dev.cubism.client.render.CubeSky;
import dev.cubism.client.render.SpaceView;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector3fc;

/** What this mod asks the client side of Cubism. Apart from {@link CubismLink}, as a dedicated server must not load this. */
public final class CubismClientLink {
	/** The view of the planet from near space, in the axes of the up face. */
	public interface NearSpaceView {
		/** How much of it shows at a height over the ground of the planet, from 0 to 1. Cubism shows the rest. */
		float share(CubismLink.Planet planet, double height);

		void draw(Matrix4f view, Matrix4f projection, Vec3 camera, Vector3f sun, float share);
	}

	/** Shows this view in the near space of Cubism, in place of the planet and the air of Cubism. */
	public static void show(NearSpaceView shown) {
		CubeSky.setSpaceView(new SpaceView() {
			@Override
			public float share(ClientLevel level, double height) {
				CubismLink.Planet planet = CubismLink.planet(level);
				return planet == null ? 0.0F : shown.share(planet, height);
			}

			@Override
			public void draw(ClientLevel level, Matrix4f view, Matrix4f projection, Vec3 camera, Vector3fc sun, float share) {
				shown.draw(view, projection, camera, new Vector3f(sun), share);
			}
		});
	}

	/** Floating in this level is as in the near space of Cubism: what shows as up there stays so here, and nothing rolls on the way. */
	public static void floatIn(ResourceKey<Level> space) {
		OpenSpace.setLevels(level -> level.dimension() == space);
	}

	private CubismClientLink() {
	}
}
