package dev.cubismspace.link;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.cubism.cube.SeamLayout;
import dev.cubism.time.CubeTime;
import dev.cubismspace.geometry.CubeFace;
import java.util.Map;
import java.util.TreeMap;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

/** The places of the portals and both ways through them, for each size of Cubism that has portals. */
class CubismLinkTest {
	/** The size in chunks, and the distance of the portals from the center that DESIGN.md names. */
	private static final Map<Integer, Integer> SIZES = new TreeMap<>(Map.of(7, 680, 12, 749, 24, 915, 32, 1026, 48, 1248, 80, 1691, 128, 2356, 256, 4130, 512, 6296));

	@Test
	void portalsStandWhereTheDesignSays() {
		SIZES.forEach((size, half) -> assertEquals(half, planet(size).portals().half(), 1.0, size + " chunks"));
	}

	/** Cubism keeps the width of the fade private. This notices when it changes. */
	@Test
	void thePullEndsAtThePortals() {
		for (int size : SIZES.keySet()) {
			if (size == 512) {
				continue; // The highest portals allowed are under the end of the pull of this one.
			}
			SeamLayout layout = new SeamLayout(size);
			double half = planet(size).portals().half();
			assertNull(layout.gravity.spacePull(0.0, half, 0.0), size + " chunks: a pull at the portal");
			assertNotNull(layout.gravity.spacePull(0.0, half - 5.0, 0.0), size + " chunks: no pull before the portal");
		}
	}

	@Test
	void thereAndBackIsTheSamePlace() {
		for (int size : SIZES.keySet()) {
			CubismLink.Planet planet = planet(size);
			double half = planet.portals().half();
			for (int x = -2; x <= 2; x++) {
				for (int y = -2; y <= 2; y++) {
					for (int z = -2; z <= 2; z++) {
						if (Math.max(Math.abs(x), Math.max(Math.abs(y), Math.abs(z))) < 2) {
							continue;
						}
						// On the six portals, their edges and corners, and a bit past and before them.
						for (double scale : new double[] {half - 3.3, half, half + 3.3}) {
							Vec3 at = new Vec3(x / 2.0 * scale, y / 2.0 * scale, z / 2.0 * scale);
							Vec3 stored = planet.stored(at);
							Vec3 back = planet.fromCenter(stored);
							assertNotNull(back, size + " chunks: " + at + " is not stored in near space but at " + stored);
							assertTrue(back.distanceTo(at) < 1.0E-6, size + " chunks: " + at + " came back as " + back);
						}
					}
				}
			}
		}
	}

	/** In near space the axes are those of the space dimension, so a step and a look mean the same in both. */
	@Test
	void nothingTurns() {
		CubismLink.Planet planet = planet(24);
		for (Vec3 at : new Vec3[] {new Vec3(0, 915, 0), new Vec3(0, -915, 0), new Vec3(915, 0, 0), new Vec3(-915, 0, 0), new Vec3(0, 0, 915), new Vec3(0, 0, -915)}) {
			Vec3 step = new Vec3(0.3, 0.5, 0.7);
			Vec3 moved = planet.stored(at.add(step)).subtract(planet.stored(at));
			assertTrue(moved.distanceTo(step) < 1.0E-6, at + ": a step turned into " + moved);
		}
	}

	@Test
	void overAFaceIsNotInNearSpace() {
		assertNull(planet(24).fromCenter(new Vec3(0.5, 300.0, 0.5)));
	}

	@Test
	void noPortalsAroundATooLargePlanet() {
		assertNull(CubismLink.planet(new SeamLayout(4096)));
	}

	private static CubismLink.Planet planet(int size) {
		return CubismLink.planet(new SeamLayout(size));
	}

	@Test
	void theFacesAreThoseOfCubism() {
		assertEquals(SeamLayout.FACES.length, CubeFace.values().length);
		for (CubeFace face : CubeFace.values()) {
			assertEquals(face.name(), SeamLayout.FACES[face.ordinal()].name());
			int[] m = SeamLayout.rotation(SeamLayout.FACES[face.ordinal()]);
			assertEquals(m[0] * 2 + m[1] * 3 + m[2] * 5, face.x(2, 3, 5));
			assertEquals(m[3] * 2 + m[4] * 3 + m[5] * 5, face.y(2, 3, 5));
			assertEquals(m[6] * 2 + m[7] * 3 + m[8] * 5, face.z(2, 3, 5));
		}
	}

	/** Cubism turns the same stars for its near space. In another place they would jump on the way out. */
	@Test
	void theStarsStandWhereCubismPutsThem() {
		SeamLayout layout = new SeamLayout(24);
		for (int ticks = 0; ticks < 24000; ticks += 1700) {
			assertTrue(CubismLink.skyTurn(ticks).equals(CubeTime.celestial(layout, SeamLayout.SPACE, ticks), 1.0E-5F), "at " + ticks);
		}
	}
}
