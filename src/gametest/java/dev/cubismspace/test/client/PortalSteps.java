package dev.cubismspace.test.client;

import static dev.cubismspace.test.client.SpaceVisit.LOGGER;
import static dev.cubismspace.test.client.SpaceVisit.check;
import static dev.cubismspace.test.client.SpaceVisit.command;
import static dev.cubismspace.test.client.SpaceVisit.shot;

import dev.cubismspace.Space;
import dev.cubismspace.link.CubismLink;
import dev.cubismspace.test.CubismSpaceTest;
import dev.cubismspace.test.client.SpaceVisit.Step;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import org.joml.Quaternionf;

/**
 * Flies to and fro through a portal, over each side in turn, and measures every frame: where the camera is, from the center of
 * the planet, and how it is turned. For a cube of 24 chunks.
 */
@EventBusSubscriber(modid = CubismSpaceTest.MOD_ID, value = Dist.CLIENT)
final class PortalSteps {
	private static final double PORTAL = 915.0;
	/** A place inside the pull of the planet, which ends at 795. */
	private static final double PULLED = 760.0;
	private static double speed = 0.35;
	/** While this is set, the visit does not make the player fly. */
	static boolean falls;

	/** Where to cross, as a place on the cube of the portals, and how the player looks there. */
	private record Place(String name, Vec3 way, Vec3 aside, float yaw, float pitch) {
	}

	private static final List<Place> PLACES = List.of(
		// The looks are in the axes of the up face. The first ones see the planet, the last ones what stands on both sides.
		new Place("up", new Vec3(0, 1, 0), new Vec3(11, 0, 23), 30.0F, 65.0F),
		new Place("east", new Vec3(1, 0, 0), new Vec3(0, 17, 23), 80.0F, 10.0F),
		new Place("down", new Vec3(0, -1, 0), new Vec3(11, 0, 23), -60.0F, -65.0F),
		new Place("edge", new Vec3(1, 1, 0), new Vec3(0, 0, 23), 70.0F, 35.0F),
		new Place("ahead", new Vec3(1, 0, 0), new Vec3(0, 17, 23), -60.0F, 25.0F),
		new Place("below", new Vec3(1, 0, 0), new Vec3(0, 17, 33), -90.0F, 85.0F)
	);

	private static boolean measuring;
	private static Vec3 last;
	private static final Quaternionf LAST_TURN = new Quaternionf();
	private static Level lastLevel;
	private static double lastTime;
	private static double lastSpeed;
	private static int crossings;
	private static int frames;
	private static double mostStep;
	private static double mostTurn;
	private static int shots;
	private static String place = "";

	static List<Step> steps(int times) {
		List<Step> steps = new ArrayList<>();
		steps.add(new Step(100, "ready", mc -> {
			mc.options.hideGui = true;
			command(mc, "gamemode creative");
			command(mc, "weather clear");
			command(mc, "time set 6000");
		}));
		String only = System.getProperty("cubismspace.visit.face");
		for (Place at : PLACES) {
			if (only != null && !only.equals(at.name)) {
				continue;
			}
			// Inside the pull of the planet, where "up" turns away from it, as for everyone who comes from the ground.
			Vec3 from = at.way.scale(PULLED / at.way.length()).add(at.aside);
			steps.add(new Step(5, "to the portal " + at.name, mc -> {
				command(mc, String.format(Locale.ROOT, "execute in minecraft:overworld run tp @s %.1f %.1f %.1f", from.x, from.y, from.z));
			}));
			// Flight keeps the frame of the view from before the teleport. A fall turns it to the planet, as on a real way up.
			steps.add(new Step(40, "fall over " + at.name, mc -> {
				falls = true;
				mc.player.getAbilities().flying = false;
			}));
			steps.add(new Step(20, "fly to the portal " + at.name, mc -> {
				falls = false;
				speed = 1.5;
				go(mc, at.way);
			}));
			steps.add(new Step(400, mc -> out(mc, at.way) > PORTAL - 8.0, "look", mc -> {
				speed = 0.35;
				go(mc, Vec3.ZERO);
				mc.player.setDeltaMovement(Vec3.ZERO);
				mc.player.setYRot(at.yaw);
				mc.player.setXRot(at.pitch);
			}));
			steps.add(new Step(20, "build", mc -> {
				if (at.way.x > 0.0) {
					// A platform that goes through the portal, and a pig behind it. The player has to be near, or nothing is loaded.
					command(mc, "fill 905 10 30 914 10 36 minecraft:iron_block");
					command(mc, "execute in cubismspace:space run fill 915 10 30 925 10 36 minecraft:gold_block");
					command(mc, "execute in cubismspace:space run kill @e[type=minecraft:pig]");
					command(mc, "execute in cubismspace:space run summon minecraft:pig 920.5 11 33.5 {NoAI:1b}");
				}
			}));
			steps.add(new Step(40, "measure", mc -> {
				place = at.name;
				last = null;
				crossings = 0;
				frames = 0;
				mostStep = 0.0;
				mostTurn = 0.0;
				shots = 0;
				measuring = true;
			}));
			for (int i = 0; i < times; i++) {
				steps.add(new Step(5, "out", mc -> go(mc, at.way)));
				steps.add(new Step(200, mc -> out(mc, at.way) > PORTAL + 6.0, "outside", mc -> {
					check(mc.level.dimension() == Space.LEVEL, "in space at " + mc.player.position());
					go(mc, at.way.scale(-1.0));
				}));
				steps.add(new Step(200, mc -> out(mc, at.way) < PORTAL - 6.0, "inside", mc ->
					check(mc.level.dimension() == Level.OVERWORLD, "at home at " + mc.player.position())));
			}
			steps.add(new Step(1, "result", mc -> {
				measuring = false;
				way = Vec3.ZERO;
				LOGGER.info("VISIT RESULT {}: {} crossings in {} frames, largest jump {} blocks, largest turn {} degrees", at.name, crossings, frames, mostStep, mostTurn);
				// The eye stands along the "up" of the view, around the middle of the body.
				Vec3 up = mc.gameRenderer.getMainCamera().getPosition().subtract(mc.player.getBoundingBox().getCenter()).normalize();
				check(up.dot(at.way.normalize()) > 0.9, "up is away from the planet: " + up);
				check(crossings == 2 * times && mostStep < 0.3 && mostTurn < 0.5, "seamless over " + at.name);
			}));
		}
		steps.add(new Step(20, "end", Minecraft::stop));
		return steps;
	}

	private static Vec3 way = Vec3.ZERO;

	private static void go(Minecraft mc, Vec3 to) {
		way = to;
	}

	/** Keeps the speed by hand: the keys go by the "up" of the view, which is what this is to check. */
	static void tick(Minecraft mc) {
		if (way != Vec3.ZERO) {
			mc.player.setDeltaMovement(way.normalize().scale(speed));
		}
	}

	private static Vec3 fromCenter(Minecraft mc, Vec3 at) {
		if (mc.level.dimension() == Space.LEVEL) {
			return at;
		}
		CubismLink.Planet planet = CubismLink.planet(mc.level);
		if (planet == null) {
			return null;
		}
		Vec3 near = planet.fromCenter(at);
		if (near != null) {
			return near;
		}
		// The camera is up to two blocks from the eye that the portal goes by. When only the camera is past the portal, Immersive
		// Portals already draws from the other side, and space counts from the center of the planet.
		double far = Math.max(Math.max(Math.abs(at.x), Math.abs(at.y)), Math.abs(at.z));
		return Math.abs(far - PORTAL) < 2.0 ? at : null;
	}

	private static double out(Minecraft mc, Vec3 way) {
		Vec3 at = fromCenter(mc, mc.player.position());
		return at == null ? 0.0 : at.dot(way) / way.dot(way);
	}

	@SubscribeEvent
	static void onFrame(RenderFrameEvent.Post event) {
		Minecraft mc = Minecraft.getInstance();
		if (!measuring || mc.level == null || mc.player == null) {
			return;
		}
		Camera camera = mc.gameRenderer.getMainCamera();
		Vec3 at = fromCenter(mc, camera.getPosition());
		if (at == null) {
			check(false, "the camera is nowhere, at " + camera.getPosition());
			return;
		}
		double time = mc.player.tickCount + event.getPartialTick().getGameTimeDeltaPartialTick(true);
		Quaternionf turn = new Quaternionf(camera.rotation());
		frames++;
		if (mc.screen != null) {
			check(false, "a screen " + mc.screen);
		}
		if (last != null) {
			boolean crossed = lastLevel != mc.level;
			// How far the camera is from where it should be by its last speed.
			double speed = at.distanceTo(last) / Math.max(time - lastTime, 0.05);
			double jump = crossed ? Math.abs(at.distanceTo(last) - lastSpeed * (time - lastTime)) : 0.0;
			double angle = Math.toDegrees(2.0 * Math.acos(Math.min(1.0, Math.abs(new Quaternionf(turn).mul(new Quaternionf(LAST_TURN).conjugate()).w))));
			mostTurn = Math.max(mostTurn, angle);
			mostStep = Math.max(mostStep, jump);
			if (crossed) {
				crossings++;
				shots = 4;
				LOGGER.info("VISIT crossed {} to {} at {}: moved {} in {} ticks, speed before {}, turned {} degrees", place, mc.level.dimension().location(), at,
					at.distanceTo(last), time - lastTime, lastSpeed, angle);
			} else {
				lastSpeed = speed;
			}
		}
		double near = Math.abs(Math.max(Math.abs(at.x), Math.max(Math.abs(at.y), Math.abs(at.z))) - PORTAL);
		if (near < 1.2 || shots-- > 0) {
			shot(mc, String.format(Locale.ROOT, "x_%s_%04d_%s", place, frames, mc.level.dimension() == Space.LEVEL ? "space" : "home"));
		}
		last = at;
		LAST_TURN.set(turn);
		lastTime = time;
		lastLevel = mc.level;
	}

	private PortalSteps() {
	}
}
