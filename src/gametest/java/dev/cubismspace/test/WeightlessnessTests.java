package dev.cubismspace.test;

import dev.cubismspace.Space;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.entity.vehicle.Boat;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.portal.DimensionTransition;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** No gravity, no void and no kick in space, and all of them again at home. Each test has a chunk of its own in space. */
@GameTestHolder(CubismSpaceTest.MOD_ID)
@PrefixGameTestTemplate(false)
public final class WeightlessnessTests {
	private static final String EMPTY = "empty";
	private static final int TICKS = 60;
	/** High over the up face. Tests run at random places, and some of those lie in the space of Cubism, where nothing falls. */
	private static final BlockPos HOME = new BlockPos(2, 250, 8);

	@GameTest(template = EMPTY, timeoutTicks = 400)
	public static void everythingStaysUp(GameTestHelper helper) {
		ServerLevel space = space(helper);
		Vec3 at = new Vec3(1008.5, 100.0, 8.5);
		inSpace(helper, at, () -> {
			List<Entity> entities = some(space, at);
			helper.runAfterDelay(TICKS, () -> {
				for (Entity entity : entities) {
					helper.assertTrue(entity.tickCount >= TICKS - 1, name(entity) + " does not tick, so the test shows nothing");
					helper.assertTrue(Math.abs(entity.getY() - at.y) < 0.01, name(entity) + " moved to Y " + entity.getY());
				}
				Entity pig = entities.getFirst();
				CompoundTag saved = pig.saveWithoutId(new CompoundTag());
				helper.assertFalse(saved.contains("NoGravity"), "the pig is saved without gravity");
				helper.assertTrue(((LivingEntity) pig).getAttribute(Attributes.GRAVITY).getModifiers().isEmpty(), "the gravity of the pig is changed");
				Vec3 home = HOME.getCenter();
				whenTicking(helper, helper.getLevel(), home, () -> {
					List<Entity> back = new ArrayList<>();
					// In a row, as things come to rest on a boat.
					for (Entity entity : entities) {
						back.add(entity.changeDimension(new DimensionTransition(helper.getLevel(), home.add(3.0 * back.size(), 0.0, 0.0), Vec3.ZERO, 0.0F, 0.0F,
							DimensionTransition.DO_NOTHING)));
					}
					helper.runAfterDelay(10, () -> {
						for (Entity entity : back) {
							helper.assertTrue(entity.getY() < home.y - 1.0, name(entity) + " does not fall at home, Y " + (entity.getY() - home.y));
							entity.discard();
						}
						done(helper, at);
					});
				});
			});
		});
	}

	@GameTest(template = EMPTY, timeoutTicks = 400)
	public static void spaceHasNoBottom(GameTestHelper helper) {
		ServerLevel space = space(helper);
		Vec3 at = new Vec3(1040.5, -700.0, 8.5);
		inSpace(helper, at, () -> {
			List<Entity> entities = some(space, at);
			MockPlayer mock = MockPlayer.join(space.getServer(), "deep", 2);
			mock.player().setGameMode(GameType.SURVIVAL);
			// New players are safe for 60 ticks.
			mock.hold(space, at, 100);
			float health = mock.player().getHealth();
			mock.leave();
			helper.assertValueEqual(health, mock.player().getMaxHealth(), "the health of a player");
			helper.runAfterDelay(TICKS, () -> {
				for (Entity entity : entities) {
					helper.assertTrue(entity.tickCount >= TICKS - 1, name(entity) + " does not tick, so the test shows nothing");
					helper.assertFalse(entity.isRemoved(), name(entity) + " is gone");
					helper.assertTrue(!(entity instanceof LivingEntity living) || living.getHealth() == living.getMaxHealth(), name(entity) + " is hurt");
					entity.discard();
				}
				done(helper, at);
			});
		});
	}

	@GameTest(template = EMPTY, timeoutTicks = 400)
	public static void sandStaysABlock(GameTestHelper helper) {
		ServerLevel space = space(helper);
		BlockPos at = new BlockPos(1072, 100, 8);
		BlockPos home = HOME.above(20);
		inSpace(helper, at.getCenter(), () -> whenTicking(helper, helper.getLevel(), home.getCenter(), () -> {
			space.setBlockAndUpdate(at, Blocks.SAND.defaultBlockState());
			helper.getLevel().setBlockAndUpdate(home, Blocks.SAND.defaultBlockState());
			helper.runAfterDelay(20, () -> {
				helper.assertTrue(space.getBlockState(at).is(Blocks.SAND), "the sand in space fell");
				helper.assertFalse(helper.getLevel().getBlockState(home).is(Blocks.SAND), "the sand at home did not fall");
				space.removeBlock(at, false);
				done(helper, at.getCenter());
			});
		}));
	}

	/** On a server without allow-flight. The count of vanilla must not go on either, or the player is kicked when it is home again. */
	@GameTest(template = EMPTY)
	public static void noKickForFloating(GameTestHelper helper) {
		ServerLevel space = space(helper);
		ServerLevel home = space.getServer().overworld();
		helper.assertFalse(space.getServer().isFlightAllowed(), "the server allows flight, so the test shows nothing");
		MockPlayer mock = MockPlayer.join(space.getServer(), "floater", 2);
		mock.player().setGameMode(GameType.SURVIVAL);
		boolean inSpace = mock.hold(space, new Vec3(1104.5, 100.0, 8.5), 400);
		boolean back = mock.hold(home, new Vec3(0.5, 300.0, 0.5), 40);
		boolean atHome = mock.hold(home, new Vec3(0.5, 300.0, 0.5), 100);
		mock.leave();
		helper.assertTrue(inSpace, "kicked in space");
		helper.assertTrue(back, "kicked after the way back");
		helper.assertFalse(atHome, "not kicked at home, so the test shows nothing");
		helper.succeed();
	}

	@GameTest(template = EMPTY)
	public static void sinkingIsNotAFall(GameTestHelper helper) {
		ServerLevel space = space(helper);
		MockPlayer mock = MockPlayer.join(space.getServer(), "diver", 2);
		mock.player().setGameMode(GameType.SURVIVAL);
		Vec3 at = new Vec3(1136.5, 100.0, 8.5);
		mock.hold(space, at, 2);
		mock.move(at, new Vec3(0.0, -1.0, 0.0), 50);
		double y = mock.player().getY();
		float fall = mock.player().fallDistance;
		mock.leave();
		helper.assertTrue(Math.abs(y - 50.0) < 0.01, "the player did not sink, but is at Y " + y);
		helper.assertValueEqual(fall, 0.0F, "the height of the fall after sinking 50 blocks");
		helper.succeed();
	}

	@GameTest(template = EMPTY)
	public static void noGlidingInSpace(GameTestHelper helper) {
		ServerLevel space = space(helper);
		MockPlayer mock = MockPlayer.join(space.getServer(), "glider", 2);
		ServerPlayer player = mock.player();
		player.setGameMode(GameType.SURVIVAL);
		player.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.ELYTRA));
		mock.hold(space.getServer().overworld(), new Vec3(0.5, 300.0, 0.5), 2);
		boolean atHome = player.tryToStartFallFlying();
		mock.hold(space, new Vec3(1168.5, 100.0, 8.5), 2);
		boolean goesOn = player.isFallFlying();
		boolean inSpace = player.tryToStartFallFlying();
		mock.leave();
		helper.assertTrue(atHome, "no gliding at home, so the test shows nothing");
		helper.assertFalse(goesOn, "the player still glides in space");
		helper.assertFalse(inSpace, "the player starts to glide in space");
		helper.succeed();
	}

	/** One of each kind, in a row along X inside one chunk. */
	private static List<Entity> some(ServerLevel level, Vec3 at) {
		ItemEntity item = new ItemEntity(level, at.x + 3.0, at.y, at.z, new ItemStack(Items.STICK), 0.0, 0.0, 0.0);
		Arrow arrow = new Arrow(level, at.x + 6.0, at.y, at.z, new ItemStack(Items.ARROW), null);
		FallingBlockEntity sand = new FallingBlockEntity(EntityType.FALLING_BLOCK, level);
		sand.setPos(at.add(9.0, 0.0, 0.0));
		Boat boat = new Boat(level, at.x + 12.0, at.y, at.z);
		var pig = EntityType.PIG.create(level);
		pig.setPos(at);
		List<Entity> entities = List.of(pig, item, arrow, sand, boat);
		entities.forEach(level::addFreshEntity);
		return entities;
	}

	private static String name(Entity entity) {
		return EntityType.getKey(entity.getType()).getPath();
	}

	private static void inSpace(GameTestHelper helper, Vec3 at, Runnable task) {
		whenTicking(helper, space(helper), at, task);
	}

	/** Keeps the chunk loaded, and runs the task when entities tick in it. */
	private static void whenTicking(GameTestHelper helper, ServerLevel level, Vec3 at, Runnable task) {
		force(level, at, true);
		helper.runAfterDelay(1, () -> {
			if (level.isPositionEntityTicking(BlockPos.containing(at))) {
				task.run();
			} else {
				whenTicking(helper, level, at, task);
			}
		});
	}

	private static void done(GameTestHelper helper, Vec3 at) {
		force(space(helper), at, false);
		helper.succeed();
	}

	private static void force(ServerLevel level, Vec3 at, boolean forced) {
		ChunkPos chunk = new ChunkPos(BlockPos.containing(at));
		level.setChunkForced(chunk.x, chunk.z, forced);
	}

	private static ServerLevel space(GameTestHelper helper) {
		return helper.getLevel().getServer().getLevel(Space.LEVEL);
	}

	private WeightlessnessTests() {
	}
}
