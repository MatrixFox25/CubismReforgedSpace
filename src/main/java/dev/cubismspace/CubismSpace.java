package dev.cubismspace;

import dev.cubismspace.picture.PictureServer;
import dev.cubismspace.portal.SpacePortals;
import dev.cubismspace.ship.Crew;
import dev.cubismspace.ship.Ships;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@Mod(CubismSpace.MOD_ID)
public final class CubismSpace {
	public static final String MOD_ID = "cubismspace";
	public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

	public CubismSpace(IEventBus modBus, ModContainer mod) {
		Weightlessness.register(NeoForge.EVENT_BUS);
		SpacePortals.register(mod, modBus, NeoForge.EVENT_BUS);
		PictureServer.register(modBus, NeoForge.EVENT_BUS);
		if (Ships.LOADED) {
			Crew.register(NeoForge.EVENT_BUS);
		}
		LOGGER.info("Cubism Reforged: Space loaded");
	}
}
