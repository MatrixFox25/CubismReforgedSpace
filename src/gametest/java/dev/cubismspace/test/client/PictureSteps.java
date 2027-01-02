package dev.cubismspace.test.client;

import static dev.cubismspace.test.client.SpaceVisit.command;
import static dev.cubismspace.test.client.SpaceVisit.in;
import static dev.cubismspace.test.client.SpaceVisit.shot;

import dev.cubismspace.Space;
import dev.cubismspace.client.PlanetPicture;
import dev.cubismspace.link.CubismLink;
import dev.cubismspace.test.client.SpaceVisit.Step;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/** Pictures of the planet from space: from four distances, over three faces, and at four times of the day. For a cube of 24 chunks. */
final class PictureSteps {
	private static final int HALF = 192;
	private static final double PORTAL = 915.0;
	private static final Vec3 CORNER = new Vec3(0.55, 0.6, 0.58).normalize();

	static List<Step> steps() {
		List<Step> steps = new ArrayList<>();
		start(steps);
		for (int distance : new int[] {730, 1200, 5000, 50000}) {
			look(steps, "p_" + distance, CORNER.scale(HALF + distance), Vec3.ZERO);
		}
		look(steps, "p_up", new Vec3(20.0, HALF + 760.0, 40.0), Vec3.ZERO);
		look(steps, "p_east", new Vec3(HALF + 760.0, 20.0, 40.0), Vec3.ZERO);
		look(steps, "p_down", new Vec3(20.0, -HALF - 760.0, 40.0), Vec3.ZERO);
		for (int time : new int[] {0, 6000, 12000, 18000}) {
			steps.add(new Step(5, "time " + time, mc -> command(mc, "time set " + time)));
			look(steps, "p_time_" + time, new Vec3(0.0, 1100.0, 700.0), Vec3.ZERO);
		}
		steps.add(new Step(5, "look at the sun", mc -> command(mc, "time set 6000")));
		look(steps, "p_sun", new Vec3(0.0, 1100.0, 0.0), new Vec3(-1000.0, 3100.0, -1000.0));
		home(steps);
		return steps;
	}

	/** The view just outside a portal and just inside it, where Cubism draws the planet. */
	static List<Step> sides() {
		List<Step> steps = new ArrayList<>();
		start(steps);
		for (Direction face : new Direction[] {Direction.UP, Direction.EAST, Direction.DOWN}) {
			Vec3 up = Vec3.atLowerCornerOf(face.getNormal());
			Vec3 aside = new Vec3(face.getStepX() == 0 ? 300.0 : 0.0, face.getStepY() == 0 ? 250.0 : 0.0, 200.0);
			look(steps, "p_out_" + face, up.scale(PORTAL + 5.0).add(aside), Vec3.ZERO);
			steps.add(new Step(5, "in over " + face, mc -> command(mc, "execute in minecraft:overworld run tp @s 0 2000 0")));
			steps.add(new Step(40, "near space", mc -> in(mc, Level.OVERWORLD)));
			look(steps, "p_in_" + face, up.scale(PORTAL - 5.0).add(aside), Vec3.ZERO);
			steps.add(new Step(5, "out again", mc -> command(mc, "execute in cubismspace:space run tp @s 0 2000 0")));
			steps.add(new Step(40, "in space", mc -> in(mc, Space.LEVEL)));
		}
		home(steps);
		return steps;
	}

	/** The way up through near space, where the picture takes the place of the one of Cubism. */
	static List<Step> up() {
		List<Step> steps = new ArrayList<>();
		steps.add(new Step(100, "home", mc -> {
			mc.options.hideGui = true;
			command(mc, "gamemode spectator");
			command(mc, "gamerule doDaylightCycle false");
			command(mc, "time set 6000");
			command(mc, "execute in minecraft:overworld run tp @s 0 700 0");
		}));
		steps.add(new Step(100, "near space", mc -> in(mc, Level.OVERWORLD)));
		for (int height : new int[] {200, 320, 380, 440, 500, 560, 620, 710}) {
			look(steps, "u_" + height, new Vec3(100.0, HALF + height, 100.0), new Vec3(0.0, 0.0, 0.0));
		}
		home(steps);
		return steps;
	}

	/** What a player builds on the up face and beside an edge on the east face, and how it looks from space after the player left. */
	static List<Step> built() {
		List<Step> steps = new ArrayList<>();
		steps.add(new Step(100, "home", mc -> {
			mc.options.hideGui = true;
			command(mc, "gamemode spectator");
			command(mc, "gamerule doDaylightCycle false");
			command(mc, "time set 6000");
			command(mc, "execute in minecraft:overworld run tp @s 60 330 60");
		}));
		steps.add(new Step(200, "a tower and a lake", mc -> {
			command(mc, "fill 100 200 100 107 320 107 minecraft:red_concrete");
			command(mc, "fill 20 260 20 59 260 59 minecraft:stone");
			command(mc, "fill 20 261 20 59 261 59 minecraft:water");
			command(mc, "fill 30 262 30 41 262 41 minecraft:yellow_concrete");
		}));
		steps.add(new Step(40, "go", mc -> command(mc, "execute in cubismspace:space run tp @s 0 2000 0")));
		steps.add(new Step(6000, mc -> mc.level.dimension() == Space.LEVEL && hasMap(mc.getSingleplayerServer()), "the map is made", mc -> {
		}));
		Vec3 near = new Vec3(600.0, 850.0, 600.0);
		look(steps, "b_first", near, new Vec3(0.0, HALF, 0.0));
		steps.add(new Step(100, "after a while", mc -> log()));
		look(steps, "b_near", near, new Vec3(60.0, HALF, 60.0));
		steps.add(new Step(5, "near", mc -> log()));
		for (int distance : new int[] {1200, 5000}) {
			look(steps, "b_" + distance, near.normalize().scale(HALF + distance), Vec3.ZERO);
			steps.add(new Step(60, "after " + distance, mc -> {
				log();
				shot(mc, "b_" + distance);
			}));
		}
		home(steps);
		return steps;
	}

	/** Loads the resources again while in space, then leaves the world there and opens it again. The log must stay free of errors. */
	static List<Step> reload() {
		List<Step> steps = new ArrayList<>();
		start(steps);
		Vec3 from = CORNER.scale(HALF + 730);
		look(steps, "r_before", from, Vec3.ZERO);
		steps.add(new Step(5, "load the resources again", mc -> mc.reloadResourcePacks()));
		steps.add(new Step(1200, mc -> mc.getOverlay() == null, "reloaded", mc -> {
		}));
		steps.add(new Step(40, "after the reload", mc -> {
			log();
			shot(mc, "r_reloaded");
		}));
		steps.add(new Step(20, "leave and come back", mc -> {
			mc.level.disconnect();
			mc.disconnect();
			SpaceVisit.LOGGER.info("VISIT outside: {}", PlanetPicture.describe());
			mc.createWorldOpenFlows().openWorld("old", mc::stop);
		}));
		steps.add(new Step(100, "in space again", mc -> in(mc, Space.LEVEL)));
		look(steps, "r_again", from, Vec3.ZERO);
		steps.add(new Step(5, "the same planet", mc -> log()));
		home(steps);
		return steps;
	}

	/** The east face from space, before and after a player was there. With {@code data/cubismspace} deleted in between, what shows is from Distant Horizons. */
	static List<Step> east(boolean go) {
		List<Step> steps = new ArrayList<>();
		if (go) {
			steps.add(new Step(100, "home", mc -> {
				command(mc, "gamemode spectator");
				command(mc, "execute in minecraft:overworld run tp @s " + (HALF + 60) + " 20 20");
			}));
			steps.add(new Step(300, "over the east face", mc -> {
				SpaceVisit.LOGGER.info("VISIT stored at {}", mc.player.position());
				shot(mc, "d_ground");
			}));
		}
		start(steps);
		// The sun stands over the east face.
		steps.add(new Step(5, "morning", mc -> command(mc, "time set 0")));
		look(steps, "d_0", new Vec3(900.0, 350.0, 350.0), Vec3.ZERO);
		for (int k = 1; k <= 5; k++) {
			String name = "d_" + k;
			steps.add(new Step(100, name, mc -> {
				log();
				SpaceVisit.LOGGER.info("VISIT {} chunks loaded in the overworld", mc.getSingleplayerServer().overworld().getChunkSource().getLoadedChunksCount());
				shot(mc, name);
			}));
		}
		home(steps);
		return steps;
	}

	private static void log() {
		SpaceVisit.LOGGER.info("VISIT {}", PlanetPicture.describe());
	}

	private static void start(List<Step> steps) {
		steps.add(new Step(100, "home", mc -> {
			mc.options.hideGui = true;
			command(mc, "gamemode spectator");
			command(mc, "gamerule doDaylightCycle false");
			command(mc, "weather thunder");
			command(mc, "time set 6000");
			command(mc, "execute in cubismspace:space run tp @s 0 2000 0");
		}));
		steps.add(new Step(60, "in space", mc -> in(mc, Space.LEVEL)));
		// In a new world Cubism needs a minute or more for its map. The plain planet shows until then.
		steps.add(new Step(5, "look at the plain planet", mc -> shot(mc, "p_0_first")));
		steps.add(new Step(6000, mc -> hasMap(mc.getSingleplayerServer()), "the map is made", mc -> {
		}));
	}

	private static void home(List<Step> steps) {
		steps.add(new Step(5, "home again", mc -> {
			command(mc, "gamerule doDaylightCycle true");
			command(mc, "weather clear");
			command(mc, "execute in minecraft:overworld run tp @s 0 300 0");
			command(mc, "gamemode creative");
		}));
		steps.add(new Step(40, "end", Minecraft::stop));
	}

	/** On a dedicated server nobody can tell, so the map has to be there already. */
	private static boolean hasMap(@Nullable MinecraftServer server) {
		return server == null || CubismLink.planet(server.overworld()).generatedSurface(server.overworld()).isDone();
	}

	/** Goes to a place, looks at another one, and takes a picture a second later. */
	private static void look(List<Step> steps, String name, Vec3 from, Vec3 at) {
		steps.add(new Step(5, "to " + name, mc -> command(mc, String.format(Locale.ROOT, "tp @s %.1f %.1f %.1f", from.x, from.y, from.z))));
		// Not by the command, which takes the other place in stored coordinates.
		steps.add(new Step(10, "look", mc -> {
			Vec3 way = at.subtract(from).normalize();
			mc.player.setYRot((float) Math.toDegrees(Math.atan2(-way.x, way.z)));
			mc.player.setXRot((float) Math.toDegrees(-Math.asin(way.y)));
		}));
		steps.add(new Step(20, name, mc -> shot(mc, name)));
	}

	private PictureSteps() {
	}
}
