package dev.cubismspace.test.client;

import static dev.cubismspace.test.client.SpaceVisit.check;
import static dev.cubismspace.test.client.SpaceVisit.command;
import static dev.cubismspace.test.client.SpaceVisit.shot;

import dev.cubismspace.Space;
import dev.cubismspace.link.CubismLink;
import dev.cubismspace.test.client.SpaceVisit.Step;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Options;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.projectile.FireworkRocketEntity;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** Trips from the ground to space and back, by the keys that a player presses. For a cube of 24 chunks. */
final class TripSteps {
	/** Over the trees and hills of a cube of this size, from its center. */
	private static final int START = 192 + 70;
	/** The distance of the portals from the center. */
	private static final double PORTAL = 915.0;
	/** Six times the normal one, as a trip is 700 blocks each way. */
	private static final float FLYING_SPEED = 0.3F;

	/** All faces, or the one of {@code -Pface=<name>}. */
	private static final Direction[] FACES = System.getProperty("cubismspace.visit.face") == null ? Direction.values()
		: new Direction[] {Direction.byName(System.getProperty("cubismspace.visit.face"))};

	private static Vec3 start;
	private static int rockets;

	static List<Step> faces() {
		List<Step> steps = new ArrayList<>();
		steps.add(new Step(100, "ready", mc -> {
			mc.options.hideGui = true;
			command(mc, "gamemode creative");
			command(mc, "weather clear");
			command(mc, "time set 6000");
		}));
		for (Direction face : FACES) {
			face(steps, face);
		}
		steps.add(new Step(20, "end", Minecraft::stop));
		return steps;
	}

	private static void face(List<Step> steps, Direction face) {
		Vec3 up = Vec3.atLowerCornerOf(face.getNormal());
		// A bit off the middle, to see a place that is mirrored or turned.
		Vec3 aside = new Vec3(face.getStepX() == 0 ? 11.0 : 0.0, face.getStepY() == 0 ? 17.0 : 0.0, face.getStepZ() == 0 ? 23.0 : 0.0);
		Vec3 from = up.scale(START).add(aside);
		String tp = String.format(java.util.Locale.ROOT, "execute in minecraft:overworld run tp @s %.1f %.1f %.1f", from.x, from.y, from.z);
		steps.add(new Step(20, "to the " + face + " face", mc -> command(mc, tp)));
		steps.add(new Step(100, "stop", mc -> mc.player.setDeltaMovement(Vec3.ZERO)));
		steps.add(new Step(60, "fly up from the " + face + " face", mc -> {
			start = mc.player.position();
			mc.player.getAbilities().flying = true;
			mc.player.getAbilities().setFlyingSpeed(FLYING_SPEED);
			mc.player.setDeltaMovement(Vec3.ZERO);
			mc.options.keyJump.setDown(true);
		}));
		steps.add(new Step(900, mc -> isIn(mc, Space.LEVEL), "arrived in space over the " + face + " face", mc -> {
			Vec3 at = mc.player.position();
			mc.options.keyJump.setDown(false);
			check(at.dot(up) >= PORTAL - 1.0 && at.dot(up) < PORTAL + 60.0 && at.subtract(up.scale(at.dot(up))).distanceTo(aside) < 30.0, "over " + face + " at " + at);
			// It slows down while the loading screen shows.
			check(mc.player.getDeltaMovement().dot(up) > 0.05, "still on the way out by " + mc.player.getDeltaMovement());
		}));
		steps.add(new Step(40, "turn around", mc -> {
			check(mc.level.dimension() == Space.LEVEL, "still in space");
			mc.player.getAbilities().setFlyingSpeed(FLYING_SPEED);
			mc.player.getAbilities().flying = true;
			// In the space dimension up is always Y for now, so over a side the way home is forward.
			mc.player.setXRot(0.0F);
			if (face.getAxis().isHorizontal()) {
				mc.player.setYRot(face.getOpposite().toYRot());
			}
			inward(mc.options, face).setDown(true);
		}));
		steps.add(new Step(900, mc -> isIn(mc, Level.OVERWORLD), "back in near space", mc -> {
			mc.player.getAbilities().setFlyingSpeed(FLYING_SPEED);
			mc.player.getAbilities().flying = true;
			inward(mc.options, face).setDown(true);
		}));
		steps.add(new Step(20, "look at the planet", mc -> shot(mc, "t_" + face + "_near_space")));
		// Flight in near space keeps its own up, so the same key goes on toward the planet. Over a face, down is down.
		steps.add(new Step(900, mc -> CubismLink.planet(mc.level).fromCenter(mc.player.position()) == null, "over the " + face + " face again", mc -> {
			inward(mc.options, face).setDown(false);
			mc.options.keyShift.setDown(true);
			mc.player.setXRot(40.0F);
		}));
		steps.add(new Step(1200, mc -> mc.player.onGround() || mc.player.position().distanceTo(start) < 30.0, "down at the " + face + " face", mc -> {
			mc.options.keyShift.setDown(false);
			Vec3 at = mc.player.position();
			check(new Vec3(at.x - start.x, 0.0, at.z - start.z).length() < 40.0, "left from " + start + " and came back to " + at);
			shot(mc, "t_" + face + "_ground");
			mc.player.setDeltaMovement(Vec3.ZERO);
		}));
	}

	/** When the loading screen is gone too. It releases all keys, and a script has to press them again. */
	private static boolean isIn(Minecraft mc, ResourceKey<Level> level) {
		return mc.level.dimension() == level && mc.screen == null;
	}

	private static KeyMapping inward(Options options, Direction face) {
		return switch (face) {
			case UP -> options.keyShift;
			case DOWN -> options.keyJump;
			default -> options.keyUp;
		};
	}

	static List<Step> elytra() {
		List<Step> steps = new ArrayList<>();
		steps.add(new Step(100, "ready", mc -> {
			mc.options.hideGui = true;
			command(mc, "gamerule doImmediateRespawn true");
			command(mc, "weather clear");
			command(mc, "time set 6000");
		}));
		for (int flight = 1; flight <= 3; flight++) {
			elytra(steps, flight);
		}
		steps.add(new Step(40, "end", Minecraft::stop));
		return steps;
	}

	private static void elytra(List<Step> steps, int flight) {
		String rocket = "minecraft:firework_rocket[minecraft:fireworks={flight_duration:" + flight + "}] 64";
		steps.add(new Step(20, "rockets of duration " + flight, mc -> {
			command(mc, "gamemode creative");
			command(mc, "clear @s");
			command(mc, "item replace entity @s armor.chest with minecraft:elytra");
			command(mc, "item replace entity @s weapon.mainhand with " + rocket);
			command(mc, "execute in minecraft:overworld run tp @s 11 " + START + " 23");
		}));
		steps.add(new Step(20, "drop", mc -> mc.player.getAbilities().flying = false));
		steps.add(new Step(400, mc -> mc.player.onGround(), "on the ground", mc -> command(mc, "gamemode survival")));
		steps.add(new Step(20, "jump", mc -> {
			start = mc.player.position();
			mc.options.keyJump.setDown(true);
		}));
		steps.add(new Step(3, "let go", mc -> mc.options.keyJump.setDown(false)));
		steps.add(new Step(40, mc -> mc.player.getDeltaMovement().y < 0.0, "glide", mc -> {
			mc.options.keyJump.setDown(true);
			mc.player.setXRot(-88.0F);
		}));
		steps.add(new Step(2, "gliding", mc -> {
			mc.options.keyJump.setDown(false);
			check(mc.player.isFallFlying(), "gliding");
			mc.gameMode.useItem(mc.player, InteractionHand.MAIN_HAND);
		}));
		steps.add(new Step(2400, TripSteps::fliesToSpace, "in space by rockets of duration " + flight, mc -> {
			rockets = 64 - mc.player.getInventory().countItem(Items.FIREWORK_ROCKET);
			check(mc.level.dimension() == Space.LEVEL, rockets + " rockets of duration " + flight + " from Y " + start.y + " to " + mc.player.position());
		}));
		steps.add(new Step(60, "turn around", mc -> {
			check(mc.level.dimension() == Space.LEVEL && !mc.player.isFallFlying(), "no gliding in space, at " + mc.player.position());
			mc.options.keyShift.setDown(true);
		}));
		// The loading screen released the key. The pull is too weak to start a fall in the first blocks: a player who lost the
		// speed there, by a correction of a server that lags, floats until the key is down.
		steps.add(new Step(900, mc -> isIn(mc, Level.OVERWORLD), "back in near space", mc -> mc.options.keyShift.setDown(true)));
		steps.add(new Step(400, mc -> CubismLink.planet(mc.level).fromCenter(mc.player.position()) instanceof Vec3 at && at.y < PORTAL - 30.0,
			"let go and fall", mc -> mc.options.keyShift.setDown(false)));
		// The fall ends in death, and the player is at the spawn again.
		steps.add(new Step(1200, mc -> mc.player.onGround(), "fell home", mc -> check(mc.player.level().dimension() == Level.OVERWORLD && mc.player.onGround(), "on the ground at " + mc.player.position())));
	}

	/** Lights the next rocket when the last one is burnt out. */
	private static boolean fliesToSpace(Minecraft mc) {
		if (mc.level.dimension() == Space.LEVEL) {
			return true;
		}
		boolean burns = false;
		for (var entity : mc.level.entitiesForRendering()) {
			burns |= entity instanceof FireworkRocketEntity;
		}
		if (!burns && mc.player.tickCount % 5 == 0) {
			mc.gameMode.useItem(mc.player, InteractionHand.MAIN_HAND);
		}
		return false;
	}

	private TripSteps() {
	}
}
