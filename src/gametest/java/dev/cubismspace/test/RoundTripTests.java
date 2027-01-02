package dev.cubismspace.test;

import dev.cubismspace.Space;
import dev.cubismspace.link.CubismLink;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.protocol.game.ClientboundRespawnPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.Pig;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Out of the near space of the planet and back, over each side. */
@GameTestHolder(CubismSpaceTest.MOD_ID)
@PrefixGameTestTemplate(false)
public final class RoundTripTests {
	private static final String EMPTY = "empty";
	private static final double SPEED = 1.5;

	@GameTest(template = EMPTY)
	public static void up(GameTestHelper helper) {
		thereAndBack(helper, new Vec3(0.1, 1.0, -0.2), new Vec3(0.0, SPEED, 0.0));
	}

	@GameTest(template = EMPTY)
	public static void down(GameTestHelper helper) {
		thereAndBack(helper, new Vec3(-0.3, -1.0, 0.2), new Vec3(0.0, -SPEED, 0.0));
	}

	@GameTest(template = EMPTY)
	public static void east(GameTestHelper helper) {
		thereAndBack(helper, new Vec3(1.0, 0.4, 0.1), new Vec3(SPEED, 0.0, 0.0));
	}

	@GameTest(template = EMPTY)
	public static void west(GameTestHelper helper) {
		thereAndBack(helper, new Vec3(-1.0, 0.0, 0.7), new Vec3(-SPEED, 0.0, 0.0));
	}

	@GameTest(template = EMPTY)
	public static void south(GameTestHelper helper) {
		thereAndBack(helper, new Vec3(0.2, -0.1, 1.0), new Vec3(0.0, 0.0, SPEED));
	}

	@GameTest(template = EMPTY)
	public static void north(GameTestHelper helper) {
		thereAndBack(helper, new Vec3(-0.5, 0.5, -1.0), new Vec3(0.0, 0.0, -SPEED));
	}

	@GameTest(template = EMPTY)
	public static void overAnEdge(GameTestHelper helper) {
		thereAndBack(helper, new Vec3(1.0, 1.0, 0.1), new Vec3(1.0, 1.0, 0.0));
	}

	@GameTest(template = EMPTY)
	public static void overACorner(GameTestHelper helper) {
		thereAndBack(helper, new Vec3(-1.0, -1.0, 1.0), new Vec3(-1.0, -1.0, 1.0));
	}

	/** A mob goes through by itself, at its own speed, and the server does that alone. */
	@GameTest(template = EMPTY, timeoutTicks = 400)
	public static void aPigFliesOut(GameTestHelper helper) {
		ServerLevel home = helper.getLevel().getServer().overworld();
		ServerLevel space = home.getServer().getLevel(Space.LEVEL);
		CubismLink.Planet planet = CubismLink.planet(home);
		double half = planet.portals().half();
		Vec3 portal = new Vec3(half, 300.0, 300.0);
		Vec3 stored = planet.stored(portal);
		WeightlessnessTests.whenTicking(helper, home, stored, () -> WeightlessnessTests.whenTicking(helper, space, portal, () -> {
			Pig pig = new Pig(EntityType.PIG, home);
			pig.setPos(stored.subtract(2.0, 0.0, 0.0));
			pig.setDeltaMovement(0.5, 0.0, 0.0);
			home.addFreshEntity(pig);
			helper.succeedWhen(() -> {
				Entity there = space.getEntity(pig.getUUID());
				helper.assertTrue(there != null, "the pig is not in space, but at " + planet.fromCenter(pig.position()));
				helper.assertTrue(home.getEntity(pig.getUUID()) == null, "the pig is at home too");
				helper.assertTrue(there.position().distanceTo(portal) < 3.0, "the pig is at " + there.position());
				helper.assertTrue(there.getDeltaMovement().x > 0.2, "the pig has the speed " + there.getDeltaMovement());
				there.discard();
				WeightlessnessTests.force(home, stored, false);
				WeightlessnessTests.force(space, portal, false);
			});
		}));
	}

	/** @param side a place on the cube of the portals, with 1 for its half size */
	private static void thereAndBack(GameTestHelper helper, Vec3 side, Vec3 step) {
		ServerLevel home = helper.getLevel().getServer().overworld();
		CubismLink.Planet planet = CubismLink.planet(home);
		MockPlayer mock = MockPlayer.join(home.getServer(), "tripper", 2);
		try {
			ServerPlayer player = mock.player();
			// The eye is what goes through a portal.
			Vec3 start = side.scale(planet.portals().half()).subtract(step.scale(5.5)).subtract(0.0, player.getEyeHeight(), 0.0);
			mock.hold(home, planet.stored(start), 2);
			mock.channel().outboundMessages().clear();
			helper.assertValueEqual(player.level().dimension(), Level.OVERWORLD, "the dimension before the portal");
			mock.move(step, 5);
			helper.assertValueEqual(player.level().dimension(), Level.OVERWORLD, "the dimension just before the portal");
			mock.move(step, 1);
			helper.assertValueEqual(player.level().dimension(), Space.LEVEL, "the dimension after the portal");
			near(helper, player.position(), start.add(step.scale(6.0)), "in space");
			noLoadingScreen(helper, mock);

			mock.move(step, 14);
			helper.assertValueEqual(player.level().dimension(), Space.LEVEL, "the dimension 14 ticks later");
			near(helper, player.position(), start.add(step.scale(20.0)), "farther out");

			mock.move(step.scale(-1.0), 14);
			helper.assertValueEqual(player.level().dimension(), Space.LEVEL, "the dimension just before the portal on the way back");
			mock.move(step.scale(-1.0), 1);
			helper.assertValueEqual(player.level().dimension(), Level.OVERWORLD, "the dimension after the portal on the way back");
			near(helper, planet.fromCenter(player.position()), start.add(step.scale(5.0)), "back home");
			noLoadingScreen(helper, mock);
			mock.move(step.scale(-1.0), 14);
			helper.assertValueEqual(player.level().dimension(), Level.OVERWORLD, "the dimension on the way down");
		} finally {
			mock.leave();
		}
		helper.succeed();
	}

	private static void near(GameTestHelper helper, Vec3 is, Vec3 expected, String where) {
		helper.assertTrue(is != null && is.distanceTo(expected) < 0.01, where + " at " + is + " from the center, not " + expected);
	}

	/** The client shows the loading screen when the server tells it to begin in another dimension. */
	private static void noLoadingScreen(GameTestHelper helper, MockPlayer mock) {
		helper.assertTrue(mock.channel().outboundMessages().stream().noneMatch(ClientboundRespawnPacket.class::isInstance), "the client has to load the other dimension");
	}

	private RoundTripTests() {
	}
}
