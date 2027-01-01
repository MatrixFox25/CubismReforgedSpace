package dev.cubismspace.geometry;

import java.util.Arrays;

/**
 * The ground of a planet as columns, each with one height and one color. Every face has the same square grid. The grid goes on
 * past the edges of the face, as the ground does: hills at an edge reach up to the diagonal between two faces.
 *
 * @param half    half the width of the planet, which is the height 0
 * @param borders the borders of the columns along u and v, from the middle of the face
 * @param heights by face, u and v
 * @param colors  0xRRGGBB, in the same order
 */
public record Surface(int half, double[] borders, short[] heights, int[] colors) {
	private static final int UNKNOWN = 0x6E7B8A;

	public Surface {
		int cells = borders.length - 1;
		int all = CubeFace.values().length * cells * cells;
		if (half <= 0 || cells < 1 || heights.length != all || colors.length != all) {
			throw new IllegalArgumentException("A surface of half " + half + " with " + cells + " cells, " + heights.length + " heights and " + colors.length + " colors");
		}
	}

	/** A bare cube, for a planet whose ground is not known yet. */
	public static Surface plain(int half) {
		int[] colors = new int[CubeFace.values().length];
		Arrays.fill(colors, UNKNOWN);
		return new Surface(half, new double[] {-half, half}, new short[colors.length], colors);
	}

	/** The columns along a side of the grid. */
	public int cells() {
		return this.borders.length - 1;
	}

	public int index(CubeFace face, int i, int j) {
		return (face.ordinal() * this.cells() + i) * this.cells() + j;
	}
}
