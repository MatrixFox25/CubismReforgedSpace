package dev.cubismspace.geometry;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class PortalCubeTest {
	@Test
	void standsWhereThePullEnds() {
		assertEquals(915.0, PortalCube.around(192.0, 915.0).half());
	}

	@Test
	void neverTooHigh() {
		assertEquals(4096.0 + PortalCube.MAX_ALTITUDE, PortalCube.around(4096.0, 7000.0).half());
	}
}
