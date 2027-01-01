package dev.cubismspace;

import net.neoforged.fml.common.Mod;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@Mod(CubismSpace.MOD_ID)
public final class CubismSpace {
	public static final String MOD_ID = "cubismspace";
	public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

	public CubismSpace() {
		LOGGER.info("Cubism Reforged: Space loaded");
	}
}
