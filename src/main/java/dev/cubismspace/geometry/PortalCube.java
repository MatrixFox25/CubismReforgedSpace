package dev.cubismspace.geometry;

/**
 * The cube of six portals around a planet, in positions relative to the center of the planet. The same cube stands in the near
 * space of the planet and in the space dimension, so a position in the one is the same position in the other.
 *
 * @param half the distance from the center of the planet to the middle of each portal
 */
public record PortalCube(double half) {
	/** The portals are never higher than this over the middle of a face. Around a large planet the way up would take too long. */
	public static final double MAX_ALTITUDE = 2200.0;
	/** The largest planet with portals, by half its size. Past this, the numbers are too large for the physics of ships. */
	public static final double MAX_PLANET_HALF = 4096.0;
	/**
	 * How far past a portal someone still goes through it. A server can miss the tick of the passing, when it lags or when another
	 * mod stops the change of dimension once. Much farther out it is someone who came there by a command.
	 */
	public static final double REACH = 64.0;

	/**
	 * @param planetHalf half the size of the planet
	 * @param pullEnd    the distance from the center where the pull of the planet ends
	 */
	public static PortalCube around(double planetHalf, double pullEnd) {
		return new PortalCube(Math.min(pullEnd, planetHalf + MAX_ALTITUDE));
	}

	/** True when someone at a position, who got there by a step, flies out of the cube. */
	public boolean passesOut(double x, double y, double z, double stepX, double stepY, double stepZ) {
		double now = distance(x, y, z);
		return now >= this.half && now < this.half + REACH && now > distance(x - stepX, y - stepY, z - stepZ);
	}

	/** True when someone at a position, who got there by a step, flies into the cube. */
	public boolean passesIn(double x, double y, double z, double stepX, double stepY, double stepZ) {
		double now = distance(x, y, z);
		return now < this.half && now >= this.half - REACH && now < distance(x - stepX, y - stepY, z - stepZ);
	}

	/** Half the size of the cube around the center that a position is on. */
	private static double distance(double x, double y, double z) {
		return Math.max(Math.abs(x), Math.max(Math.abs(y), Math.abs(z)));
	}
}
