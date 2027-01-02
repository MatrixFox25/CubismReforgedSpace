package dev.cubismspace.portal;

import dev.cubismspace.CubismSpace;
import dev.cubismspace.Space;
import dev.cubismspace.geometry.CubeFace;
import dev.cubismspace.geometry.PortalCube;
import dev.cubismspace.link.CubismLink;
import java.util.function.UnaryOperator;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.fml.event.config.ModConfigEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.server.ServerLifecycleHooks;
import qouteall.imm_ptl.core.api.PortalAPI;
import qouteall.imm_ptl.core.portal.global_portals.GlobalPortalStorage;

/**
 * The way to space and back: a cube of six flat portals around the planet, once in its near space and once in the space
 * dimension. All of them do the same plain shift, so the views of two portals fit together at the edge between them.
 */
public final class SpacePortals {
	public static void register(ModContainer mod, IEventBus modBus, IEventBus gameBus) {
		mod.registerConfig(ModConfig.Type.SERVER, PortalSettings.SERVER);
		modBus.addListener(SpacePortal::register);
		gameBus.addListener((ServerStartedEvent event) -> place(event.getServer(), PortalSettings.spaceTravel()));
		modBus.addListener((ModConfigEvent.Reloading event) -> {
			MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
			if (event.getConfig().getSpec() == PortalSettings.SERVER && server != null) {
				server.execute(() -> place(server, PortalSettings.spaceTravel()));
			}
		});
	}

	/**
	 * Immersive Portals saves its portals with the world. They are made anew at each start all the same, as the size of the
	 * planet, the settings or this mod can have changed since.
	 *
	 * @param open false to only take the portals away
	 */
	public static void place(MinecraftServer server, boolean open) {
		ServerLevel home = server.overworld();
		ServerLevel space = server.getLevel(Space.LEVEL);
		if (space == null) {
			CubismSpace.LOGGER.error("There is no space dimension, so there is no way to space");
			return;
		}
		GlobalPortalStorage.get(home).removePortals(SpacePortal::is);
		GlobalPortalStorage.get(space).removePortals(SpacePortal::is);
		CubismLink.Planet planet = CubismLink.planet(home);
		if (planet == null || !open) {
			return;
		}
		double half = planet.portals().half();
		for (CubeFace face : CubeFace.values()) {
			Vec3 middle = new Vec3(face.x(0.0, half, 0.0), face.y(0.0, half, 0.0), face.z(0.0, half, 0.0));
			Vec3 along = new Vec3(face.x(1.0, 0.0, 0.0), face.y(1.0, 0.0, 0.0), face.z(1.0, 0.0, 0.0));
			Vec3 across = new Vec3(face.x(0.0, 0.0, 1.0), face.y(0.0, 0.0, 1.0), face.z(0.0, 0.0, 1.0));
			// A portal shows on the side where its two axes turn counterclockwise: from the inside at home, from the outside in space.
			add(home, space, planet.stored(middle), middle, along, across, 2.0 * (half + PortalCube.PAST_EDGE));
			add(space, home, middle, planet.stored(middle), across, along, 2.0 * half);
		}
	}

	private static void add(ServerLevel from, ServerLevel to, Vec3 here, Vec3 there, Vec3 width, Vec3 height, double size) {
		SpacePortal portal = new SpacePortal(SpacePortal.TYPE, from);
		portal.setOriginPos(here);
		portal.setOrientationAndSize(width, height, size, size);
		PortalAPI.setPortalTransformation(portal, to.dimension(), there, null, 1.0);
		// The sky and the planet are the same on both sides. So only blocks and entities are drawn through the portal, and the
		// rest stays as it is without one. That leaves no line to see, and costs less.
		portal.setFuseView(true);
		PortalAPI.addGlobalPortal(from, portal);
	}

	private SpacePortals() {
	}
}
