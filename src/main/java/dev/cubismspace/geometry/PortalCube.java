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
	 * The portals to space reach this far past the edges of the cube. Immersive Portals moves a ship when all of it is behind one
	 * portal, and lets go of it once it has left the opening. Over an edge, half of a ship is behind each of two portals, so it has
	 * to fly on past the edge. From inside the cube the other portals hide these parts. In space they would show, so the portals
	 * back have none, and a ship that flies in needs none.
	 */
	public static final double PAST_EDGE = 256.0;

	/**
	 * @param planetHalf half the size of the planet
	 * @param pullEnd    the distance from the center where the pull of the planet ends
	 */
	public static PortalCube around(double planetHalf, double pullEnd) {
		return new PortalCube(Math.min(pullEnd, planetHalf + MAX_ALTITUDE));
	}

	/** Whether a place is on the side of the planet. */
	public boolean holds(double x, double y, double z) {
		return Math.max(Math.abs(x), Math.max(Math.abs(y), Math.abs(z))) < this.half;
	}
}
