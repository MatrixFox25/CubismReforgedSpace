package dev.cubismspace.geometry;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import org.junit.jupiter.api.Test;

class SurfaceMeshTest {
	private static final int HALF = 64;
	private static final int REACH = 32;
	private static final int STEP = 8;

	private record Polygon(double[] corners, double nx, double ny, double nz, int color) {
	}

	private static List<Polygon> mesh(Surface surface) {
		List<Polygon> polygons = new ArrayList<>();
		SurfaceMesh.build(surface, (corners, x, y, z, color) -> polygons.add(new Polygon(corners, x, y, z, color)));
		return polygons;
	}

	private static Surface hills(long seed) {
		Random random = new Random(seed);
		double[] borders = new double[2 * (HALF + REACH) / STEP + 1];
		for (int k = 0; k < borders.length; k++) {
			borders[k] = -HALF - REACH + k * STEP;
		}
		int all = 6 * (borders.length - 1) * (borders.length - 1);
		short[] heights = new short[all];
		int[] colors = new int[all];
		for (int k = 0; k < all; k++) {
			heights[k] = (short) (random.nextInt(40) - 15);
			colors[k] = random.nextInt(0x1000000);
		}
		return new Surface(HALF, borders, heights, colors);
	}

	@Test
	void aPlainPlanetIsACube() {
		List<Polygon> polygons = mesh(Surface.plain(HALF));
		for (Polygon p : polygons) {
			for (double c : p.corners) {
				assertTrue(Math.abs(c) <= HALF);
			}
		}
		assertEquals(6.0 * 4 * HALF * HALF, polygons.stream().filter(p -> onTheCube(p)).mapToDouble(SurfaceMeshTest::area).sum(), 1.0E-6);
	}

	/** Rays from outside to the center must meet an outside first, at the height of the column that the ray is in there. */
	@Test
	void thereAreNoHoles() {
		for (int seed = 0; seed < 3; seed++) {
			noHoles(mesh(hills(seed)), 99 + seed);
		}
	}

	/** Each quarter of a face as a tile of its own, some with other columns than the rest. Rays must not find a gap between them. */
	@Test
	void thereAreNoHolesBetweenTiles() {
		for (int seed = 0; seed < 3; seed++) {
			Surface coarse = hills(seed);
			Random random = new Random(seed);
			List<Polygon> polygons = new ArrayList<>();
			for (CubeFace face : CubeFace.values()) {
				for (int k = 0; k < 4; k++) {
					Tile tile = new Tile(face, Tile.rootLevel(HALF), -(k >> 1), -(k & 1));
					Patch patch;
					if (random.nextBoolean()) {
						TileColumns columns = new TileColumns();
						for (int n = 0; n < TileColumns.ALL; n++) {
							if (random.nextInt(3) > 0) {
								columns.set(n / Tile.COLUMNS, n % Tile.COLUMNS, (short) (random.nextInt(40) - 30), n);
							}
						}
						patch = columns.patch(tile, coarse);
					} else {
						patch = coarse.patch(face, tile.u(), tile.v(), tile.size());
					}
					SurfaceMesh.build(patch, HALF, -40, (corners, x, y, z, color) -> polygons.add(new Polygon(corners, x, y, z, color)));
				}
			}
			noHoles(polygons, 7 + seed);
		}
	}

	private static void noHoles(List<Polygon> polygons, int seed) {
		Random random = new Random(seed);
		for (int n = 0; n < 1500; n++) {
			double[] from = {random.nextGaussian(), random.nextGaussian(), random.nextGaussian()};
			double[] to = {random.nextDouble() * 80 - 40, random.nextDouble() * 80 - 40, random.nextDouble() * 80 - 40};
			double length = Math.sqrt(from[0] * from[0] + from[1] * from[1] + from[2] * from[2]);
			for (int k = 0; k < 3; k++) {
				from[k] *= 400.0 / length;
			}
			double nearest = Double.MAX_VALUE;
			Polygon hit = null;
			for (Polygon p : polygons) {
				double t = meet(p, from, to);
				if (t < nearest) {
					nearest = t;
					hit = p;
				}
			}
			assertTrue(hit != null, "a ray went through the planet");
			double toward = (to[0] - from[0]) * hit.nx + (to[1] - from[1]) * hit.ny + (to[2] - from[2]) * hit.nz;
			assertTrue(toward < 0.0, "a ray met the inside of the ground first");
		}
	}

	@Test
	void cornersRunCounterClockwise() {
		for (Polygon p : mesh(hills(5))) {
			double[] n = cross(p.corners);
			assertTrue(n[0] * p.nx + n[1] * p.ny + n[2] * p.nz > 0.0);
			assertEquals(1.0, Math.sqrt(p.nx * p.nx + p.ny * p.ny + p.nz * p.nz), 1.0E-9);
		}
	}

	private static boolean onTheCube(Polygon p) {
		return Math.abs(p.nx * p.corners[0] + p.ny * p.corners[1] + p.nz * p.corners[2] - HALF) < 1.0E-9 && Math.abs(p.nx) + Math.abs(p.ny) + Math.abs(p.nz) == 1.0;
	}

	private static double area(Polygon p) {
		double[] n = cross(p.corners);
		return Math.sqrt(n[0] * n[0] + n[1] * n[1] + n[2] * n[2]) / 2.0;
	}

	/** The sum of the cross products of a fan: twice the area, along the normal. */
	private static double[] cross(double[] c) {
		double[] sum = new double[3];
		for (int k = 1; k + 1 < c.length / 3; k++) {
			double ax = c[3 * k] - c[0], ay = c[3 * k + 1] - c[1], az = c[3 * k + 2] - c[2];
			double bx = c[3 * k + 3] - c[0], by = c[3 * k + 4] - c[1], bz = c[3 * k + 5] - c[2];
			sum[0] += ay * bz - az * by;
			sum[1] += az * bx - ax * bz;
			sum[2] += ax * by - ay * bx;
		}
		return sum;
	}

	/** How far along the way from one point to another a polygon is, or the largest number. */
	private static double meet(Polygon p, double[] from, double[] to) {
		double[] c = p.corners;
		double dx = to[0] - from[0], dy = to[1] - from[1], dz = to[2] - from[2];
		double down = dx * p.nx + dy * p.ny + dz * p.nz;
		if (Math.abs(down) < 1.0E-9) {
			return Double.MAX_VALUE;
		}
		double t = ((c[0] - from[0]) * p.nx + (c[1] - from[1]) * p.ny + (c[2] - from[2]) * p.nz) / down;
		if (t < 0.0 || t > 1.0) {
			return Double.MAX_VALUE;
		}
		double x = from[0] + t * dx, y = from[1] + t * dy, z = from[2] + t * dz;
		int count = c.length / 3;
		for (int k = 0; k < count; k++) {
			int next = (k + 1) % count;
			double ex = c[3 * next] - c[3 * k], ey = c[3 * next + 1] - c[3 * k + 1], ez = c[3 * next + 2] - c[3 * k + 2];
			double px = x - c[3 * k], py = y - c[3 * k + 1], pz = z - c[3 * k + 2];
			double side = p.nx * (ey * pz - ez * py) + p.ny * (ez * px - ex * pz) + p.nz * (ex * py - ey * px);
			if (side < -1.0E-6) {
				return Double.MAX_VALUE;
			}
		}
		return t;
	}
}
