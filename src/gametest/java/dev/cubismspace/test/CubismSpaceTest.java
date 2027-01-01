package dev.cubismspace.test;

import net.neoforged.fml.common.Mod;

/** The tests are a mod of their own, so that none of them is in the jar for players. */
@Mod(CubismSpaceTest.MOD_ID)
public final class CubismSpaceTest {
	public static final String MOD_ID = "cubismspace_test";

	public CubismSpaceTest() {
		if (Boolean.getBoolean("cubismspace.measure")) {
			LoadMeasure.register();
		}
		if (Boolean.getBoolean("cubismspace.unload")) {
			UnloadMeasure.register();
		}
	}
}
