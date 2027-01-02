package dev.cubismspace.test;

import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import dev.cubismspace.Space;
import dev.cubismspace.link.CubismLink;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.simulated_team.simulated.content.blocks.rope.RopeStrandHolderBehavior;
import dev.simulated_team.simulated.content.blocks.rope.strand.server.ServerLevelRopeManager;
import java.util.List;
import java.util.UUID;
import java.util.stream.Stream;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Two ships that are tied by a rope go out through a portal and back in, one behind the other. Registered only with the ship mods. */
@PrefixGameTestTemplate(false)
public final class RopeTests {
	private static final String EMPTY = "empty";
	private static final double APART = 12.0;
	private static final double PAST = 6.0;

	@GameTest(templateNamespace = CubismSpaceTest.MOD_ID, template = EMPTY, timeoutTicks = 1200, batch = "rope_up")
	public static void upAndBack(GameTestHelper helper) {
		crosses(helper, new Vec3(0.02, 1.0, -0.03), new Vec3(0.0, 4.0, 0.0));
	}

	@GameTest(templateNamespace = CubismSpaceTest.MOD_ID, template = EMPTY, timeoutTicks = 1200, batch = "rope_east")
	public static void eastAndBack(GameTestHelper helper) {
		crosses(helper, new Vec3(1.0, 0.05, 0.02), new Vec3(4.0, 0.0, 0.0));
	}

	@GameTest(templateNamespace = CubismSpaceTest.MOD_ID, template = EMPTY, timeoutTicks = 1200, batch = "rope_down")
	public static void downAndBack(GameTestHelper helper) {
		crosses(helper, new Vec3(-0.03, -1.0, 0.02), new Vec3(0.0, -4.0, 0.0));
	}

	private static BlockPos holder(ServerSubLevel ship) {
		var box = ship.getPlot().getBoundingBox();
		return new BlockPos(box.minX() + 2, box.minY() + 1, box.minZ() + 2);
	}

	private static RopeStrandHolderBehavior rope(ServerLevel level, ServerSubLevel ship) {
		return BlockEntityBehaviour.get(level, holder(ship), RopeStrandHolderBehavior.TYPE);
	}

	private static void crosses(GameTestHelper helper, Vec3 side, Vec3 velocity) {
		ServerLevel home = helper.getLevel().getServer().overworld();
		ServerLevel space = home.getServer().getLevel(Space.LEVEL);
		CubismLink.Planet planet = CubismLink.planet(home);
		Vec3 portal = side.scale(planet.portals().half());
		Vec3 start = portal.subtract(velocity.scale(2.0));
		CrewTests.clear(home);
		CrewTests.clear(space);
		ShipTests.area(home, planet.stored(portal), true);
		ShipTests.area(space, portal, true);
		WeightlessnessTests.whenTicking(helper, home, planet.stored(portal), () -> WeightlessnessTests.whenTicking(helper, space, portal, () -> {
			ServerSubLevel first = ShipTests.plate(home, planet.stored(start), 2);
			ServerSubLevel second = ShipTests.plate(home, planet.stored(start.subtract(velocity.normalize().scale(APART))), 2);
			List<UUID> ids = List.of(first.getUniqueId(), second.getUniqueId());
			for (ServerSubLevel ship : List.of(first, second)) {
				home.setBlock(holder(ship), CargoTests.block("simulated:rope_connector"), 3);
			}
			helper.runAfterDelay(2, () -> {
				helper.assertTrue(rope(home, first).createRope(rope(home, second), true), "no rope between the ships");
				helper.runAfterDelay(5, () -> {
					ShipTests.push(home, first, velocity);
					ShipTests.push(home, second, velocity);
					watch(helper, home, space, planet, portal, velocity, ids, APART, 0, false);
				});
			});
		}));
	}

	private static void watch(GameTestHelper helper, ServerLevel home, ServerLevel space, CubismLink.Planet planet, Vec3 portal, Vec3 out, List<UUID> ids, double apart, int untied, boolean back) {
		List<ServerSubLevel> ships = Stream.of(home, space).flatMap(level -> ShipTests.ships(level).stream()).toList();
		helper.assertTrue(ships.size() == 2, "the ships: " + ships);
		ServerSubLevel first = ships.stream().filter(ship -> ship.getUniqueId().equals(ids.get(0))).findFirst().orElseThrow();
		ServerSubLevel second = ships.stream().filter(ship -> ship.getUniqueId().equals(ids.get(1))).findFirst().orElseThrow();
		helper.assertTrue(first.getLevel() == second.getLevel(), "one ship went through without the other");
		ServerLevel level = (ServerLevel) first.getLevel();
		boolean inSpace = level == space;
		Vec3 one = inSpace ? ShipTests.at(first) : planet.fromCenter(ShipTests.at(first));
		Vec3 two = inSpace ? ShipTests.at(second) : planet.fromCenter(ShipTests.at(second));
		// The rope itself draws them together a little.
		double now = one.distanceTo(two);
		helper.assertTrue(Math.abs(now - apart) < 0.1, "the ships are " + now + " blocks apart and were " + apart + ", at " + one + " and " + two);
		int ropes = ServerLevelRopeManager.getOrCreate(home).getAllStrands().size() + ServerLevelRopeManager.getOrCreate(space).getAllStrands().size();
		helper.assertTrue(ropes < 2, ropes + " ropes");
		boolean tied = ropes == 1 && rope(level, first).getAttachedStrand() != null && rope(level, first).getAttachedStrand() == rope(level, second).getAttachedStrand();
		// Behind a portal, Simulated makes the rope again when its ends are there.
		int loose = tied ? 0 : untied + 1;
		helper.assertTrue(loose < 10, "the rope holds no more, and there are " + ropes);
		double near = Math.min(one.subtract(portal).dot(out.normalize()), two.subtract(portal).dot(out.normalize()));
		double far = Math.max(one.subtract(portal).dot(out.normalize()), two.subtract(portal).dot(out.normalize()));
		if (!back && near > PAST) {
			helper.assertTrue(inSpace, "the ships are not in space");
		} else if (back && far < -PAST) {
			helper.assertTrue(!inSpace, "the ships are not at home");
			ShipTests.remove(level, first);
			ShipTests.remove(level, second);
			ShipTests.area(home, planet.stored(portal), false);
			ShipTests.area(space, portal, false);
			helper.succeed();
			return;
		}
		boolean turned = back || near > PAST;
		// The ships keep their speed as with an engine: in near space the rope still has the weight that Sable gives every rope, toward
		// the down of the level.
		ShipTests.push(level, first, turned ? out.reverse() : out);
		ShipTests.push(level, second, turned ? out.reverse() : out);
		helper.runAfterDelay(1, () -> watch(helper, home, space, planet, portal, out, ids, now, loose, turned));
	}

	private RopeTests() {
	}
}
