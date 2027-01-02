package dev.cubismspace.test;

import dev.cubismspace.Space;
import dev.cubismspace.link.CubismLink;
import dev.cubismspace.portal.SpacePortal;
import dev.cubismspace.portal.SpacePortals;
import java.util.List;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import qouteall.imm_ptl.core.portal.Portal;
import qouteall.imm_ptl.core.portal.global_portals.GlobalPortalStorage;

/** The cube of portals: six at home and six in space, closed on every side. */
@GameTestHolder(CubismSpaceTest.MOD_ID)
@PrefixGameTestTemplate(false)
public final class PortalTests {
	private static final String EMPTY = "empty";

	@GameTest(template = EMPTY)
	public static void sixOnEachSideAndNeverTwice(GameTestHelper helper) {
		MinecraftServer server = helper.getLevel().getServer();
		ServerLevel space = server.getLevel(Space.LEVEL);
		for (int again = 0; again < 2; again++) {
			helper.assertValueEqual(ours(server.overworld()).size(), 6, "the portals at home");
			helper.assertValueEqual(ours(space).size(), 6, "the portals in space");
			SpacePortals.place(server, true);
		}
		SpacePortals.place(server, false);
		int left = ours(server.overworld()).size() + ours(space).size();
		SpacePortals.place(server, true);
		helper.assertValueEqual(left, 0, "the portals with travel turned off");
		helper.succeed();
	}

	/** From a place inside the cube to one outside goes through exactly one portal, also over the edges, and back the same. */
	@GameTest(template = EMPTY)
	public static void noGapBetweenTwoPortals(GameTestHelper helper) {
		MinecraftServer server = helper.getLevel().getServer();
		ServerLevel space = server.getLevel(Space.LEVEL);
		CubismLink.Planet planet = CubismLink.planet(server.overworld());
		double half = planet.portals().half();
		RandomSource random = RandomSource.create(5L);
		for (int i = 0; i < 4000; i++) {
			// Every other one goes over an edge or a corner, and every fourth one right through it.
			double[] side = {random.nextDouble() * 2.0 - 1.0, random.nextDouble() * 2.0 - 1.0, random.nextDouble() * 2.0 - 1.0};
			side[i % 3] = random.nextBoolean() ? 1.0 : -1.0;
			if (i % 2 == 0) {
				side[(i + 1) % 3] = (random.nextBoolean() ? 1.0 : -1.0) * (i % 4 == 0 ? 1.0 : 1.0 - random.nextDouble() * 1.0E-4);
			}
			Vec3 at = new Vec3(side[0], side[1], side[2]).scale(half);
			Vec3 step = at.normalize().scale(0.2 + random.nextDouble());
			Vec3 inside = at.subtract(step);
			Vec3 outside = at.add(step);
			helper.assertTrue(through(server.overworld(), planet.stored(inside), planet.stored(outside)), "no portal on the way out at " + at);
			helper.assertTrue(through(space, outside, inside), "no portal on the way in at " + at);
			helper.assertFalse(through(server.overworld(), planet.stored(outside), planet.stored(inside)), "a portal on the way in at home at " + at);
			helper.assertFalse(through(space, inside, outside), "a portal on the way out in space at " + at);
		}
		helper.succeed();
	}

	private static boolean through(ServerLevel level, Vec3 from, Vec3 to) {
		return ours(level).stream().anyMatch(portal -> portal.isMovedThroughPortal(from, to));
	}

	private static List<? extends Portal> ours(ServerLevel level) {
		return GlobalPortalStorage.getGlobalPortals(level).stream().filter(SpacePortal.class::isInstance).toList();
	}

	private PortalTests() {
	}
}
