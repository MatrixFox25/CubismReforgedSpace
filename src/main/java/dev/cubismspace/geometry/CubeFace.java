package dev.cubismspace.geometry;

/**
 * The six faces of a planet, each with a frame of its own: {@code u} and {@code v} along the face, and {@code height} from the
 * center of the planet outward. The order and the frames are those of Cubism, which a test checks.
 */
public enum CubeFace {
	UP(1, 0, 0, 0, 1, 0, 0, 0, 1),
	EAST(0, 1, 0, -1, 0, 0, 0, 0, 1),
	DOWN(-1, 0, 0, 0, -1, 0, 0, 0, 1),
	WEST(0, -1, 0, 1, 0, 0, 0, 0, 1),
	SOUTH(1, 0, 0, 0, 0, -1, 0, 1, 0),
	NORTH(1, 0, 0, 0, 0, 1, 0, -1, 0);

	/** The rows of the turn from (u, height, v) to the axes of the planet. */
	private final int[] rows;

	CubeFace(int... rows) {
		this.rows = rows;
	}

	public double x(double u, double height, double v) {
		return this.rows[0] * u + this.rows[1] * height + this.rows[2] * v;
	}

	public double y(double u, double height, double v) {
		return this.rows[3] * u + this.rows[4] * height + this.rows[5] * v;
	}

	public double z(double u, double height, double v) {
		return this.rows[6] * u + this.rows[7] * height + this.rows[8] * v;
	}
}
