package dev.cubismspace.geometry;

import java.util.Arrays;

/** The columns of a {@link Tile}, by u and then v. Some are not known: nobody was there yet. */
public final class TileColumns {
	public static final short UNKNOWN = Short.MIN_VALUE;
	public static final int ALL = Tile.COLUMNS * Tile.COLUMNS;

	public final short[] heights;
	/** 0xRRGGBB. An unknown column has 0. */
	public final int[] colors;

	public TileColumns() {
		this(new short[ALL], new int[ALL]);
		Arrays.fill(this.heights, UNKNOWN);
	}

	public TileColumns(short[] heights, int[] colors) {
		if (heights.length != ALL || colors.length != ALL) {
			throw new IllegalArgumentException("A tile with " + heights.length + " heights and " + colors.length + " colors");
		}
		this.heights = heights;
		this.colors = colors;
	}

	public TileColumns copy() {
		return new TileColumns(this.heights.clone(), this.colors.clone());
	}

	public static int index(int i, int j) {
		return i * Tile.COLUMNS + j;
	}

	/** Sets a column, and tells whether that changed it. */
	public boolean set(int i, int j, short height, int color) {
		int at = index(i, j);
		if (this.heights[at] == height && this.colors[at] == color) {
			return false;
		}
		this.heights[at] = height;
		this.colors[at] = color;
		return true;
	}

	/** Sets a column from the four of a finer tile that lie in it, and tells whether that changed it. */
	public boolean setFrom(int i, int j, TileColumns finer, int fineI, int fineJ) {
		int known = 0;
		int height = 0;
		int r = 0;
		int g = 0;
		int b = 0;
		for (int k = 0; k < 4; k++) {
			int at = index(fineI + (k >> 1), fineJ + (k & 1));
			if (finer.heights[at] != UNKNOWN) {
				known++;
				height += finer.heights[at];
				r += finer.colors[at] >> 16 & 0xFF;
				g += finer.colors[at] >> 8 & 0xFF;
				b += finer.colors[at] & 0xFF;
			}
		}
		if (known == 0) {
			return this.set(i, j, UNKNOWN, 0);
		}
		return this.set(i, j, (short) Math.round((float) height / known), r / known << 16 | g / known << 8 | b / known);
	}

	/** A number that differs when the columns differ, and is never 0, which stands for no columns at all. */
	public int stamp() {
		int stamp = 31 * Arrays.hashCode(this.heights) + Arrays.hashCode(this.colors);
		return stamp == 0 ? 1 : stamp;
	}

	/** The columns as a patch. What is not known comes from the coarse ground of the planet. */
	public Patch patch(Tile tile, Surface coarse) {
		double[] u = new double[Tile.COLUMNS + 1];
		double[] v = new double[Tile.COLUMNS + 1];
		for (int k = 0; k <= Tile.COLUMNS; k++) {
			u[k] = tile.u() + k * tile.column();
			v[k] = tile.v() + k * tile.column();
		}
		short[] heights = this.heights.clone();
		int[] colors = this.colors.clone();
		for (int i = 0; i < Tile.COLUMNS; i++) {
			for (int j = 0; j < Tile.COLUMNS; j++) {
				int at = index(i, j);
				if (heights[at] == UNKNOWN) {
					int from = coarse.at(tile.face(), (u[i] + u[i + 1]) / 2.0, (v[j] + v[j + 1]) / 2.0);
					heights[at] = coarse.heights()[from];
					colors[at] = coarse.colors()[from];
				}
			}
		}
		return new Patch(tile.face(), u, v, heights, colors);
	}
}
