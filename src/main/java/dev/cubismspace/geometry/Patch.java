package dev.cubismspace.geometry;

/**
 * Columns of one face between borders along {@code u} and {@code v}, each with one height and one color.
 *
 * @param heights over the surface of the planet, by u and then v
 * @param colors  0xRRGGBB, in the same order
 */
public record Patch(CubeFace face, double[] u, double[] v, short[] heights, int[] colors) {
	public Patch {
		int all = (u.length - 1) * (v.length - 1);
		if (u.length < 2 || v.length < 2 || heights.length != all || colors.length != all) {
			throw new IllegalArgumentException("A patch of " + u.length + " by " + v.length + " borders with " + heights.length + " heights and " + colors.length + " colors");
		}
	}

	int index(int i, int j) {
		return i * (this.v.length - 1) + j;
	}

	/** The lowest height of its columns. */
	public int lowest() {
		int lowest = Short.MAX_VALUE;
		for (short height : this.heights) {
			lowest = Math.min(lowest, height);
		}
		return lowest;
	}
}
