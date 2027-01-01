package dev.cubismspace.test;

import io.netty.buffer.Unpooled;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.StreamSupport;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.protocol.game.ClientboundLevelChunkWithLightPacket;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Measures what five players cost a dedicated server, each with a view of their own, by {@code ./gradlew runMeasure}.
 * {@code -Plevel=minecraft:overworld} measures another dimension. Lines of the report start with {@code MEASURE}.
 */
final class LoadMeasure {
	private static final Logger LOGGER = LoggerFactory.getLogger("cubismspace-measure");
	private static final String LEVEL = System.getProperty("cubismspace.measure.level");
	private static final int VIEW = 10;
	/**
	 * Over five faces of a cube of 48 chunks, in the coordinates of the cube, which commands take there, with 0 at its center.
	 * Like the places in space, they are so far apart that no two players load the same chunk.
	 */
	private static final int[][] ON_THE_CUBE = {{0, 500, 0}, {500, 0, 0}, {-500, 0, 0}, {0, 0, 500}, {0, 0, -500}};
	private static final int[][] IN_SPACE = {{0, 100, 0}, {1000, 100, 0}, {-1000, 100, 0}, {0, 100, 1000}, {0, 100, -1000}};
	private static final int WARM_UP = 100;
	private static final int SAMPLE = 300;
	private static final int STORM = 1200;

	private static final List<MockPlayer> players = new ArrayList<>();
	private static int ticks;
	private static int phase;
	private static int lastCount;
	private static long heapBefore;
	private static long began;
	private static long tickBegan;
	private static long spent;

	static void register() {
		NeoForge.EVENT_BUS.addListener((ServerTickEvent.Pre event) -> tickBegan = System.nanoTime());
		NeoForge.EVENT_BUS.addListener((ServerTickEvent.Post event) -> tick(event.getServer(), System.nanoTime() - tickBegan));
	}

	private static void tick(MinecraftServer server, long nanos) {
		ServerLevel level = server.getLevel(ResourceKey.create(Registries.DIMENSION, ResourceLocation.parse(LEVEL)));
		players.forEach(MockPlayer::receive);
		ticks++;
		spent += nanos;
		int count = level.getChunkSource().getLoadedChunksCount();
		switch (phase) {
			case 0 -> {
				if (ticks == WARM_UP) {
					heapBefore = heap();
					LOGGER.info("MEASURE {} from Y {} to {}, before: {} chunks, {} MB", LEVEL, level.getMinBuildHeight(), level.getMaxBuildHeight() - 1, count, heapBefore >> 20);
					began = System.nanoTime();
					server.getPlayerList().setViewDistance(VIEW);
					for (int[] place : level.dimension() == Level.OVERWORLD ? ON_THE_CUBE : IN_SPACE) {
						String name = "measure" + players.size();
						players.add(MockPlayer.join(server, name, VIEW));
						server.getCommands().performPrefixedCommand(server.createCommandSourceStack(),
							"execute in " + LEVEL + " run tp " + name + " " + place[0] + " " + place[1] + " " + place[2]);
					}
					next();
				}
			}
			case 1 -> {
				// Five more seconds after the last view is whole, as the chunks around the views load too.
				if (count != lastCount || !players.stream().allMatch(mock -> seesAll(level, mock.player().chunkPosition()))) {
					lastCount = count;
					ticks = 0;
				} else if (ticks >= 100) {
					LOGGER.info("MEASURE loaded {} chunks in {} s, players at {}, ground under them at Y {}", count, (System.nanoTime() - began) / 1_000_000_000L - 5,
						players.stream().map(mock -> mock.player().blockPosition().toShortString()).toList(),
						players.stream().map(mock -> level.getHeight(Heightmap.Types.WORLD_SURFACE, mock.player().getBlockX(), mock.player().getBlockZ())).toList());
					next();
				}
			}
			case 2 -> {
				if (ticks == SAMPLE) {
					LOGGER.info("MEASURE tick time {} ms over {} ticks", spent / 1_000_000.0 / SAMPLE, SAMPLE);
					long added = heap() - heapBefore;
					LOGGER.info("MEASURE memory {} MB more, {} KB for each chunk", added >> 20, added / 1024 / count);
					LevelChunk chunk = level.getChunk(0, 0);
					RegistryFriendlyByteBuf buffer = new RegistryFriendlyByteBuf(Unpooled.buffer(), server.registryAccess());
					ClientboundLevelChunkWithLightPacket.STREAM_CODEC.encode(buffer, new ClientboundLevelChunkWithLightPacket(chunk, level.getLightEngine(), null, null));
					LOGGER.info("MEASURE packet of a chunk {} bytes", buffer.readableBytes());
					// Dark ground for mobs to come to, and a storm.
					for (MockPlayer mock : players) {
						BlockPos at = mock.player().blockPosition().offset(30, -20, 0);
						for (BlockPos pos : BlockPos.betweenClosed(at.offset(-12, 0, -12), at.offset(12, 0, 12))) {
							level.setBlock(pos, Blocks.STONE.defaultBlockState(), 3);
							level.setBlock(pos.above(4), Blocks.STONE.defaultBlockState(), 3);
						}
					}
					server.overworld().setWeatherParameters(0, 24000, true, true);
					server.overworld().setDayTime(18000);
					// As fast as it goes. Spawning counts ticks, not seconds.
					server.tickRateManager().requestGameToSprint(STORM);
					next();
				}
			}
			case 3 -> {
				if (ticks == STORM) {
					long mobs = StreamSupport.stream(level.getAllEntities().spliterator(), false).filter(Mob.class::isInstance).count();
					LOGGER.info("MEASURE after {} ticks of storm at night, with dark ground beside each player: {} mobs, chunks {}, tick time {} ms", STORM, mobs, count, spent / 1_000_000.0 / STORM);
					LOGGER.info("MEASURE done");
					next();
					players.forEach(MockPlayer::leave);
					players.clear();
					server.halt(false);
				}
			}
			default -> {
			}
		}
	}

	private static boolean seesAll(ServerLevel level, ChunkPos at) {
		return ChunkPos.rangeClosed(at, VIEW).allMatch(pos -> level.getChunkSource().getChunkNow(pos.x, pos.z) != null);
	}

	private static void next() {
		phase++;
		ticks = 0;
		spent = 0;
	}

	private static long heap() {
		for (int i = 0; i < 3; i++) {
			System.gc();
		}
		Runtime runtime = Runtime.getRuntime();
		return runtime.totalMemory() - runtime.freeMemory();
	}

	private LoadMeasure() {
	}
}
