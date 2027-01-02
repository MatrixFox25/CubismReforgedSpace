package dev.cubismspace.geometry;

/**
 * A square of one face at one level of detail. All tiles have {@link #COLUMNS} columns along a side. On level 0 a column is
 * {@link #FINEST} blocks wide, and on each next level twice as wide, so four tiles make one of the next level.
 *
 * @param i the place along u, counted in tiles of this level from the middle of the face
 * @param j the same along v
 */
public record Tile(CubeFace face, int level, int i, int j) {
	public static final int COLUMNS = 64;
	public static final int FINEST = 2;
	/** How far past the edge of a face its ground can reach, in blocks: no hill is as high. */
	public static final int REACH = 128;
	private static final int MAX_LEVEL = 15;

	/** The level on which four tiles hold a whole face: -1 and 0 along each way. */
	public static int rootLevel(int half) {
		int level = 0;
		while (size(level) < half + REACH) {
			level++;
		}
		return level;
	}

	private static int size(int level) {
		return COLUMNS * FINEST << level;
	}

	/** The width of a column in blocks. */
	public int column() {
		return FINEST << this.level;
	}

	/** The width of the tile in blocks. */
	public int size() {
		return size(this.level);
	}

	/** The lowest u of the tile. */
	public int u() {
		return this.i * this.size();
	}

	public int v() {
		return this.j * this.size();
	}

	public Tile parent() {
		return new Tile(this.face, this.level + 1, this.i >> 1, this.j >> 1);
	}

	public Tile child(int di, int dj) {
		return new Tile(this.face, this.level - 1, 2 * this.i + di, 2 * this.j + dj);
	}

	/** Whether ground of a planet can lie in this tile. */
	public boolean touches(int half) {
		int end = half + REACH;
		return this.u() < end && this.u() + this.size() > -end && this.v() < end && this.v() + this.size() > -end;
	}

	/** Whether a planet has this tile. A client can ask for anything. */
	public boolean valid(int half) {
		return this.level >= 0 && this.level <= rootLevel(half) && Math.abs((long) this.i) < 1 << 20 && Math.abs((long) this.j) < 1 << 20 && this.touches(half);
	}

	public long pack() {
		return (long) this.face.ordinal() << 48 | (long) this.level << 44 | (this.i & 0x3FFFFFL) << 22 | this.j & 0x3FFFFFL;
	}

	/** Turns a number back. It can come from anyone, so a number that is no tile gives null. */
	public static Tile unpack(long packed) {
		int face = (int) (packed >>> 48);
		int level = (int) (packed >>> 44 & 0xF);
		if (face >= CubeFace.values().length || level > MAX_LEVEL) {
			return null;
		}
		return new Tile(CubeFace.values()[face], level, (int) (packed << 20 >> 42), (int) (packed << 42 >> 42));
	}
}
