package dev.cubismspace.test;

import dev.cubismspace.Space;
import dev.cubismspace.link.CubismLink;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import java.util.List;
import java.util.stream.Stream;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Kills the server while a ship goes through a portal, by {@code ./gradlew runCrash -Pships -Pcrash=<moment>}, and counts the ships
 * after the next start with {@code -Pcrash=check}. {@code -Pslot} names the folder. Lines start with {@code CRASH}. The moments:
 * {@code half} saves halfway and dies, {@code through} saves halfway and dies behind the portal, and {@code unload} dies there when
 * the chunks around the portal have unloaded at home. {@code space} and {@code home} save just one of the two levels before they
 * die there. The game always saves both, and after {@code home} there is no ship.
 */
final class CrashMeasure {
	private static final Logger LOGGER = LoggerFactory.getLogger("cubismspace-crash");
	private static final String MOMENT = System.getProperty("cubismspace.crash");
	private static int ticks;
	private static boolean saved;
	private static int arrived;

	static void register() {
		NeoForge.EVENT_BUS.addListener((ServerTickEvent.Post event) -> tick(event.getServer()));
	}

	private static void tick(MinecraftServer server) {
		ServerLevel home = server.overworld();
		ServerLevel space = server.getLevel(Space.LEVEL);
		CubismLink.Planet planet = CubismLink.planet(home);
		Vec3 portal = new Vec3(18.0, planet.portals().half(), -27.0);
		ticks++;
		if (ticks == 20) {
			ShipTests.area(home, planet.stored(portal), true);
			ShipTests.area(space, portal, true);
		}
		List<ServerSubLevel> ships = Stream.of(home, space).flatMap(level -> ShipTests.ships(level).stream()).toList();
		if (MOMENT.equals("check")) {
			if (ticks == 300) {
				for (ServerSubLevel ship : ships) {
					var box = ship.getPlot().getBoundingBox();
					boolean chest = ship.getLevel().getBlockEntity(new BlockPos(box.minX(), box.minY() + 1, box.minZ())) instanceof ChestBlockEntity found && found.getItem(5).getCount() == 6;
					LOGGER.info("CRASH {} in {} at {}, chest {}", ship.getUniqueId(), ship.getLevel().dimension().location(), ShipTests.at(ship), chest);
				}
				LOGGER.info("CRASH {} ships after the start", ships.size());
				server.halt(false);
			}
			return;
		}
		if (ticks == 200) {
			ServerSubLevel ship = ShipTests.plate(home, planet.stored(portal.subtract(0.0, 8.0, 0.0)), 4);
			CargoTests.load(home, ship);
			ShipTests.push(home, ship, new Vec3(0.0, 4.0, 0.0));
		}
		if (ticks <= 200) {
			return;
		}
		ServerSubLevel ship = ships.getFirst();
		boolean through = ship.getLevel() == space;
		if (!saved && !through && planet.fromCenter(ShipTests.at(ship)).y > portal.y - 0.3) {
			saved = true;
			server.saveEverything(true, true, true);
			LOGGER.info("CRASH saved halfway");
			if (MOMENT.equals("half")) {
				die();
			}
		}
		if (through && ++arrived == 5 && MOMENT.equals("unload")) {
			ShipTests.push(space, ship, Vec3.ZERO);
			ShipTests.area(home, planet.stored(portal), false);
		}
		if (through && arrived == (MOMENT.equals("unload") ? 400 : 5)) {
			LOGGER.info("CRASH the overworld has {} chunks", home.getChunkSource().getLoadedChunksCount());
			if (MOMENT.equals("space") || MOMENT.equals("home")) {
				(MOMENT.equals("space") ? space : home).save(null, true, false);
			}
			die();
		}
	}

	private static void die() {
		LOGGER.info("CRASH the server dies, {}", MOMENT);
		Runtime.getRuntime().halt(0);
	}

	private CrashMeasure() {
	}
}
