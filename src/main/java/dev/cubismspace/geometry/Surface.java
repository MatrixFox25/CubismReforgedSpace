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

	/** The index of the column at a place of a face, or of the nearest one for a place past the grid. */
	public int at(CubeFace face, double u, double v) {
		return this.index(face, this.cell(u), this.cell(v));
	}

	private int cell(double at) {
		int found = Arrays.binarySearch(this.borders, at);
		return Math.clamp(found >= 0 ? found : -found - 2, 0, this.cells() - 1);
	}

	/** The lowest height of all columns. */
	public int lowest() {
		int lowest = Short.MAX_VALUE;
		for (short height : this.heights) {
			lowest = Math.min(lowest, height);
		}
		return lowest;
	}

	/** A whole face. */
	public Patch patch(CubeFace face) {
		return this.patch(face, this.borders[0], this.borders[0], this.borders[this.cells()] - this.borders[0]);
	}

	/** The columns in a square of a face that starts at (u, v), cut at its sides, or null when there are none. */
	public Patch patch(CubeFace face, double u, double v, double size) {
		double[] us = this.between(u, u + size);
		double[] vs = this.between(v, v + size);
		if (us.length < 2 || vs.length < 2) {
			return null;
		}
		int width = vs.length - 1;
		short[] heights = new short[(us.length - 1) * width];
		int[] colors = new int[heights.length];
		for (int i = 0; i + 1 < us.length; i++) {
			for (int j = 0; j < width; j++) {
				int from = this.at(face, (us[i] + us[i + 1]) / 2.0, (vs[j] + vs[j + 1]) / 2.0);
				heights[i * width + j] = this.heights[from];
				colors[i * width + j] = this.colors[from];
			}
		}
		return new Patch(face, us, vs, heights, colors);
	}

	private double[] between(double from, double to) {
		double start = Math.max(from, this.borders[0]);
		double end = Math.min(to, this.borders[this.cells()]);
		if (start >= end) {
			return new double[0];
		}
		double[] inside = Arrays.stream(this.borders).filter(border -> border > start && border < end).toArray();
		double[] all = new double[inside.length + 2];
		all[0] = start;
		System.arraycopy(inside, 0, all, 1, inside.length);
		all[all.length - 1] = end;
		return all;
	}
}
