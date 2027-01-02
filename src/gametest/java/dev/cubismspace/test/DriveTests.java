package dev.cubismspace.test;

import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import com.simibubi.create.foundation.blockEntity.behaviour.scrollValue.ScrollValueBehaviour;
import dev.cubismspace.Space;
import dev.cubismspace.geometry.CubeFace;
import dev.cubismspace.link.CubismLink;
import dev.ryanhcode.sable.api.SubLevelAssemblyHelper;
import dev.ryanhcode.sable.companion.math.BoundingBox3i;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Stream;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.joml.Vector3d;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Ships with a drive of their own fly from the ground to space and back: a balloon with propellers, and levitite with propellers.
 * For a balloon or propellers alone the test only reports how high they get. Registered only with the ship mods.
 */
@PrefixGameTestTemplate(false)
public final class DriveTests {
	private static final Logger LOGGER = LoggerFactory.getLogger("cubismspace-drive");
	private static final String EMPTY = "empty";

	@GameTest(templateNamespace = CubismSpaceTest.MOD_ID, template = EMPTY, timeoutTicks = 12000, batch = "drive_propeller")
	public static void propellers(GameTestHelper helper) {
		Hull hull = new Hull();
		hull.deck(3);
		hull.lift(2, 2, 2);
		fly(helper, "propellers", hull, 256, false);
	}

	@GameTest(templateNamespace = CubismSpaceTest.MOD_ID, template = EMPTY, timeoutTicks = 12000, batch = "drive_airship")
	public static void airship(GameTestHelper helper) {
		Hull hull = new Hull();
		hull.deck(3);
		hull.balloon(4);
		hull.lift(3, 3, 2);
		fly(helper, "airship", hull, 256, true);
	}

	@GameTest(templateNamespace = CubismSpaceTest.MOD_ID, template = EMPTY, timeoutTicks = 12000, batch = "drive_balloon")
	public static void balloon(GameTestHelper helper) {
		Hull hull = new Hull();
		hull.deck(3);
		hull.balloon(4);
		fly(helper, "balloon", hull, 0, false);
	}

	@GameTest(templateNamespace = CubismSpaceTest.MOD_ID, template = EMPTY, timeoutTicks = 12000, batch = "drive_levitite")
	public static void levitite(GameTestHelper helper) {
		Hull hull = new Hull();
		hull.deck(3);
		for (int x = -1; x <= 1; x++) {
			for (int z = -1; z <= 1; z++) {
				hull.put(x, 0, z, CargoTests.block("aeronautics:levitite"));
			}
		}
		hull.lift(2, 2, 2);
		fly(helper, "levitite", hull, 256, true);
	}

	private static final class Hull {
		private final Map<BlockPos, BlockState> blocks = new HashMap<>();
		private final List<BlockPos> motors = new ArrayList<>();

		private void put(int x, int y, int z, BlockState state) {
			this.blocks.put(new BlockPos(x, y, z), state);
		}

		private void deck(int half) {
			for (int x = -half; x <= half; x++) {
				for (int z = -half; z <= half; z++) {
					this.put(x, 0, z, Blocks.OAK_PLANKS.defaultBlockState());
				}
			}
		}

		/** Four propellers, each on a motor. */
		private void lift(int x, int z, int y) {
			for (int sx = -1; sx <= 1; sx += 2) {
				for (int sz = -1; sz <= 1; sz += 2) {
					this.put(sx * x, y - 1, sz * z, CargoTests.block("create:creative_motor").setValue(BlockStateProperties.FACING, Direction.UP));
					this.put(sx * x, y, sz * z, CargoTests.block("aeronautics:andesite_propeller").setValue(BlockStateProperties.FACING, Direction.UP));
					this.motors.add(new BlockPos(sx * x, y - 1, sz * z));
				}
			}
		}

		private void balloon(int half) {
			BlockState cloth = CargoTests.block("aeronautics:white_envelope");
			for (int y = 4; y <= 10; y++) {
				for (int x = -half; x <= half; x++) {
					for (int z = -half; z <= half; z++) {
						if (y == 10 || Math.abs(x) == half || Math.abs(z) == half) {
							this.put(x, y, z, cloth);
						}
					}
				}
			}
			for (int side = -1; side <= 1; side += 2) {
				for (int y = 1; y <= 4; y++) {
					this.put(side * 3, y, 0, Blocks.OAK_PLANKS.defaultBlockState());
				}
			}
			this.put(0, 0, 0, Blocks.REDSTONE_BLOCK.defaultBlockState());
			this.put(0, 1, 0, CargoTests.block("aeronautics:adjustable_burner"));
		}
	}

	/** Turns up the motors on the side that hangs, as the gyro bearing of Aeronautics does. */
	private static void throttle(ServerLevel level, ServerSubLevel ship, Hull hull, int speed, int most, Vector3d sinks) {
		var box = ship.getPlot().getBoundingBox();
		for (BlockPos motor : hull.motors) {
			// The hull is the lowest and widest part.
			BlockPos at = new BlockPos((box.minX() + box.maxX()) / 2 + motor.getX(), box.minY() + motor.getY(), (box.minZ() + box.maxZ()) / 2 + motor.getZ());
			Vector3d side = ship.logicalPose().orientation().transform(new Vector3d(motor.getX(), 0.0, motor.getZ()));
			int own = (int) Math.max(-most, Math.min(most, speed + 64.0 * (sinks.x * side.x + sinks.z * side.z)));
			ScrollValueBehaviour motorSpeed = BlockEntityBehaviour.get(level, at, ScrollValueBehaviour.TYPE);
			if (motorSpeed.getValue() != -own) {
				motorSpeed.setValue(-own);
			}
		}
	}

	/** The ship starts on the ground of the up face. An autopilot holds it at SPEED with its motors, if it has any. */
	private static void fly(GameTestHelper helper, String name, Hull hull, int most, boolean arrives) {
		ServerLevel home = helper.getLevel().getServer().overworld();
		ServerLevel space = home.getServer().getLevel(Space.LEVEL);
		CubismLink.Planet planet = CubismLink.planet(home);
		ChunkPos pad = planet.chunkAt(CubeFace.UP, 0, 0);
		Vec3 near = new Vec3(8.0, planet.half() + 300.0, 8.0);
		Vec3 portal = new Vec3(8.0, planet.portals().half(), 8.0);
		CrewTests.clear(home);
		CrewTests.clear(space);
		ShipTests.area(home, pad.getMiddleBlockPosition(0).getCenter(), true);
		ShipTests.area(home, planet.stored(near), true);
		ShipTests.area(space, portal, true);
		WeightlessnessTests.whenTicking(helper, home, pad.getMiddleBlockPosition(0).getCenter(), () -> WeightlessnessTests.whenTicking(helper, home, planet.stored(near), () -> WeightlessnessTests.whenTicking(helper, space, portal, () -> {
			BlockPos ground = home.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING, pad.getMiddleBlockPosition(0)).above(2);
			for (BlockPos pos : BlockPos.betweenClosed(ground.offset(-6, -2, -6), ground.offset(6, 14, 6))) {
				home.setBlock(pos, (pos.getY() < ground.getY() ? Blocks.STONE : Blocks.AIR).defaultBlockState(), 3);
			}
			List<BlockPos> blocks = new ArrayList<>();
			hull.blocks.forEach((pos, state) -> {
				home.setBlock(ground.offset(pos), state, 3);
				blocks.add(ground.offset(pos));
			});
			ServerSubLevel ship = SubLevelAssemblyHelper.assembleBlocks(home, ground, blocks, BoundingBox3i.from(blocks));
			helper.runAfterDelay(40, () -> new Flight(helper, name, hull, most, home, space, planet, ground.getY(), arrives).tick());
		})));
	}

	private static final class Flight {
		private static final double SPEED = 10.0;
		private final GameTestHelper helper;
		private final String name;
		private final Hull hull;
		private final int most;
		private final ServerLevel home;
		private final ServerLevel space;
		private final CubismLink.Planet planet;
		private final double ground;
		private final boolean arrives;
		private int ticks;
		private int throttle;
		private Vector3d up = new Vector3d(0.0, 1.0, 0.0);
		private boolean back;
		private double highest;
		private int since;

		private Flight(GameTestHelper helper, String name, Hull hull, int most, ServerLevel home, ServerLevel space, CubismLink.Planet planet, double ground, boolean arrives) {
			this.helper = helper;
			this.name = name;
			this.hull = hull;
			this.most = most;
			this.home = home;
			this.space = space;
			this.planet = planet;
			this.ground = ground;
			this.arrives = arrives;
		}

		private void tick() {
			List<ServerSubLevel> ships = Stream.of(this.home, this.space).flatMap(level -> ShipTests.ships(level).stream()).toList();
			this.helper.assertTrue(ships.size() == 1, this.name + ": the ships: " + ships + " after " + this.ticks + " ticks");
			ServerSubLevel ship = ships.getFirst();
			ServerLevel level = (ServerLevel) ship.getLevel();
			Vec3 at = ShipTests.at(ship);
			Vec3 from = level == this.space ? at : this.planet.fromCenter(at);
			Vec3 speed = ShipTests.speed(level, ship);
			double height = from == null ? at.y : from.y;
			if (this.ticks % 100 == 0) {
				LOGGER.info("DRIVE {} {} s {} at {} speed {} throttle {} up {}", this.name, this.ticks / 20, level.dimension().location().getPath(), from == null ? "face " + at : from, speed, this.throttle,
					ship.logicalPose().orientation().transform(new Vector3d(0.0, 1.0, 0.0)));
			}
			if (!this.back && level == this.space && from.y > this.planet.portals().half() + 20.0) {
				LOGGER.info("DRIVE {} is in space after {} s", this.name, this.ticks / 20);
				this.back = true;
				// The fire goes out.
				var box = ship.getPlot().getBoundingBox();
				level.setBlock(new BlockPos((box.minX() + box.maxX()) / 2, box.minY(), (box.minZ() + box.maxZ()) / 2), Blocks.OAK_PLANKS.defaultBlockState(), 3);
			}
			if (this.back && from == null && at.y < this.ground + 12.0) {
				LOGGER.info("DRIVE {} is back on the ground after {} s", this.name, this.ticks / 20);
				this.end(ship);
				return;
			}
			if (height > this.highest + 2.0) {
				this.highest = height;
				this.since = this.ticks;
			}
			if (!this.back && this.ticks - this.since > 400) {
				this.helper.assertTrue(!this.arrives, this.name + " does not get higher than " + this.highest);
				LOGGER.info("DRIVE {} gets no higher than {}", this.name, this.highest);
				this.end(ship);
				return;
			}
			if (!this.hull.motors.isEmpty() && this.ticks % 5 == 0) {
				double wanted = this.back ? -SPEED : SPEED;
				int now = (int) Math.max(-this.most, Math.min(this.most, Math.round((wanted - speed.y) * this.most / 4.0)));
				Vector3d up = ship.logicalPose().orientation().transform(new Vector3d(0.0, 1.0, 0.0));
				throttle(level, ship, this.hull, now, this.most, new Vector3d(up).sub(this.up).mul(3.0).add(up));
				this.up = up;
				this.throttle = now;
			}
			this.ticks++;
			this.helper.runAfterDelay(1, this::tick);
		}

		private void end(ServerSubLevel ship) {
			ShipTests.remove((ServerLevel) ship.getLevel(), ship);
			this.helper.succeed();
		}
	}

	private DriveTests() {
	}
}
