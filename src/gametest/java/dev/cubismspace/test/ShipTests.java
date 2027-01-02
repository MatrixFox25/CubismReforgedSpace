package dev.cubismspace.test;

import dev.cubismspace.Space;
import dev.cubismspace.link.CubismLink;
import dev.ryanhcode.sable.api.SubLevelAssemblyHelper;
import dev.ryanhcode.sable.api.physics.PhysicsPipeline;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.companion.math.BoundingBox3i;
import dev.ryanhcode.sable.physics.config.dimension_physics.DimensionPhysicsData;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.ryanhcode.sable.sublevel.SubLevel;
import dev.ryanhcode.sable.sublevel.storage.SubLevelRemovalReason;
import dev.ryanhcode.sable.sublevel.system.SubLevelPhysicsSystem;
import it.unimi.dsi.fastutil.longs.LongArrayList;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.joml.Quaterniond;
import org.joml.Vector3d;
import org.joml.Vector3dc;

/** Ships of Sable in near space, in space and through the portals. Registered only when Sable is there. */
@PrefixGameTestTemplate(false)
public final class ShipTests {
	private static final String EMPTY = "empty";
	private static final double SPEED = 4.0;

	/** The air gets thin on the way up and never ends, so propellers push in space, with a quarter of their force. */
	@GameTest(templateNamespace = CubismSpaceTest.MOD_ID, template = EMPTY)
	public static void airGetsThin(GameTestHelper helper) {
		ServerLevel home = helper.getLevel().getServer().overworld();
		ServerLevel space = home.getServer().getLevel(Space.LEVEL);
		CubismLink.Planet planet = CubismLink.planet(home);
		double half = planet.portals().half();
		for (Vec3 side : List.of(new Vec3(0.0, 1.0, 0.0), new Vec3(1.0, 0.0, 0.0), new Vec3(0.0, -1.0, 0.0), new Vec3(0.0, 0.0, -1.0))) {
			double last = 1.1;
			for (double out = planet.half(); out < half; out += 16.0) {
				double air = air(home, planet.stored(side.scale(out)));
				helper.assertTrue(air <= last && last - air < 0.15, "over " + side + " at " + out + " the air goes from " + last + " to " + air);
				last = air;
			}
			double behind = air(space, side.scale(half + 1.0));
			helper.assertTrue(Math.abs(last - 0.25) < 0.001 && Math.abs(behind - 0.25) < 0.001, "at the portal over " + side + " the air is " + last + " and " + behind);
			Vector3d pull = DimensionPhysicsData.getGravity(home, vector(planet.stored(side.scale(half - 1.0))));
			helper.assertTrue(pull.length() < 0.02, "at the portal over " + side + " the pull is " + pull);
		}
		helper.assertTrue(DimensionPhysicsData.getGravity(space).length() == 0.0, "there is a pull in space");
		helper.succeed();
	}

	@GameTest(templateNamespace = CubismSpaceTest.MOD_ID, template = EMPTY, timeoutTicks = 1200, batch = "ships_up")
	public static void upAndBack(GameTestHelper helper) {
		crosses(helper, new Vec3(0.02, 1.0, -0.03), new Vec3(0.0, SPEED, 0.0));
	}

	@GameTest(templateNamespace = CubismSpaceTest.MOD_ID, template = EMPTY, timeoutTicks = 1200, batch = "ships_east")
	public static void eastAndBack(GameTestHelper helper) {
		crosses(helper, new Vec3(1.0, 0.05, 0.02), new Vec3(SPEED, 0.0, 0.0));
	}

	@GameTest(templateNamespace = CubismSpaceTest.MOD_ID, template = EMPTY, timeoutTicks = 1200, batch = "ships_down")
	public static void downAndBack(GameTestHelper helper) {
		crosses(helper, new Vec3(-0.03, -1.0, 0.02), new Vec3(0.0, -SPEED, 0.0));
	}

	@GameTest(templateNamespace = CubismSpaceTest.MOD_ID, template = EMPTY, timeoutTicks = 1200, batch = "ships_edge")
	public static void overAnEdgeAndBack(GameTestHelper helper) {
		crosses(helper, new Vec3(1.0, 1.0, 0.02), new Vec3(SPEED, SPEED, 0.0));
	}

	/** Ten minutes of the game at rest: levitite in near space over two faces, where the planet still pulls a bit, and iron in space. */
	@GameTest(templateNamespace = CubismSpaceTest.MOD_ID, template = EMPTY, timeoutTicks = 13000, batch = "ships_float")
	public static void floatsInPlace(GameTestHelper helper) {
		ServerLevel home = helper.getLevel().getServer().overworld();
		ServerLevel space = home.getServer().getLevel(Space.LEVEL);
		CubismLink.Planet planet = CubismLink.planet(home);
		Vec3 near = planet.stored(new Vec3(18.0, planet.portals().half() - 100.0, -27.0));
		Vec3 side = planet.stored(new Vec3(planet.portals().half() - 40.0, 45.0, 18.0));
		Vec3 far = new Vec3(3000.0, 100.0, 0.0);
		CrewTests.clear(home);
		CrewTests.clear(space);
		area(home, near, true);
		area(home, side, true);
		area(space, far, true);
		WeightlessnessTests.whenTicking(helper, home, near, () -> WeightlessnessTests.whenTicking(helper, home, side, () -> WeightlessnessTests.whenTicking(helper, space, far, () -> {
			BlockState floating = CargoTests.block("aeronautics:levitite");
			List<ServerSubLevel> ships = List.of(plate(home, near, 4, floating), plate(home, side, 4, floating), plate(space, far, 4));
			// A ship that is built and moved has fallen for a moment.
			ships.forEach(ship -> push((ServerLevel) ship.getLevel(), ship, Vec3.ZERO));
			helper.runAfterDelay(200, () -> floats(helper, ships, ships.stream().map(ShipTests::at).toList(), List.of(), 12000, () -> {
				ships.forEach(ship -> remove((ServerLevel) ship.getLevel(), ship));
				for (ServerLevel level : List.of(home, space)) {
					new LongArrayList(level.getForcedChunks()).forEach(chunk -> level.setChunkForced(ChunkPos.getX(chunk), ChunkPos.getZ(chunk), false));
				}
				helper.succeed();
			}));
		})));
	}

	/**
	 * Watches that the ships do not shake or turn. In near space they drift by 0.13 blocks in a second toward the top of the level:
	 * the engine pulls down there in small steps, and Cubism takes that back in one. Single steps differ by up to 0.005, as the engine
	 * rounds places this far from the origin.
	 */
	private static void floats(GameTestHelper helper, List<ServerSubLevel> ships, List<Vec3> places, List<Vec3> steps, int ticks, Runnable done) {
		List<Vec3> now = ships.stream().map(ShipTests::at).toList();
		List<Vec3> went = new ArrayList<>();
		for (int i = 0; i < ships.size(); i++) {
			ServerSubLevel ship = ships.get(i);
			helper.assertTrue(!ship.isRemoved(), "ship " + i + " is gone with " + ticks + " ticks to go");
			Vec3 step = now.get(i).subtract(places.get(i));
			went.add(step);
			double turned = ship.logicalPose().orientation().angle();
			helper.assertTrue(step.length() < 0.01 && Math.min(turned, 2.0 * Math.PI - turned) < 0.001 && (steps.isEmpty() || step.distanceTo(steps.get(i)) < 0.005),
				"ship " + i + " went " + step + " and turned " + turned + " with " + ticks + " ticks to go");
			if (ticks % 100 == 0) {
				area((ServerLevel) ship.getLevel(), now.get(i), true);
			}
		}
		if (ticks == 0) {
			done.run();
		} else {
			helper.runAfterDelay(1, () -> floats(helper, ships, now, places.equals(now) ? List.of() : went, ticks - 1, done));
		}
	}

	/** Flies a ship out through a portal and back in, and watches it from the center of the planet. */
	private static void crosses(GameTestHelper helper, Vec3 side, Vec3 velocity) {
		ServerLevel home = helper.getLevel().getServer().overworld();
		ServerLevel space = home.getServer().getLevel(Space.LEVEL);
		CubismLink.Planet planet = CubismLink.planet(home);
		Vec3 portal = side.scale(planet.portals().half());
		Vec3 start = portal.subtract(velocity.scale(2.0));
		CrewTests.clear(home);
		CrewTests.clear(space);
		area(home, planet.stored(portal), true);
		area(space, portal, true);
		WeightlessnessTests.whenTicking(helper, home, planet.stored(portal), () -> WeightlessnessTests.whenTicking(helper, space, portal, () -> {
			ServerSubLevel ship = plate(home, planet.stored(start), 2);
			push(home, ship, velocity);
			new Flight(helper, home, space, planet, portal, start, velocity).tick();
		}));
	}

	private static final class Flight {
		/** The drag of Sable takes this share of the speed in a tick, and a bit more. */
		private static final double DRAG = 0.01;
		private final GameTestHelper helper;
		private final ServerLevel home;
		private final ServerLevel space;
		private final CubismLink.Planet planet;
		private final Vec3 portal;
		private final Vec3 out;
		private Vec3 last;
		private Vec3 velocity;
		private int ticks;
		private boolean back;

		private Flight(GameTestHelper helper, ServerLevel home, ServerLevel space, CubismLink.Planet planet, Vec3 portal, Vec3 start, Vec3 velocity) {
			this.helper = helper;
			this.home = home;
			this.space = space;
			this.planet = planet;
			this.portal = portal;
			this.out = velocity;
			this.last = start;
			this.velocity = velocity;
		}

		private void tick() {
			this.ticks++;
			List<ServerSubLevel> here = ships(this.home);
			List<ServerSubLevel> there = ships(this.space);
			this.helper.assertTrue(here.size() + there.size() == 1, here.size() + " ships at home and " + there.size() + " in space after " + this.ticks + " ticks");
			boolean inSpace = !there.isEmpty();
			ServerLevel level = inSpace ? this.space : this.home;
			ServerSubLevel ship = inSpace ? there.getFirst() : here.getFirst();
			Vec3 at = inSpace ? at(ship) : this.planet.fromCenter(at(ship));
			Vec3 now = speed(level, ship);
			this.helper.assertTrue(now.distanceTo(this.velocity) < DRAG * this.velocity.length() + 0.01, "the speed goes from " + this.velocity + " to " + now + " at " + at);
			double error = at.subtract(this.last).distanceTo(now.scale(0.05));
			this.helper.assertTrue(this.ticks == 1 || error < 0.01, "the ship is " + error + " blocks off its way at " + at);
			this.last = at;
			this.velocity = now;
			boolean behind = at.subtract(this.portal).dot(this.out) > 0.0;
			double far = at.subtract(this.portal).length();
			if (far > 4.0 && this.ticks > 1) {
				this.helper.assertTrue(behind == inSpace, "the ship is " + far + " blocks " + (behind ? "behind" : "before") + " the portal, and " + level.dimension().location());
				if (behind && !this.back) {
					this.back = true;
					this.velocity = this.out.reverse();
					push(level, ship, this.velocity);
				} else if (!behind && this.back) {
					remove(level, ship);
					area(this.home, this.planet.stored(this.portal), false);
					area(this.space, this.portal, false);
					this.helper.succeed();
					return;
				}
			}
			this.helper.runAfterDelay(1, this::tick);
		}
	}

	public static List<ServerSubLevel> ships(ServerLevel level) {
		List<ServerSubLevel> ships = new ArrayList<>();
		for (SubLevel ship : SubLevelContainer.getContainer(level).getAllSubLevels()) {
			if (!ship.isRemoved()) {
				ships.add((ServerSubLevel) ship);
			}
		}
		return ships;
	}

	/** Builds a plate of iron and makes it a ship. Blocks cannot be placed at every height, so it is built at one and moved. */
	public static ServerSubLevel plate(ServerLevel level, Vec3 at, int half) {
		return plate(level, at, half, Blocks.IRON_BLOCK.defaultBlockState());
	}

	private static ServerSubLevel plate(ServerLevel level, Vec3 at, int half, BlockState block) {
		BlockPos center = new BlockPos((int) Math.floor(at.x), 100, (int) Math.floor(at.z));
		List<BlockPos> blocks = new ArrayList<>();
		for (BlockPos pos : BlockPos.betweenClosed(center.offset(-half, 0, -half), center.offset(half, 0, half))) {
			level.setBlock(pos, block, 3);
			blocks.add(pos.immutable());
		}
		ServerSubLevel ship = SubLevelAssemblyHelper.assembleBlocks(level, center, blocks, BoundingBox3i.from(blocks));
		pipeline(level).teleport(ship, vector(at), new Quaterniond());
		return ship;
	}

	public static void push(ServerLevel level, ServerSubLevel ship, Vec3 velocity) {
		pipeline(level).resetVelocity(ship);
		pipeline(level).addLinearAndAngularVelocity(ship, vector(velocity), new Vector3d());
	}

	public static void remove(ServerLevel level, ServerSubLevel ship) {
		SubLevelContainer.getContainer(level).removeSubLevel(ship, SubLevelRemovalReason.REMOVED);
	}

	public static Vec3 at(ServerSubLevel ship) {
		Vector3dc at = ship.logicalPose().position();
		return new Vec3(at.x(), at.y(), at.z());
	}

	static Vec3 speed(ServerLevel level, ServerSubLevel ship) {
		Vector3d speed = pipeline(level).getLinearVelocity(ship, new Vector3d());
		return new Vec3(speed.x, speed.y, speed.z);
	}

	private static double air(ServerLevel level, Vec3 at) {
		return DimensionPhysicsData.getAirPressure(level, vector(at));
	}

	private static PhysicsPipeline pipeline(ServerLevel level) {
		return SubLevelPhysicsSystem.require(level).getPipeline();
	}

	private static Vector3d vector(Vec3 v) {
		return new Vector3d(v.x, v.y, v.z);
	}

	/** Loads the chunks around a place, or lets them go. */
	public static void area(ServerLevel level, Vec3 at, boolean loaded) {
		ChunkPos middle = new ChunkPos(BlockPos.containing(at));
		for (int x = -2; x <= 2; x++) {
			for (int z = -2; z <= 2; z++) {
				level.setChunkForced(middle.x + x, middle.z + z, loaded);
			}
		}
	}

	private ShipTests() {
	}
}
