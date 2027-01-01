package dev.cubismspace.test;

import dev.cubismspace.Space;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** The space dimension, on a server whose overworld is a cube. */
@GameTestHolder(CubismSpaceTest.MOD_ID)
@PrefixGameTestTemplate(false)
public final class SpaceTests {
	private static final int BOTTOM = -512;
	private static final int TOP = 511;

	/** Every test needs a structure. This one is a single block of air. */
	private static final String EMPTY = "empty";

	@GameTest(template = EMPTY)
	public static void chunksAreAir(GameTestHelper helper) {
		ServerLevel space = space(helper);
		helper.assertValueEqual(space.getMinBuildHeight(), BOTTOM, "the bottom");
		helper.assertValueEqual(space.getMaxBuildHeight(), TOP + 1, "the top");
		for (int x : new int[] {0, -300, 7000}) {
			LevelChunk chunk = space.getChunkAt(new BlockPos(x, 0, x));
			for (int i = 0; i < chunk.getSectionsCount(); i++) {
				helper.assertTrue(chunk.getSection(i).hasOnlyAir(), "blocks in section " + chunk.getSectionYFromSectionIndex(i) + " at " + x);
			}
			helper.assertTrue(chunk.getBlockEntities().isEmpty(), "block entities at " + x);
		}
		helper.succeed();
	}

	@GameTest(template = EMPTY)
	public static void blocksGoFromTheBottomToTheTop(GameTestHelper helper) {
		ServerLevel space = space(helper);
		for (int y : new int[] {BOTTOM, 0, TOP}) {
			BlockPos pos = new BlockPos(40, y, 40);
			helper.assertTrue(space.setBlockAndUpdate(pos, Blocks.STONE.defaultBlockState()), "no block at Y " + y);
			helper.assertTrue(space.getBlockState(pos).is(Blocks.STONE), "the block is gone at Y " + y);
			space.removeBlock(pos, false);
		}
		for (int y : new int[] {BOTTOM - 1, TOP + 1}) {
			helper.assertFalse(space.setBlockAndUpdate(new BlockPos(40, y, 40), Blocks.STONE.defaultBlockState()), "a block at Y " + y);
		}
		helper.succeed();
	}

	/** No mobs, no structures and no rain. The biome decides all three, and mods can add to a biome. */
	@GameTest(template = EMPTY)
	public static void nothingComesByItself(GameTestHelper helper) {
		ServerLevel space = space(helper);
		BlockPos pos = new BlockPos(0, 100, 0);
		Biome biome = space.getBiome(pos).value();
		for (MobCategory category : MobCategory.values()) {
			helper.assertTrue(biome.getMobSettings().getMobs(category).isEmpty(), "mobs of " + category);
		}
		helper.assertTrue(space.getChunkSource().getGeneratorState().possibleStructureSets().isEmpty(), "structures");
		ServerLevel overworld = helper.getLevel().getServer().overworld();
		overworld.setWeatherParameters(0, 6000, true, true);
		space.setRainLevel(1.0F);
		helper.assertTrue(space.isRaining(), "the rain of the overworld did not reach the level, so this tests nothing");
		helper.assertFalse(space.isRainingAt(pos), "rain");
		space.setRainLevel(0.0F);
		overworld.setWeatherParameters(6000, 0, false, false);
		helper.succeed();
	}

	/** The sun stands still for the light, and the clock that the planets go by does not. */
	@GameTest(template = EMPTY)
	public static void theSunStandsAndTheClockRuns(GameTestHelper helper) {
		ServerLevel space = space(helper);
		ServerLevel overworld = helper.getLevel().getServer().overworld();
		long before = overworld.getDayTime();
		overworld.setDayTime(18000);
		helper.assertValueEqual(space.getDayTime(), 18000L, "the clock in space");
		helper.assertValueEqual(space.getTimeOfDay(1.0F), 0.0F, "the angle of the sun in space");
		overworld.setDayTime(before);
		helper.succeed();
	}

	@GameTest(template = EMPTY)
	public static void aCommandGoesThereAndBack(GameTestHelper helper) {
		var server = helper.getLevel().getServer();
		MockPlayer mock = MockPlayer.join(server, "traveler", 2);
		ServerPlayer player = mock.player();
		player.teleportTo(server.overworld(), 0.5, 200.0, 0.5, 0.0F, 0.0F);
		run(player, "execute in cubismspace:space run tp @s 10.5 100 -20.5");
		helper.assertValueEqual(player.level().dimension(), Space.LEVEL, "the dimension after the way there");
		helper.assertTrue(player.position().distanceTo(new Vec3(10.5, 100.0, -20.5)) < 0.01, "arrived at " + player.position());
		run(player, "execute in minecraft:overworld run tp @s 0.5 200 0.5");
		helper.assertValueEqual(player.level().dimension(), Level.OVERWORLD, "the dimension after the way back");
		mock.leave();
		helper.succeed();
	}

	private static void run(ServerPlayer player, String command) {
		player.getServer().getCommands().performPrefixedCommand(player.createCommandSourceStack().withPermission(2), command);
	}

	private static ServerLevel space(GameTestHelper helper) {
		ServerLevel space = helper.getLevel().getServer().getLevel(Space.LEVEL);
		helper.assertTrue(space != null, "there is no " + Space.LEVEL.location());
		return space;
	}

	private SpaceTests() {
	}
}
