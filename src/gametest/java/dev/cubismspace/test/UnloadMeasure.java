package dev.cubismspace.test;

import dev.cubismspace.Space;
import dev.cubismspace.link.CubismLink;
import java.util.TreeMap;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.ChunkEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Sends a player from the ground to space and watches the chunks of the overworld for ten minutes of the game, by
 * {@code ./gradlew runUnload}. First with no spawn chunks, then with those of the default rule. Lines start with {@code UNLOAD}.
 */
final class UnloadMeasure {
	private static final Logger LOGGER = LoggerFactory.getLogger("cubismspace-unload");
	private static final int TEN_MINUTES = 12000;
	private static final int[] RULES = {0, 2};

	private static MockPlayer mock;
	private static int round = -1;
	private static int ticks;
	private static int loads;
	private static int emptySince;
	private static int lastCount;
	private static final TreeMap<Integer, Integer> counts = new TreeMap<>();

	static void register() {
		NeoForge.EVENT_BUS.addListener((ServerTickEvent.Post event) -> tick(event.getServer()));
		NeoForge.EVENT_BUS.addListener((ChunkEvent.Load event) -> {
			if (event.getLevel() instanceof ServerLevel level && level == level.getServer().overworld()) {
				loads++;
			}
		});
	}

	private static void tick(MinecraftServer server) {
		ServerLevel home = server.overworld();
		int count = home.getChunkSource().getLoadedChunksCount();
		ticks++;
		if (round < 0) {
			if (ticks == 100) {
				mock = MockPlayer.join(server, "leaver", 10);
				next(server, home);
			}
			return;
		}
		if (ticks < 200) {
			// On the ground first, as the chunks around a player are what has to go.
			mock.receive();
			return;
		}
		if (ticks == 200) {
			CubismLink.Planet planet = CubismLink.planet(home);
			double half = planet.portals().half();
			LOGGER.info("UNLOAD spawnChunkRadius {}: {} chunks with a player on the ground", RULES[round], count);
			mock.hold(home, planet.stored(new Vec3(5.0, half - 3.0, 5.0)), 1);
			mock.move(new Vec3(0.0, 1.5, 0.0), 30);
			mock.receive();
			LOGGER.info("UNLOAD near the portal the player keeps {} chunks of the overworld", home.getChunkSource().getLoadedChunksCount());
			// Past the distance where a portal loads what is behind it.
			mock.move(new Vec3(0.0, 1.5, 0.0), 200);
			LOGGER.info("UNLOAD the player is in {} at {}", mock.player().level().dimension().location(), mock.player().position());
			loads = 0;
			server.tickRateManager().requestGameToSprint(TEN_MINUTES + 400);
			return;
		}
		mock.receive();
		if (count != lastCount) {
			lastCount = count;
			emptySince = ticks;
			counts.put(ticks - 200, count);
		}
		if (ticks == 200 + TEN_MINUTES) {
			LOGGER.info("UNLOAD chunks by ticks since the player left: {}", counts);
			LOGGER.info("UNLOAD the last change was after {} ticks, {} chunks stay, {} were loaded since the player left", emptySince - 200, count, loads);
			LOGGER.info("UNLOAD space has {} chunks", server.getLevel(Space.LEVEL).getChunkSource().getLoadedChunksCount());
			if (round + 1 < RULES.length) {
				next(server, home);
			} else {
				LOGGER.info("UNLOAD done");
				round = 99;
				mock.leave();
				server.halt(false);
			}
		}
	}

	private static void next(MinecraftServer server, ServerLevel home) {
		round++;
		ticks = 0;
		counts.clear();
		home.getGameRules().getRule(GameRules.RULE_SPAWN_CHUNK_RADIUS).set(RULES[round], server);
		mock.hold(home, new Vec3(0.5, 120.0, 0.5), 1);
	}

	private UnloadMeasure() {
	}
}
