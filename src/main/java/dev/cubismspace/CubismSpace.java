package dev.cubismspace;

import dev.cubismspace.picture.PictureServer;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@Mod(CubismSpace.MOD_ID)
public final class CubismSpace {
	public static final String MOD_ID = "cubismspace";
	public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

	public CubismSpace(IEventBus modBus) {
		Weightlessness.register(NeoForge.EVENT_BUS);
		RoundTrip.register(NeoForge.EVENT_BUS);
		PictureServer.register(modBus, NeoForge.EVENT_BUS);
		LOGGER.info("Cubism Reforged: Space loaded");
	}
}
