package dev.cubismspace.geometry;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class PortalCubeTest {
	private static final double HALF = 915.0;
	private final PortalCube cube = new PortalCube(HALF);

	/** All faces, edges and corners: each direction of which at least one part is not 0. */
	@Test
	void passesOnEverySide() {
		for (int x = -1; x <= 1; x++) {
			for (int y = -1; y <= 1; y++) {
				for (int z = -1; z <= 1; z++) {
					if (x == 0 && y == 0 && z == 0) {
						continue;
					}
					String side = x + " " + y + " " + z;
					double past = HALF + 0.25;
					double before = HALF - 0.25;
					assertTrue(this.cube.passesOut(x * past, y * past, z * past, x, y, z), "out at " + side);
					assertFalse(this.cube.passesOut(x * before, y * before, z * before, x, y, z), "out before " + side);
					assertFalse(this.cube.passesOut(x * past, y * past, z * past, -x, -y, -z), "out on the way in at " + side);
					assertFalse(this.cube.passesOut(x * past, y * past, z * past, 0.0, 0.0, 0.0), "out while still at " + side);
					assertTrue(this.cube.passesIn(x * before, y * before, z * before, -x, -y, -z), "in at " + side);
					assertFalse(this.cube.passesIn(x * past, y * past, z * past, -x, -y, -z), "in before " + side);
					assertFalse(this.cube.passesIn(x * before, y * before, z * before, x, y, z), "in on the way out at " + side);
					assertFalse(this.cube.passesIn(x * before, y * before, z * before, 0.0, 0.0, 0.0), "in while still at " + side);
				}
			}
		}
	}

	/** Who just went out does not go back in with the same step, and the other way round. */
	@Test
	void noWayBackByTheSameStep() {
		for (double y = HALF - 3.0; y < HALF + 3.0; y += 0.01) {
			assertFalse(this.cube.passesOut(10.0, y, 20.0, 0.1, 1.5, 0.1) && this.cube.passesIn(10.0, y, 20.0, 0.1, 1.5, 0.1));
			assertFalse(this.cube.passesIn(10.0, y, 20.0, 0.1, -1.5, 0.1) && this.cube.passesOut(10.0, y, 20.0, 0.1, -1.5, 0.1));
		}
	}

	@Test
	void flyingAlongAPortalIsNotPassing() {
		assertFalse(this.cube.passesOut(10.0, HALF + 1.0, 20.0, 1.0, 0.0, 1.0));
		assertFalse(this.cube.passesIn(10.0, HALF - 1.0, 20.0, 1.0, 0.0, 1.0));
	}

	@Test
	void farFromThePortalsNothingHappens() {
		assertFalse(this.cube.passesOut(0.0, HALF + PortalCube.REACH, 0.0, 0.0, 1.0, 0.0));
		assertFalse(this.cube.passesIn(0.0, HALF - PortalCube.REACH - 1.0, 0.0, 0.0, -1.0, 0.0));
	}

	@Test
	void neverTooHigh() {
		assertEquals(915.0, PortalCube.around(192.0, 915.0).half());
		assertEquals(4096.0 + PortalCube.MAX_ALTITUDE, PortalCube.around(4096.0, 7000.0).half());
	}
}
