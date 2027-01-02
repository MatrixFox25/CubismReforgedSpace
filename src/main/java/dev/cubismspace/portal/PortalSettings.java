package dev.cubismspace.portal;

import net.neoforged.neoforge.common.ModConfigSpec;

/** The settings about portals. Those of the server count for everyone on it, and each client has its own for what it draws. */
public final class PortalSettings {
	public static final ModConfigSpec SERVER;
	public static final ModConfigSpec CLIENT;
	private static final ModConfigSpec.BooleanValue SPACE_TRAVEL;
	private static final ModConfigSpec.IntValue DRAW_DISTANCE;

	static {
		ModConfigSpec.Builder server = new ModConfigSpec.Builder();
		SPACE_TRAVEL = server
			.comment("Puts portals around the planet, by which players get to space and back. Without them there is no way there.")
			.define("spaceTravel", true);
		SERVER = server.build();
		ModConfigSpec.Builder client = new ModConfigSpec.Builder();
		DRAW_DISTANCE = client
			.comment("How near you have to be to a portal to see ships, blocks and players behind it, in blocks. Lower is faster.",
				"The planet and the sky show from everywhere.")
			.defineInRange("portalDrawDistance", 200, 16, (int) SpacePortal.LOAD_DISTANCE);
		CLIENT = client.build();
	}

	static boolean spaceTravel() {
		return SPACE_TRAVEL.get();
	}

	static double drawDistance() {
		return DRAW_DISTANCE.get();
	}

	private PortalSettings() {
	}
}
