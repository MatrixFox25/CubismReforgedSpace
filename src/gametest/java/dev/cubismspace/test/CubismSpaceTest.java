package dev.cubismspace.test;

import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;

/** The tests are a mod of their own, so that none of them is in the jar for players. */
@Mod(CubismSpaceTest.MOD_ID)
public final class CubismSpaceTest {
	public static final String MOD_ID = "cubismspace_test";

	public CubismSpaceTest(IEventBus modBus) {
		if (ModList.get().isLoaded("sable")) {
			modBus.addListener(RegisterGameTestsEvent.class, event -> {
				event.register(ShipTests.class);
				event.register(CrewTests.class);
				event.register(RopeTests.class);
				event.register(DriveTests.class);
			});
		}
		if (Boolean.getBoolean("cubismspace.measure")) {
			LoadMeasure.register();
		}
		if (System.getProperty("cubismspace.crash") != null) {
			CrashMeasure.register();
		}
		if (Boolean.getBoolean("cubismspace.unload")) {
			UnloadMeasure.register();
		}
	}
}
