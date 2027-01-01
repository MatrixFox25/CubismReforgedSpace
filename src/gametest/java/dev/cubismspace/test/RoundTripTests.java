package dev.cubismspace.test;

import dev.cubismspace.Space;
import dev.cubismspace.link.CubismLink;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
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

	/** @param side a place on the cube of the portals, with 1 for its half size */
	private static void thereAndBack(GameTestHelper helper, Vec3 side, Vec3 step) {
		ServerLevel home = helper.getLevel().getServer().overworld();
		CubismLink.Planet planet = CubismLink.planet(home);
		MockPlayer mock = MockPlayer.join(home.getServer(), "tripper", 2);
		try {
			ServerPlayer player = mock.player();
			Vec3 start = side.scale(planet.portals().half()).subtract(step.scale(5.5));
			mock.hold(home, planet.stored(start), 2);
			helper.assertValueEqual(player.level().dimension(), Level.OVERWORLD, "the dimension before the portal");
			mock.move(step, 4);
			helper.assertValueEqual(player.level().dimension(), Level.OVERWORLD, "the dimension just before the portal");
			mock.move(step, 2);
			helper.assertValueEqual(player.level().dimension(), Space.LEVEL, "the dimension after the portal");
			near(helper, player.position(), start.add(step.scale(6.0)), "in space");
			keepsSpeed(helper, mock, step);

			// Long enough for the cooldown of a portal to end, so that the way back tests the portal and not the cooldown.
			mock.move(step, 14);
			helper.assertValueEqual(player.level().dimension(), Space.LEVEL, "the dimension 14 ticks later");
			near(helper, player.position(), start.add(step.scale(20.0)), "farther out");

			mock.move(step.scale(-1.0), 14);
			helper.assertValueEqual(player.level().dimension(), Space.LEVEL, "the dimension just before the portal on the way back");
			mock.move(step.scale(-1.0), 1);
			helper.assertValueEqual(player.level().dimension(), Level.OVERWORLD, "the dimension after the portal on the way back");
			near(helper, planet.fromCenter(player.position()), start.add(step.scale(5.0)), "back home");
			keepsSpeed(helper, mock, step.scale(-1.0));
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

	/** The client flies by the last speed that it gets. */
	private static void keepsSpeed(GameTestHelper helper, MockPlayer mock, Vec3 speed) {
		boolean sent = mock.channel().outboundMessages().stream().anyMatch(message -> message instanceof ClientboundSetEntityMotionPacket motion
			&& motion.getId() == mock.player().getId() && new Vec3(motion.getXa(), motion.getYa(), motion.getZa()).distanceTo(speed) < 0.01);
		helper.assertTrue(sent, "the client did not get its speed back");
		mock.channel().outboundMessages().removeIf(ClientboundSetEntityMotionPacket.class::isInstance);
	}

	private RoundTripTests() {
	}
}
